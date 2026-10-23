package app.msime.android;

import java.util.Locale;

/** 英文九键的待选字母组，只保存在当前编辑器会话内，不持有已提交文字。 */
public final class EnglishNineKeyState {
    private static final String[] GROUPS = {"", "", "abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz"};
    private String letters = "";
    private Object target;
    private long revision;
    private long generation;

    public boolean pending() { return !letters.isEmpty(); }
    public long generation() { return generation; }
    public boolean matches(Object editor, long editorRevision) {
        return pending() && target == editor && revision == editorRevision;
    }

    public void open(int digit, Object editor, long editorRevision) {
        cancel();
        if (digit < 2 || digit > 9 || editor == null) return;
        letters = GROUPS[digit];
        target = editor;
        revision = editorRevision;
    }

    public String letters(boolean uppercase) {
        return uppercase ? letters.toUpperCase(Locale.ROOT) : letters;
    }

    public int choice(long expected, int index, boolean uppercase, Object editor, long editorRevision) {
        if (expected != generation || !matches(editor, editorRevision) || index < 0 || index >= letters.length())
            return -1;
        return letters(uppercase).charAt(index);
    }

    /** 仅在上屏成功后消费，失败保留原选择；不能清掉后来打开的新组。 */
    public void committed(long expected) {
        if (expected == generation) cancel();
    }

    public void cancel() {
        generation++;
        letters = "";
        target = null;
    }
}
