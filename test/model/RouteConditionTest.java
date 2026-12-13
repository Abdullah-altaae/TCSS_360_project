package model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests for the validation in the RouteCondition class.
 *
 * @author Felix Kiama
 * @version 6 December 2026
 */
class RouteConditionTest {

    /** A traffic delay of at least 1 minute is valid and starts unsaved. */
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

    /** A blocked intersection with no delay is valid and applies to an intersection. */
    @Test
    void testValidBlockedIntersection() {
        final RouteCondition condition =
                new RouteCondition("A", 0, RouteCondition.ConditionType.BLOCKED_INTERSECTION);
        assertEquals(0.0, condition.getDelay());
        assertEquals("Intersection", condition.getType().getLocationKind());
    }

    /** A traffic delay under 1 minute is rejected. */
    @Test
    void testDelayBelowOneMinute() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition("0", 0.5, RouteCondition.ConditionType.TRAFFIC_DELAY));
    }

    /** A traffic delay that is not a number is rejected. */
    @Test
    void testNaNDelay() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition("0", Double.NaN, RouteCondition.ConditionType.TRAFFIC_DELAY));
    }

    /** An infinite traffic delay is rejected. */
    @Test
    void testInfiniteDelay() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition("0", Double.POSITIVE_INFINITY,
                        RouteCondition.ConditionType.TRAFFIC_DELAY));
    }

    /** A blocked road with a delay is rejected. */
    @Test
    void testBlockedRoadWithDelay() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition("0", 5, RouteCondition.ConditionType.BLOCKED_ROAD));
    }

    /** A blocked intersection with a delay is rejected. */
    @Test
    void testBlockedIntersectionWithDelay() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition("A", 5, RouteCondition.ConditionType.BLOCKED_INTERSECTION));
    }

    /** A blank location ID is rejected. */
    @Test
    void testBlankLocation() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition("  ", 0, RouteCondition.ConditionType.BLOCKED_ROAD));
    }

    /** A null location ID is rejected. */
    @Test
    void testNullLocation() {
        assertThrows(NullPointerException.class,
                () -> new RouteCondition(null, 0, RouteCondition.ConditionType.BLOCKED_ROAD));
    }

    /** A null condition type is rejected. */
    @Test
    void testNullType() {
        assertThrows(NullPointerException.class,
                () -> new RouteCondition("0", 0, null));
    }

    /** A condition ID that is not UNSAVED_ID or at least 1 is rejected. */
    @Test
    void testInvalidId() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition(0, 1, "0", 0, RouteCondition.ConditionType.BLOCKED_ROAD));
    }

    /** A simulation run ID that is not UNSAVED_ID or at least 1 is rejected. */
    @Test
    void testInvalidSimId() {
        assertThrows(IllegalArgumentException.class,
                () -> new RouteCondition(1, -5, "0", 0, RouteCondition.ConditionType.BLOCKED_ROAD));
    }

    /** withIds gives a copy with the new IDs and the same delay. */
    @Test
    void testWithIds() {
        final RouteCondition saved = new RouteCondition("0", 15,
                RouteCondition.ConditionType.TRAFFIC_DELAY).withIds(3, 7);
        assertEquals(3, saved.getId());
        assertEquals(7, saved.getSimId());
        assertEquals(15.0, saved.getDelay());
    }

    /** withIds keeps the location and type, counts as saved, and leaves the original unsaved. */
    @Test
    void testWithIdsKeepsLocationAndType() {
        final RouteCondition original =
                new RouteCondition("A", 0, RouteCondition.ConditionType.BLOCKED_INTERSECTION);
        final RouteCondition saved = original.withIds(3, 7);
        assertEquals("A", saved.getLocationId());
        assertEquals(RouteCondition.ConditionType.BLOCKED_INTERSECTION, saved.getType());
        assertTrue(saved.isSaved());
        assertFalse(original.isSaved());
    }

    /** withIds rejects IDs that are not UNSAVED_ID or at least 1. */
    @Test
    void testWithIdsInvalid() {
        final RouteCondition condition =
                new RouteCondition("0", 0, RouteCondition.ConditionType.BLOCKED_ROAD);
        assertThrows(IllegalArgumentException.class, () -> condition.withIds(0, 7));
        assertThrows(IllegalArgumentException.class, () -> condition.withIds(3, 0));
    }

    /** Road conditions apply to roads and the intersection condition to intersections. */
    @Test
    void testLocationKinds() {
        assertEquals("Intersection",
                RouteCondition.ConditionType.BLOCKED_INTERSECTION.getLocationKind());
        assertEquals("Road", RouteCondition.ConditionType.BLOCKED_ROAD.getLocationKind());
        assertEquals("Road", RouteCondition.ConditionType.TRAFFIC_DELAY.getLocationKind());
    }

    /** Each obstacle type has a matching road condition type, and other types have none. */
    @Test
    void testObstacleConditionTypes() {
        for (final RoadObstacle.ObstacleType obstacle : RoadObstacle.ObstacleType.values()) {
            final RouteCondition.ConditionType type =
                    RouteCondition.ConditionType.forObstacle(obstacle);
            assertEquals(obstacle, type.getObstacleType());
            assertEquals("Road", type.getLocationKind());
        }
        assertNull(RouteCondition.ConditionType.BLOCKED_ROAD.getObstacleType());
        assertThrows(NullPointerException.class,
                () -> RouteCondition.ConditionType.forObstacle(null));
    }
}
