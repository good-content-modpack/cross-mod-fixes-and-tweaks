package com.goodcontent.crossmodfixes.compat.stamina;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StaminaUnitsTest {
    @Test void movementCombatAndRestoresShareOneFraction() {
        double afterDash = 2000 - StaminaUnits.DASH_COST;
        assertEquals(18, StaminaUnits.combat(afterDash, 2000, 20));
        double afterCombat = afterDash + StaminaUnits.delta(afterDash, 2000, 20, 14);
        assertEquals(1400, afterCombat, 1e-6);
        assertEquals(28, StaminaUnits.combat(afterCombat, 2000, 40));
        assertEquals(200, StaminaUnits.delta(afterCombat, 2000, 40, 32), 1e-6);
    }
    @Test void noDriftOrOverdraft() {
        assertEquals(0, StaminaUnits.delta(123.456, 2000, 17, StaminaUnits.combat(123.456, 2000, 17)));
        assertEquals(-50, StaminaUnits.delta(50, 2000, 20, -1));
        assertEquals(1950, StaminaUnits.delta(50, 2000, 20, 30));
        assertEquals(0, StaminaUnits.delta(50, 2000, 20, Float.NaN));
        assertEquals(0, StaminaUnits.delta(50, 2000, 0, 10));
    }
}
