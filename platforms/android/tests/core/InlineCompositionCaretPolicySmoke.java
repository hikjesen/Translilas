import app.msime.android.InlineCompositionCaretPolicy;

public final class InlineCompositionCaretPolicySmoke {
    private static void check(boolean value, String why) {
        if (!value) throw new AssertionError(why);
    }
    public static void main(String[] args) {
        // A Chinese nine-key reading stays in the editor as marked text.
        var marked = InlineCompositionCaretPolicy.target(107, 107, 103, 103, 100, 107,
            "na'jius", "625487", "");
        check(marked != null && marked.caret() == 2 && !marked.restoreRegion(), "tap within marked reading");
        check(InlineCompositionCaretPolicy.target(107, 107, 105, 105, -1, -1,
            "na'jius", "625487", "") != null, "released span can be safely recovered");
        var restored = InlineCompositionCaretPolicy.target(107, 107, 103, 103, -1, -1,
            "na'jius", "625487", "");
        check(restored != null && restored.restoreRegion(), "missing composing marker");
        check(InlineCompositionCaretPolicy.matchesText(restored, "na'jius", "na'", "jius", 103),
            "verify complete live text");
        check(!InlineCompositionCaretPolicy.matchesText(restored, "na'jius", "na'", "jobs", 103),
            "never remap changed content");
        check(InlineCompositionCaretPolicy.target(107, 107, 110, 110, 100, 107,
            "na'jius", "625487", "") == null, "external document selection");
        check(InlineCompositionCaretPolicy.target(107, 107, 103, 104, 100, 107,
            "na'jius", "625487", "") == null, "noncollapsed selection remains normal");
        check(InlineCompositionCaretPolicy.target(107, 107, 103, 103, 100, 107,
            "otherxx", "625487", "") == null, "unmappable reading");
        System.out.println("Inline composition caret selection mapping passed");
    }
}
