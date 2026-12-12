package app.msime.android.test;

import android.content.Context;
import android.content.ContextWrapper;
import android.view.inputmethod.InputConnection;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.ExecutorService;
import org.json.JSONObject;

/** 使用已安装的产品类与真实 JNI，隔离检查拒写和旧回调；不导出测试接口。 */
final class Phase1CallbackCheck {
    private Phase1CallbackCheck() { }

    /** 使用同一份持久化偏好核对真实 JNI 页信息；只打印计数和长度。 */
    static void logNativePage(DeviceSmoke test, JSONObject runtimeOptions, File preferences) {
        test.runOnMainSync(() -> {
            Class<?> nativeType = null;
            long session = 0;
            try {
                JSONObject options = new JSONObject(runtimeOptions.toString());
                options.put("preferences", new JSONObject(new String(Files.readAllBytes(preferences.toPath()),
                    StandardCharsets.UTF_8)).getJSONObject("preferences"));
                nativeType = test.getTargetContext().getClassLoader().loadClass("app.msime.android.NativeClient");
                session = value(nativeType.getMethod("create", String.class).invoke(null, options.toString())).getLong("session");
                nativeType.getMethod("focus", long.class, boolean.class).invoke(null, session, true);
                Method character = nativeType.getMethod("character", long.class, int.class, boolean.class);
                character.invoke(null, session, (int) 'n', false);
                JSONObject view = value(character.invoke(null, session, (int) 'i', false)).getJSONObject("view");
                JSONObject summary = new JSONObject();
                for (java.util.Iterator<String> keys = view.keys(); keys.hasNext();) {
                    String key = keys.next();
                    Object item = view.get(key);
                    if (item instanceof org.json.JSONArray array) summary.put(key + "_count", array.length());
                    else if (item instanceof Number || item instanceof Boolean) summary.put(key, item);
                    else if (item instanceof String text) summary.put(key + "_length", text.length());
                }
                android.util.Log.e("MSIMEPhase1Test", "同偏好 JNI 页计数 " + summary);
            } catch (Exception | AssertionError error) {
                android.util.Log.e("MSIMEPhase1Test", "JNI 页取证失败 " + error.getClass().getSimpleName());
            } finally {
                if (nativeType != null && session != 0) {
                    try { nativeType.getMethod("destroy", long.class).invoke(null, session); }
                    catch (ReflectiveOperationException ignored) { /* 释放取证会话。 */ }
                }
            }
        });
    }

