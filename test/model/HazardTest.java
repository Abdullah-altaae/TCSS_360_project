/*
 * TCSS 360 - Software Development and Quality Assurance Techniques
 * Group Project: Car Route Planner
 */

package model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests for the Hazard class and its HazardType enum.
 *
 * @author Felix Kiama
 * @version 6 December 2026
 */
class HazardTest {

    /** A new hazard is unsaved and keeps its type. */
    @Test
    void testNewHazardIsUnsaved() {
        final Hazard hazard = new Hazard(Hazard.HazardType.SHARP_TURN);
        assertEquals(Hazard.UNSAVED_ID, hazard.getId());
        assertEquals(Hazard.UNSAVED_ID, hazard.getSimId());
        assertEquals(Hazard.HazardType.SHARP_TURN, hazard.getType());
        assertFalse(hazard.isSaved());
    }

    /** A hazard created with IDs keeps them and counts as saved. */
    @Test
    void testSavedHazard() {
        final Hazard hazard = new Hazard(4, 9, Hazard.HazardType.SNOW);
        assertEquals(4, hazard.getId());
        assertEquals(9, hazard.getSimId());
        assertTrue(hazard.isSaved());
    }

    /** Each hazard type takes off the expected number of safety points. */
    @Test
    void testHazardTypePenalties() {
        assertEquals(100, Hazard.HazardType.BLOCKED_INTERSECTION.getPenalty());
        assertEquals(100, Hazard.HazardType.BLOCKED_ROAD.getPenalty());
        assertEquals(15, Hazard.HazardType.SHARP_TURN.getPenalty());
        assertEquals(15, Hazard.HazardType.RAIN_AND_TRAFFIC.getPenalty());
        assertEquals(10, Hazard.HazardType.HEAVY_TRAFFIC.getPenalty());
        assertEquals(20, Hazard.HazardType.SNOW.getPenalty());
    }

    /** A hazard ID that is not UNSAVED_ID or at least 1 is rejected. */
    @Test
    void testInvalidId() {
        assertThrows(IllegalArgumentException.class,
                () -> new Hazard(0, 1, Hazard.HazardType.SNOW));
        assertThrows(IllegalArgumentException.class,
                () -> new Hazard(-3, 1, Hazard.HazardType.SNOW));
    }

    /** A simulation run ID that is not UNSAVED_ID or at least 1 is rejected. */
    @Test
    void testInvalidSimId() {
        assertThrows(IllegalArgumentException.class,
                () -> new Hazard(1, 0, Hazard.HazardType.SNOW));
    }

    /** A null hazard type is rejected. */
    @Test
    void testNullType() {
        assertThrows(NullPointerException.class, () -> new Hazard(null));
    }
}
