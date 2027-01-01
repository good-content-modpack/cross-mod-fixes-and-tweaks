package com.goodcontent.crossmodfixes.compat.stamina;

/** Epic Fight's attribute is a unit scale, never an additional reserve. */
public final class StaminaUnits {
    private StaminaUnits() {}
    public static final int DASH_COST = 200;
    public static float combat(double value, double capacity, float scale) {
        return capacity > 0 && scale > 0 ? (float) (scale * Math.min(1, Math.max(0, value / capacity))) : 0;
    }
    public static double delta(double value, double capacity, float scale, float requested) {
        if (!(capacity > 0 && scale > 0) || !Float.isFinite(requested)) return 0;
        float target = Math.max(0, Math.min(scale, requested));
        if (target == combat(value, capacity, scale)) return 0;
        return capacity * ((double) target / scale) - value;
    }
}