    static void run(DeviceSmoke test, JSONObject runtimeOptions) {
        Throwable[] failure = new Throwable[1];
        test.runOnMainSync(() -> {
            Object service = null;
            Class<?> nativeType = null;
            long session = 0;
            try {
                ClassLoader loader = test.getTargetContext().getClassLoader();
                Class<?> type = loader.loadClass("app.msime.android.MSIMEInputService");
                nativeType = loader.loadClass("app.msime.android.NativeClient");
                service = type.getConstructor().newInstance();
                Method attach = ContextWrapper.class.getDeclaredMethod("attachBaseContext", Context.class);
                attach.setAccessible(true);
                attach.invoke(service, test.getTargetContext());
                type.getMethod("onCreate").invoke(service);
                type.getMethod("onCreateInputView").invoke(service);
                JSONObject options = new JSONObject(runtimeOptions.toString());
                options.getJSONObject("preferences").put("scheme", "quanpin")
                    .put("touch_keyboard_layout", "nine_key").put("learning", false)
                    .put("cloud_candidates", false);
                JSONObject initial = value(nativeType.getMethod("create", String.class).invoke(null, options.toString()));
                session = initial.getLong("session");
                JSONObject focused = value(nativeType.getMethod("focus", long.class, boolean.class).invoke(null, session, true));
                field(type, "session").setLong(service, session);
                field(type, "view").set(service, focused.getJSONObject("view"));
                field(type, "dedicatedEnglish").setBoolean(service, false);
                field(type, "selectedScheme").set(service,
                    loader.loadClass("app.msime.android.KeyboardScheme").getField("JAPANESE_NINE_KEY").get(null));
                check(!(Boolean) method(type, "englishNineKeyActive").invoke(service),
                    "literal selector belongs only to Chinese full-pinyin nine-key");
                field(type, "selectedScheme").set(service,
                    loader.loadClass("app.msime.android.KeyboardScheme").getField("QUANPIN_NINE_KEY").get(null));
                check((Boolean) method(type, "englishNineKeyActive").invoke(service),
                    "Chinese nine-key enables literal choices");
                field(type, "currentDocumentIdentifier").setLong(service, 71);
                int[] calls = new int[2];
                boolean[] reject = {true};
                InputConnection connection = connection(calls, reject);
                field(type, "connection").set(service, connection);
                Object rows = field(type, "imeLetterRows").get(service);
                method(rows.getClass(), "rebuildKeyRows").invoke(rows);
                Object state = field(type, "englishNineKey").get(service);

                Method open = method(type, "openEnglishNineKey", int.class);
                Method choose = method(type, "chooseEnglishNineKey", long.class, int.class);
                Method letters = method(type, "englishNineKeyLetters");
                open.invoke(service, 4);
                long old = generation(state);
                choose.invoke(service, old, 1);
                check(calls[0] == 1 && calls[1] == 0, "failed commit is attempted once");
                check("ghi".equals(letters.invoke(service)), "failed choice remains pending");
                method(type, "render").invoke(service);
                check("ghi".equals(letters.invoke(service)), "ordinary refresh keeps pending choice");
                open.invoke(service, 2);
                choose.invoke(service, old, 1);
                check(calls[0] == 1, "old group callback must not write");
                long current = generation(state);
                field(type, "connection").set(service, connection(calls, reject));
                choose.invoke(service, current, 0);
                check(calls[0] == 1, "old editor callback must not write");
                field(type, "connection").set(service, connection);
                field(type, "currentDocumentIdentifier").setLong(service, 72);
                choose.invoke(service, current, 0);
                check(calls[0] == 1, "old document callback must not write");
                open.invoke(service, 4);
                reject[0] = false;
                choose.invoke(service, generation(state), 1);
                check(calls[0] == 2 && calls[1] == 1, "fresh choice commits exactly once");
                check("".equals(letters.invoke(service)), "successful choice clears pending group");
                field(type, "dedicatedEnglish").setBoolean(service, true);
                check(!(Boolean) method(type, "englishNineKeyActive").invoke(service),
                    "English mode returns to 26-key direct input");
            } catch (Exception | AssertionError error) {
                failure[0] = error;
                android.util.Log.e("MSIMEPhase1Test", "隔离回调专项失败", error);
            } finally {
                if (nativeType != null && session != 0) {
                    try { nativeType.getMethod("destroy", long.class).invoke(null, session); }
                    catch (ReflectiveOperationException ignored) { /* 清理隔离会话。 */ }
                }
                if (service != null) {
                    try {
                        field(service.getClass(), "session").setLong(service, 0);
                        service.getClass().getMethod("onDestroy").invoke(service);
                    } catch (ReflectiveOperationException ignored) { /* 清理无窗口服务。 */ }
                    for (Field member : service.getClass().getDeclaredFields()) {
                        if (!ExecutorService.class.isAssignableFrom(member.getType())) continue;
                        try {
                            member.setAccessible(true);
                            ((ExecutorService) member.get(service)).shutdownNow();
                        } catch (ReflectiveOperationException ignored) { /* 不遗留隔离对象线程。 */ }
                    }
                }
            }
        });
        if (failure[0] != null) throw new AssertionError("产品回调专项失败，详见测试日志", failure[0]);
    }

    private static InputConnection connection(int[] calls, boolean[] reject) {
        return (InputConnection) Proxy.newProxyInstance(InputConnection.class.getClassLoader(),
            new Class<?>[] {InputConnection.class}, (proxy, method, args) -> {
                if (method.getName().equals("commitText")) {
                    calls[0]++;
                    if (!reject[0]) calls[1]++;
                    return !reject[0];
                }
                if (method.getName().equals("getTextBeforeCursor") || method.getName().equals("getTextAfterCursor")) return "";
                if (method.getReturnType() == boolean.class) return true;
                if (method.getReturnType() == int.class) return 0;
                return null;
            });
    }

    private static long generation(Object state) throws Exception {
        return (Long) state.getClass().getMethod("generation").invoke(state);
    }

    private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = type.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }

    private static JSONObject value(Object response) throws Exception {
        JSONObject result = new JSONObject((String) response);
        check(result.getBoolean("ok"), "native operation rejected");
        return result.getJSONObject("value");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
