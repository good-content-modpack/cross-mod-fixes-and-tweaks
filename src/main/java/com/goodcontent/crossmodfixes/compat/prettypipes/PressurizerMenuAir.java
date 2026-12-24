package com.goodcontent.crossmodfixes.compat.prettypipes;

/** Air snapshots belong to a menu, not shared client block-entity state. */
public interface PressurizerMenuAir {
    int bc$getMenuAir();
}
