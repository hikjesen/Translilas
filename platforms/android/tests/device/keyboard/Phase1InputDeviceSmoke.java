package app.msime.android.test;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.function.Predicate;
import org.json.JSONArray;
import org.json.JSONObject;

/** 阶段一专项：真实原生设置、触摸手势及独立英文九键逐字上屏。 */
public final class Phase1InputDeviceSmoke extends DeviceSmoke {
    private static final String EDITOR = "msime-test-plain";
    private static final String PREFIX = "合成前缀😀";
    private File preferences;
    private String phase = "all";

    @Override public void onCreate(Bundle arguments) {
        if (arguments != null) phase = arguments.getString("phase", "all");
        super.onCreate(arguments);
    }

    @Override protected String successDescription() {
        return "phase1 " + phase + ": " + switch (phase) {
            case "delete" -> "protected composition deletion and lifecycle";
            case "candidates" -> "persisted slider, real paging and deferred changes";
            case "english" -> "literal nine-key, case, boundaries and stale callbacks";
            default -> "deletion, candidate slider and literal English nine-key";
        };
    }

    @Override protected void runChecks() throws Exception {
        check(java.util.List.of("all", "delete", "candidates", "english").contains(phase), "unknown phase1 section");
        File root = getTargetContext().getFilesDir();
        JSONObject options = new JSONObject(new String(Files.readAllBytes(
            new File(root, "runtime-options.json").toPath()), StandardCharsets.UTF_8));
        File directory = new File(options.getString("preferences_directory")).getCanonicalFile();
        check(directory.toPath().startsWith(root.getCanonicalFile().toPath()), "preferences sandbox");
        preferences = new File(directory, "preferences.json");
        byte[] original = preferences.exists() ? Files.readAllBytes(preferences.toPath()) : null;
        long revision = original == null ? 0 : new JSONObject(new String(original,
            StandardCharsets.UTF_8)).getLong("revision");
        try {
            JSONObject values = new JSONObject(options.getJSONObject("preferences").toString())
                .put("scheme", "quanpin").put("touch_keyboard_layout", "twenty_six_key")
                .put("candidate_page_size", 6).put("cloud_candidates", false)
                .put("traditional_chinese_output", false).put("candidate_english_gloss", false)
                .put("ime_mode_scope", "app").put("default_ime_mode", "chinese")
                .put("touch_keyboard_schemes", new JSONObject().put("enabled",
                    new JSONArray().put("quanpin").put("nine_key")).put("selected", "quanpin"));
            publish(preferences, new JSONObject().put("format_version", 1).put("revision", revision + 1)
                .put("preferences", values).toString().getBytes(StandardCharsets.UTF_8));
            if (phase.equals("all") || phase.equals("english")) {
                stage = "installed service rejects stale callbacks and preserves failed choice";
                Phase1CallbackCheck.run(this, options);
            }
            restartIme();
            openEditor();
            if (phase.equals("all") || phase.equals("delete")) deletionChecks();
            if (phase.equals("all") || phase.equals("candidates")) sliderChecks();
            if (phase.equals("all") || phase.equals("english")) englishChecks();
        } catch (Exception | AssertionError error) {
            failureEvidence();
            if (phase.equals("candidates")) Phase1CallbackCheck.logNativePage(this, options, preferences);
            throw error;
        } finally {
            shellDiscard("am start -W -n app.msime.android/app.msime.android.home.HomeActivity");
            if (original == null) Files.deleteIfExists(preferences.toPath());
            else publish(preferences, original);
            restartIme();
        }
    }

    private void openEditor() throws Exception {
        shellDiscard("am start -W -f 0x10008000 -n app.msime.android.test/app.msime.android.test.QuickDeleteEditorActivity");
        tap(field(EDITOR));
        awaitStableBounds(key("⌫"));
    }

