package app.msime.android;

/**
 * Maps a collapsed selection inside Android's inline composing text to the Engine's editing
 * caret. The visible text can contain syllable separators and selected phrase prefixes while
 * nine-key Engine editing_text contains digits.
 */
public final class InlineCompositionCaretPolicy {
    public record Target(int start, int end, int caret, boolean restoreRegion) {}

    private InlineCompositionCaretPolicy() {}

    public static Target target(int oldStart, int oldEnd, int newStart, int newEnd,
            int composingStart, int composingEnd, String inline, String editing, String phrasePrefix) {
        if (oldStart < 0 || oldStart != oldEnd || newStart < 0 || newStart != newEnd
                || newStart == oldStart || inline == null || inline.isEmpty()
                || editing == null || editing.isEmpty()) return null;

        boolean marked = composingStart >= 0 && composingEnd > composingStart;
        if (!marked && (composingStart != -1 || composingEnd != -1)) return null;
        int start = marked ? composingStart : oldEnd - inline.length();
        int end = marked ? composingEnd : oldEnd;
        if (start < 0 || end - start != inline.length() || oldStart < start || oldStart > end
                || newStart < start || newStart >= end) return null;
        // The missing-span fallback only applies immediately after a composition with its
        // editor caret at the end, never to a selection already wandering through plain text.
        if (!marked && oldStart != end) return null;

        String prefix = phrasePrefix == null ? "" : phrasePrefix;
        if (!inline.startsWith(prefix) || prefix.length() >= inline.length()) return null;
        int caret = CompositionCaretPolicy.tapTarget(prefix.length(),
            inline.substring(prefix.length()), editing, -1, newStart - start);
        if (caret < 0) return null;
        return new Target(start, end, caret, !marked);
    }

    /** Exact text equality is necessary before re-marking a region an editor has released. */
    public static boolean matchesText(Target target, String inline, CharSequence before, CharSequence after,
            int selection) {
        if (target == null || inline == null || selection < target.start() || selection > target.end()) return false;
        int left = selection - target.start();
        int right = target.end() - selection;
        return before != null && after != null && before.length() == left && after.length() == right
            && inline.contentEquals(new StringBuilder(before).append(after));
    }
}
