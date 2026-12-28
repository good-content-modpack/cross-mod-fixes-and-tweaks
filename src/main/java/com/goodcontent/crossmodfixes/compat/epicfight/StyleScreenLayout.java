package com.goodcontent.crossmodfixes.compat.epicfight;

import java.util.function.Predicate;

final class StyleScreenLayout {
    static final int LIST_Y = 80;
    static final int ROW_HEIGHT = 23;
    static final int ATTACK_HEIGHT = 12;
    private StyleScreenLayout() {}

    static int footer(int height) { return height - 31; }
    static int visibleRows(int height) { return Math.max(0, Math.min(5, (footer(height) - LIST_Y) / ROW_HEIGHT)); }
    static int detailBottom(int height) { return height - 38; }
    static int attackStart(int wrappedTextHeight) { return 54 + wrappedTextHeight + 5; }
    static int visibleAttacks(int height, int attackStart) {
        return Math.max(0, (detailBottom(height) - 6 - attackStart) / ATTACK_HEIGHT);
    }
    static boolean scrollAttacks(double x, double y, int left, int top, int width, int height,
                                 int totalAttacks, int visibleAttacks) {
        return visibleAttacks > 0 && totalAttacks > visibleAttacks && x >= left && x < left + width
                && y >= top && y < top + height;
    }
    static String focus(String previous, String selected, Predicate<String> rowExists) {
        if (!previous.isEmpty() && rowExists.test(previous)) return previous;
        return !selected.isEmpty() && rowExists.test(selected) ? selected : "";
    }
}
