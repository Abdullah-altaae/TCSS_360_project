package model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * Tests for the validation in the RouteCondition class.
 *
 * @author Felix Kiama
 * @version 28 November 2026
 */
class RouteConditionTest {

    @Test
    void testValidTrafficDelay() {
        final RouteCondition condition =
                new RouteCondition("0", 15, RouteCondition.ConditionType.TRAFFIC_DELAY);
        assertEquals("0", condition.getLocationId());
        assertEquals(15.0, condition.getDelay());
        assertEquals(RouteCondition.UNSAVED_ID, condition.getId());
        assertEquals(RouteCondition.UNSAVED_ID, condition.getSimId());
        assertFalse(condition.isSaved());
    }

    @Test
    void testValidBlockedIntersection() {
        final RouteCondition condition =
                new RouteCondition("A", 0, RouteCondition.ConditionType.BLOCKED_INTERSECTION);
        assertEquals(0.0, condition.getDelay());
        assertEquals("Intersection", condition.getType().getLocationKind());
    }

    @Test
    void testDelayBelowOneMinute() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition("0", 0.5, RouteCondition.ConditionType.TRAFFIC_DELAY));
    }

    @Test
    void testNaNDelay() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition("0", Double.NaN, RouteCondition.ConditionType.TRAFFIC_DELAY));
    }

    @Test
    void testInfiniteDelay() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition("0", Double.POSITIVE_INFINITY,
                        RouteCondition.ConditionType.TRAFFIC_DELAY));
    }

    @Test
    void testBlockedRoadWithDelay() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition("0", 5, RouteCondition.ConditionType.BLOCKED_ROAD));
    }

    @Test
    void testBlockedIntersectionWithDelay() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition("A", 5, RouteCondition.ConditionType.BLOCKED_INTERSECTION));
    }

    @Test
    void testBlankLocation() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition("  ", 0, RouteCondition.ConditionType.BLOCKED_ROAD));
    }

    @Test
    void testNullLocation() {
        assertThrows(NullPointerException.class,
                () -> new RouteCondition(null, 0, RouteCondition.ConditionType.BLOCKED_ROAD));
    }

    @Test
    void testNullType() {
        assertThrows(NullPointerException.class,
                () -> new RouteCondition("0", 0, null));
    }

    @Test
    void testInvalidId() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition(0, 1, "0", 0, RouteCondition.ConditionType.BLOCKED_ROAD));
    }

    @Test
    void testInvalidSimId() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition(1, -5, "0", 0, RouteCondition.ConditionType.BLOCKED_ROAD));
    }

    @Test
    void testWithIds() {
        final RouteCondition saved = new RouteCondition("0", 15,
                RouteCondition.ConditionType.TRAFFIC_DELAY).withIds(3, 7);
        assertEquals(3, saved.getId());
        assertEquals(7, saved.getSimId());
        assertEquals(15.0, saved.getDelay());
    }
}
