import app.msime.android.EnglishNineKeyState;
import app.msime.android.EnglishLetterCaseState;

/** 验证任意逐字拼写、大小写、失败保留和旧回调拒绝，不加载词库。 */
public final class EnglishNineKeyStateSmoke {
    public static void main(String[] args) {
        EnglishNineKeyState state = new EnglishNineKeyState();
        Object editor = new Object();
        for (String text : new String[] {"github", "GitHub", "hh", "i", "qzxvhh"}) {
            StringBuilder output = new StringBuilder();
            EnglishLetterCaseState casing = new EnglishLetterCaseState();
            for (int position = 0; position < text.length(); position++) {
                char value = text.charAt(position);
                int digit = digit(value);
                if (Character.isUpperCase(value)) casing.toggle(1000L + position * 1000L);
                state.open(digit, editor, 7);
                long generation = state.generation();
                int index = state.letters(false).indexOf(Character.toLowerCase(value));
                int selected = state.choice(generation, index, casing.usesUppercase(), editor, 7);
                check(selected == value, "选择精确字母");
                output.append((char) selected);
                state.committed(generation);
                casing.consumeLetter();
                check(!state.pending() && state.choice(generation, index, false, editor, 7) == -1, "成功后旧选择失效");
            }
            check(text.contentEquals(output), "任意拼写 " + text);
        }
        state.open(4, editor, 7);
        long old = state.generation();
        check(state.letters(true).equals("GHI"), "I 未被拼音声母规则过滤");
        check(state.choice(old, 2, false, editor, 7) == 'i' && state.pending(), "选择但未确认上屏时保留");
        state.open(7, editor, 7);
        check(state.choice(old, 2, false, editor, 7) == -1 && state.letters(true).equals("PQRS"), "新组替换待选，不提交旧组");
        check(state.choice(state.generation(), 3, false, new Object(), 7) == -1, "旧输入连接失效");
        check(state.choice(state.generation(), 3, false, editor, 8) == -1, "旧编辑器代次失效");
        state.open(9, editor, 7);
        check(state.letters(true).equals("WXYZ"), "四字母组完整");
        state.cancel();
        check(!state.pending(), "取消不保留待选");
        System.out.println("英文九键逐字状态通过");
    }

    private static int digit(char value) {
        String[] groups = {"abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz"};
        for (int index = 0; index < groups.length; index++)
            if (groups[index].indexOf(Character.toLowerCase(value)) >= 0) return index + 2;
        throw new AssertionError("无字母组");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