    private void setup(String text) {
        String operation = stage;
        stage = operation + " / editor setup length " + text.length();
        Bundle value = new Bundle();
        value.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        check(await(field(EDITOR)).performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, value), "synthetic text setup");
        Bundle selection = new Bundle();
        selection.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, text.length());
        selection.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, text.length());
        // TextView 对「光标已经在目标位置」返回 false；应核对结果，不能当作设置失败。
        await(field(EDITOR)).performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selection);
        // 空 TextView 不向无障碍节点公开选区（返回 -1）；空文本本身已限定唯一有效光标位置。
        if (!text.isEmpty()) await(field(EDITOR).and(node -> node.getTextSelectionStart() == text.length()
            && node.getTextSelectionEnd() == text.length()));
        expect(text);
        SystemClock.sleep(300);
        awaitStableBounds(describedPrefix("输入方案：").and(AccessibilityNodeInfo::isEnabled));
        stage = operation;
    }

    private void expect(String text) {
        await(field(EDITOR).and(node -> text.isEmpty() ? emptyEditor(node) : equalsText(text, node.getText())));
    }

    private static boolean emptyEditor(AccessibilityNodeInfo node) {
        return node.isShowingHintText() || node.getText() == null || node.getText().length() == 0;
    }

    private String text() {
        AccessibilityNodeInfo node = await(field(EDITOR));
        return emptyEditor(node) ? "" : node.getText().toString();
    }

    private void deletionChecks() throws Exception {
        for (String composition : new String[] {"n", "nihao"}) {
            for (boolean hold : new boolean[] {false, true}) {
                stage = "protected " + (hold ? "hold " : "left ") + composition;
                setup(PREFIX);
                for (char letter : composition.toCharArray()) tap(key(String.valueOf(letter)));
                await(key("展开").and(AccessibilityNodeInfo::isEnabled));
                deleteGesture(hold ? "hold" : "left");
                expect(PREFIX);
                SystemClock.sleep(500);
                expect(PREFIX);
            }
        }
        stage = "left without pending does not delete";
        deleteGesture("left");
        expect(PREFIX);
        stage = "short delete occurs on release";
        setup("合成AB");
        Rect key = deleteBounds();
        long down = SystemClock.uptimeMillis();
        touch(down, MotionEvent.ACTION_DOWN, key.centerX(), key.centerY());
        SystemClock.sleep(120);
        expect("合成AB");
        touch(down, MotionEvent.ACTION_UP, key.centerX(), key.centerY());
        expect("合成A");
        stage = "repeat then left stops without rollback";
        setup("合成文本".repeat(30));
        key = deleteBounds();
        down = SystemClock.uptimeMillis();
        touch(down, MotionEvent.ACTION_DOWN, key.centerX(), key.centerY());
        SystemClock.sleep(800);
        int remaining = text().length();
        check(remaining < 119 && remaining > 0, "accelerated repeat did not continue");
        float left = key.centerX() - dp(42);
        touch(down, MotionEvent.ACTION_MOVE, left, key.centerY());
        SystemClock.sleep(200);
        String stopped = text();
        touch(down, MotionEvent.ACTION_UP, left, key.centerY());
        SystemClock.sleep(500);
        expect(stopped);
        stage = "up clear and held downward undo";
        setup(PREFIX + "X");
        deleteGesture("up");
        expect("");
        key = deleteBounds();
        down = SystemClock.uptimeMillis();
        touch(down, MotionEvent.ACTION_DOWN, key.centerX(), key.centerY());
        SystemClock.sleep(480);
        touch(down, MotionEvent.ACTION_MOVE, key.centerX(), key.bottom + dp(18));
        touch(down, MotionEvent.ACTION_UP, key.centerX(), key.bottom + dp(18));
        expect(PREFIX + "X");
        stage = "cancel removes delayed delete";
        setup(PREFIX);
        deleteGesture("cancel");
        SystemClock.sleep(700);
        expect(PREFIX);
        stage = "multiple pointers cancel delayed delete";
        key = deleteBounds();
        down = SystemClock.uptimeMillis();
        touch(down, MotionEvent.ACTION_DOWN, key.centerX(), key.centerY());
        secondPointer(down, MotionEvent.ACTION_POINTER_DOWN, key.centerX(), key.centerY());
        secondPointer(down, MotionEvent.ACTION_POINTER_UP, key.centerX(), key.centerY());
        touch(down, MotionEvent.ACTION_UP, key.centerX(), key.centerY());
        SystemClock.sleep(700);
        expect(PREFIX);
        stage = "field switch cancels held delete";
        String otherPrefix = "合成第二框XYZ";
        AccessibilityNodeInfo other = await(field("msime-test-other"));
        Bundle otherText = new Bundle();
        otherText.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, otherPrefix);
        check(other.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, otherText), "second synthetic text setup");
        other = await(field("msime-test-other").and(node -> equalsText(otherPrefix, node.getText())));
        key = deleteBounds();
        down = SystemClock.uptimeMillis();
        touch(down, MotionEvent.ACTION_DOWN, key.centerX(), key.centerY());
        // 持有删除手势时不能再注入另一组 DOWN/UP；焦点操作仍走真实编辑器与 IME 生命周期。
        check(other.performAction(AccessibilityNodeInfo.ACTION_FOCUS), "switch synthetic editor focus");
        finishTouch(down, MotionEvent.ACTION_UP, key.centerX(), key.centerY());
        SystemClock.sleep(700);
        await(field("msime-test-other").and(AccessibilityNodeInfo::isFocused)
            .and(node -> equalsText(otherPrefix, node.getText())));
        tap(field(EDITOR));
        expect(PREFIX);
        stage = "keyboard hide cancels held delete";
        key = deleteBounds();
        down = SystemClock.uptimeMillis();
        touch(down, MotionEvent.ACTION_DOWN, key.centerX(), key.centerY());
        check(automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK), "hide keyboard");
        finishTouch(down, MotionEvent.ACTION_CANCEL, key.centerX(), key.centerY());
        SystemClock.sleep(700);
        expect(PREFIX);
        check(!presentAny(key("⌫")), "keyboard hide did not complete");
        tap(field(EDITOR));
        await(key("⌫"));
    }

    private void sliderChecks() throws Exception {
        for (int value : new int[] {3, 6, 10}) {
            stage = "native slider save and reload " + value;
            openSettings();
            AccessibilityNodeInfo slider = await(described("每页候选数量")
                .and(node -> node.getRangeInfo() != null));
            Bundle progress = new Bundle();
            progress.putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, value - 3);
            check(slider.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId(), progress),
                "native slider adjustment");
            long deadline = SystemClock.uptimeMillis() + 5000;
            while (storedPageSize() != value && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(100);
            check(storedPageSize() == value, "candidate page size persistence");
            openSettings();
            slider = await(described("每页候选数量").and(node -> node.getRangeInfo() != null));
            check(Math.round(slider.getRangeInfo().getCurrent()) == value - 3, "candidate slider reload");
            stage = "real candidate first page " + value;
            openEditor();
            setup("");
            tap(key("n"));
            tap(key("i"));
            awaitFreshAny(describedPrefix("候选 " + value + "："));
            check(!presentAny(describedPrefix("候选 " + (value + 1) + "：")), "candidate page exceeded preference");
            tap(key("空格"));
            await(field(EDITOR).and(node -> !emptyEditor(node)
                && !equalsText("ni", node.getText())));
            if (value == 6) {
                stage = "composition defers page size without losing candidate identity";
                setup(PREFIX);
                for (String letter : new String[] {"n", "i", "h", "a", "o"}) tap(key(letter));
                putPreference("candidate_page_size", 3);
                await(imeTextContains("设置将在组词结束后应用"));
                expect(PREFIX + "nihao");
                tap(key("空格"));
                expect(PREFIX + "你好");
                tap(key("n"));
                tap(key("i"));
                awaitFreshAny(describedPrefix("候选 3："));
                check(!presentAny(describedPrefix("候选 4：")), "deferred page size did not apply");
                deleteGesture("left");
                expect(PREFIX + "你好");
            }
        }
        stage = "legacy page size is preserved on opening settings";
        putPreference("candidate_page_size", 2);
        openSettings();
        await(node -> equalsText("app.msime.android", node.getPackageName()) && node.getText() != null
            && node.getText().toString().contains("当前为 2 个"));
        check(storedPageSize() == 2, "opening page rewrote legacy value");
        putPreference("candidate_page_size", 6);
    }

    private int storedPageSize() throws Exception {
        return new JSONObject(new String(Files.readAllBytes(preferences.toPath()), StandardCharsets.UTF_8))
            .getJSONObject("preferences").getInt("candidate_page_size");
    }

    private void putPreference(String key, Object value) throws Exception {
        Class<?> store = getTargetContext().getClassLoader().loadClass("app.msime.android.home.HostStore");
        check(store.getMethod("putPreference", Context.class, String.class, Object.class)
            .invoke(null, getTargetContext(), key, value) != null, "shared preference save");
    }

    private void openSettings() throws Exception {
        shellDiscard("am start -W -f 0x10008000 -n app.msime.android/app.msime.android.home.HomeActivity --es msime_open_page KEYBOARD_OPTIONS");
        dropStaleNodes();
        await(described("每页候选数量"));
    }

    private void englishChecks() throws Exception {
        stage = "English nine-key scheme selection";
        openEditor();
        setup("");
        tap(describedPrefix("输入方案："));
        tap(described("输入方案卡片 全拼 9 键"));
        await(described("输入方案：全拼 9 键"));
        stage = "Chinese nine-key remains usable";
        tap(key("MNO"));
        tap(key("GHI"));
        await(key("展开").and(AccessibilityNodeInfo::isEnabled));
        deleteGesture("left");
        expect("");
        tap(described("切换到英文输入"));
        await(key("ABC"));
        for (String word : new String[] {"github", "GitHub", "hh", "i", "qzxvhh"}) {
            stage = "exact literal word " + word;
            setup("");
            // SET_TEXT 会重启编辑器连接；实时方案恢复后仍须是英文九键。
            await(key("ABC"));
            for (char letter : word.toCharArray()) {
                if (Character.isUpperCase(letter)) tap(key("⇧"));
                choose(letter);
            }
            expect(word);
        }
        stage = "complete four-letter groups";
        for (String group : new String[] {"GHI", "PQRS", "WXYZ"}) {
            tap(key(group));
            for (char letter : group.toLowerCase(java.util.Locale.ROOT).toCharArray())
                await(described("选择英文字母 " + letter));
        }
        stage = "replacement, backspace and pending gesture protection";
        setup("ab");
        tap(key("GHI"));
        tap(key("ABC"));
        check(!presentAny(described("选择英文字母 h")), "old letter group retained");
        tap(key("⌫"));
        expect("ab");
        tap(key("GHI"));
        deleteGesture("left");
        expect("ab");
        tap(key("GHI"));
        deleteGesture("hold");
        expect("ab");
        tap(key("⌫"));
        expect("a");
        stage = "caps lock and lowercase restoration";
        setup("");
        check(await(key("⇧")).performAction(AccessibilityNodeInfo.ACTION_CLICK), "first Shift");
        SystemClock.sleep(50);
        check(await(key("⇧")).performAction(AccessibilityNodeInfo.ACTION_CLICK), "second Shift");
        await(key("⇪"));
        choose('H');
        choose('I');
        tap(key("⇪"));
        choose('h');
        expect("HIh");
        stage = "boundary keys discard unselected group";
        setup("");
        tap(key("GHI"));
        tap(key("空格"));
        expect(" ");
        check(!presentAny(described("选择英文字母 h")), "space retained pending letters");
        tap(key("GHI"));
        tap(key("123"));
        tap(key("1"));
        expect(" 1");
        tap(key("九键"));
        await(key("ABC"));
        tap(key("GHI"));
        tap(described("打开符号面板"));
        await(described("符号面板"));
        tap(described("关闭符号面板"));
        check(!presentAny(described("选择英文字母 h")), "symbol panel retained pending letters");
        tap(key("GHI"));
        tap(key("!"));
        expect(" 1!");
        tap(key("GHI"));
        tap(key("换行"));
        expect(" 1!\n");
        tap(key("GHI"));
        tap(described("切换到所选输入方案"));
        expect(" 1!\n");
        tap(described("切换到英文输入"));
        check(!presentAny(described("选择英文字母 h")), "mode change retained pending letters");
        stage = "pending letters cannot cross editor boundaries";
        tap(key("GHI"));
        tap(field("msime-test-other"));
        check(!presentAny(described("选择英文字母 h")), "new editor retained pending letters");
        tap(field(EDITOR));
        expect(" 1!\n");
    }

    private void choose(char letter) throws Exception {
        String lower = String.valueOf(Character.toLowerCase(letter));
        String group = null;
        for (String value : new String[] {"ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ"})
            if (value.toLowerCase(java.util.Locale.ROOT).contains(lower)) group = value;
        check(group != null, "test letter group");
        tap(key(group));
        tap(described("选择英文字母 " + letter));
    }

    private boolean presentAny(Predicate<AccessibilityNodeInfo> match) {
        dropStaleNodes();
        for (var window : automation.getWindows()) if (findAny(window.getRoot(), match) != null) return true;
        return false;
    }

    /** 设置页和编辑器反复切换后刷新无障碍缓存，等待实际候选节点而不沿用旧子树。 */
    private AccessibilityNodeInfo awaitFreshAny(Predicate<AccessibilityNodeInfo> match) {
        long deadline = SystemClock.uptimeMillis() + 15000;
        do {
            dropStaleNodes();
            for (var window : automation.getWindows()) {
                AccessibilityNodeInfo node = findAny(window.getRoot(), match);
                if (node != null) return node;
            }
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        throw new AssertionError("fresh candidate nodes were not observed");
    }

    /** 只记合成输入的长度/比较结果和候选索引，不输出编辑器内容或词条。 */
    private void failureEvidence() {
        try {
            dropStaleNodes();
            JSONArray candidates = new JSONArray();
            JSONObject evidence = new JSONObject().put("phase", phase).put("stage", stage)
                .put("stored_page_size", storedPageSize()).put("candidates", candidates)
                .put("next_is_english", presentAny(described("切换到英文输入")))
                .put("next_is_chinese", presentAny(described("切换到所选输入方案")));
            for (var window : automation.getWindows()) {
                AccessibilityNodeInfo editor = findAny(window.getRoot(), field(EDITOR));
                if (editor != null) evidence.put("editor_length", emptyEditor(editor) ? 0 : editor.getText().length())
                    .put("editor_is_ni", equalsText("ni", editor.getText()))
                    .put("editor_focused", editor.isFocused()).put("selection", editor.getTextSelectionStart());
                candidateEvidence(window.getRoot(), candidates);
            }
            android.util.Log.e("MSIMEPhase1Test", "专项失败现场 " + evidence);
        } catch (Exception ignored) { /* 取证失败不能覆盖原失败。 */ }
    }

    private void candidateEvidence(AccessibilityNodeInfo node, JSONArray result) throws Exception {
        if (node == null || result.length() >= 30) return;
        CharSequence description = node.getContentDescription();
        if (description != null && description.toString().startsWith("候选 ")) {
            String label = description.toString();
            int colon = label.indexOf('：');
            result.put(new JSONObject().put("index", colon < 0 ? "unknown" : label.substring(0, colon))
                .put("package", String.valueOf(node.getPackageName())).put("visible", node.isVisibleToUser()));
        }
        for (int index = 0; index < node.getChildCount(); index++) candidateEvidence(node.getChild(index), result);
    }

    private Rect deleteBounds() {
        Rect key = new Rect();
        awaitStableBounds(key("⌫")).getBoundsInScreen(key);
        return key;
    }

    private float dp(int value) { return value * getContext().getResources().getDisplayMetrics().density; }

    private void deleteGesture(String kind) {
        Rect key = deleteBounds();
        long down = SystemClock.uptimeMillis();
        float x = key.centerX(), y = key.centerY();
        touch(down, MotionEvent.ACTION_DOWN, x, y);
        if (kind.equals("hold")) SystemClock.sleep(1000);
        else if (kind.equals("left")) { x -= dp(42); touch(down, MotionEvent.ACTION_MOVE, x, y); }
        else if (kind.equals("up")) { y = key.top - dp(42); touch(down, MotionEvent.ACTION_MOVE, x, y); }
        touch(down, kind.equals("cancel") ? MotionEvent.ACTION_CANCEL : MotionEvent.ACTION_UP, x, y);
    }

    private void touch(long down, int action, float x, float y) {
        check(injectTouch(down, action, x, y), "synthetic touch injection " + action);
    }

    /** 焦点切换或收起窗口后系统可能已取消触点，终止事件允许被拒；随后仍须核对两框内容与隐藏状态。 */
    private void finishTouch(long down, int action, float x, float y) {
        injectTouch(down, action, x, y);
    }

    private boolean injectTouch(long down, int action, float x, float y) {
        MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0);
        event.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try { return automation.injectInputEvent(event, true); }
        finally { event.recycle(); }
    }

    private void secondPointer(long down, int action, float x, float y) {
        MotionEvent.PointerProperties[] properties = new MotionEvent.PointerProperties[2];
        MotionEvent.PointerCoords[] coordinates = new MotionEvent.PointerCoords[2];
        for (int i = 0; i < 2; i++) {
            properties[i] = new MotionEvent.PointerProperties();
            properties[i].id = i;
            properties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coordinates[i] = new MotionEvent.PointerCoords();
            coordinates[i].x = x - i * dp(20);
            coordinates[i].y = y;
            coordinates[i].pressure = 1;
            coordinates[i].size = 1;
        }
        MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(),
            action | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            2, properties, coordinates, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        try { check(automation.injectInputEvent(event, true), "second pointer injection"); }
        finally { event.recycle(); }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
