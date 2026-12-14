package model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Tests for the Road class.
 *
 * @author Abdullah Altaae
 * @version 1 November 2026
 */
class RoadTest {

    /** Tolerance for comparing doubles. */
    private static final double DELTA = 0.0001;

    /** Road 7 from A to B: 30 miles at 60 mph. */
    private Road myRoad;

    /** Creates the test class. */
    RoadTest() {
    }

    /** Creates a fresh road before each test. */
    @BeforeEach
    void setUp() {
        myRoad = new Road(7, "A", "B", 30.0, 60.0);
    }

    /** Tests that the constructor stores every value and starts unblocked with no delay. */
    @Test
    void testConstructor() {
        assertEquals(7, myRoad.getId());
        assertEquals("A", myRoad.getStart());
        assertEquals("B", myRoad.getEnd());
        assertEquals(30.0, myRoad.getDistance(), DELTA);
        assertEquals(60.0, myRoad.getSpeedLimit(), DELTA);
        assertEquals(0.0, myRoad.getTrafficDelay(), DELTA);
        assertFalse(myRoad.isBlocked());
    }

    /** Tests that the six-argument constructor stores the traffic delay. */
    @Test
    void testConstructorWithDelay() {
        Road road = new Road(1, "A", "B", 10.0, 20.0, 15.0);
        assertEquals(15.0, road.getTrafficDelay(), DELTA);
        assertFalse(road.isBlocked());
    }

    /** Tests that an ID of zero is accepted. */
    @Test
    void testIdZero() {
        Road road = new Road(0, "A", "B", 1.0, 1.0);
        assertEquals(0, road.getId());
    }

    /** Tests that a negative ID is rejected. */
    @Test
    void testNegativeId() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(-1, "A", "B", 1.0, 1.0));
    }

    /** Tests that a null start intersection is rejected. */
    @Test
    void testNullStart() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, null, "B", 1.0, 1.0));
    }

    /** Tests that a null end intersection is rejected. */
    @Test
    void testNullEnd() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", null, 1.0, 1.0));
    }

    /** Tests that a distance of zero is rejected. */
    @Test
    void testZeroDistance() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 0.0, 1.0));
    }

    /** Tests that a negative distance is rejected. */
    @Test
    void testNegativeDistance() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", -5.0, 1.0));
    }

    /** Tests that a NaN distance is rejected. */
    @Test
    void testNaNDistance() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", Double.NaN, 1.0));
    }

    /** Tests that a speed limit of zero is rejected. */
    @Test
    void testZeroSpeedLimit() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 1.0, 0.0));
    }

    /** Tests that a negative speed limit is rejected. */
    @Test
    void testNegativeSpeedLimit() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 1.0, -5.0));
    }

    /** Tests that an infinite speed limit is rejected. */
    @Test
    void testInfiniteSpeedLimit() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 1.0, Double.POSITIVE_INFINITY));
    }

    /** Tests that the constructor rejects a negative traffic delay. */
    @Test
    void testNegativeDelayInConstructor() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 1.0, 1.0, -0.1));
    }

    /** Tests that setTrafficDelay stores the new delay. */
    @Test
    void testSetTrafficDelay() {
        myRoad.setTrafficDelay(30.0);
        assertEquals(30.0, myRoad.getTrafficDelay(), DELTA);
    }

    /** Tests that a negative delay is rejected and the old delay is kept. */
    @Test
    void testSetTrafficDelayNegative() {
        myRoad.setTrafficDelay(30.0);
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setTrafficDelay(-1.0));
        assertEquals(30.0, myRoad.getTrafficDelay(), DELTA);
    }

    /** Tests that setTrafficDelay rejects NaN. */
    @Test
    void testSetTrafficDelayNaN() {
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setTrafficDelay(Double.NaN));
    }

    /** Tests that a road can be blocked and unblocked. */
    @Test
    void testSetBlocked() {
        myRoad.setBlocked(true);
        assertTrue(myRoad.isBlocked());
        myRoad.setBlocked(false);
        assertFalse(myRoad.isBlocked());
    }

    /** Tests the travel time at the speed limit with no delay. */
    @Test
    void testTravelTime() {
        assertEquals(0.5, myRoad.getTravelTime(), DELTA);
    }

    /** Tests that the traffic delay is added to the travel time. */
    @Test
    void testTravelTimeWithDelay() {
        myRoad.setTrafficDelay(15.0);
        assertEquals(0.75, myRoad.getTravelTime(), DELTA);
    }

    /** Tests the travel time at a given speed. */
    @Test
    void testTravelTimeAtSpeed() {
        assertEquals(1.0, myRoad.getTravelTime(30.0), DELTA);
    }

    /** Tests the travel time at a given speed plus the traffic delay. */
    @Test
    void testTravelTimeAtSpeedWithDelay() {
        myRoad.setTrafficDelay(30.0);
        assertEquals(1.5, myRoad.getTravelTime(30.0), DELTA);
    }

    /** Tests that a speed of zero is rejected. */
    @Test
    void testTravelTimeZeroSpeed() {
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.getTravelTime(0.0));
    }

    /** Tests that a negative speed is rejected. */
    @Test
    void testTravelTimeNegativeSpeed() {
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.getTravelTime(-10.0));
    }

    /** Tests that toString shows the ends and does not say BLOCKED for an open road. */
    @Test
    void testToString() {
        assertTrue(myRoad.toString().contains("A -> B"));
        assertFalse(myRoad.toString().contains("BLOCKED"));
    }

    /** Tests that toString says BLOCKED for a blocked road. */
    @Test
    void testToStringBlocked() {
        myRoad.setBlocked(true);
        assertTrue(myRoad.toString().contains("BLOCKED"));
    }

    // ---------- added: more validation ----------

    /** Tests that an infinite distance is rejected. */
    @Test
    void testInfiniteDistance() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", Double.POSITIVE_INFINITY, 1.0));
    }

    /** Tests that a NaN speed limit is rejected. */
    @Test
    void testNaNSpeedLimit() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 1.0, Double.NaN));
    }

    /** Tests that the constructor rejects a NaN traffic delay. */
    @Test
    void testNaNDelayInConstructor() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 1.0, 1.0, Double.NaN));
    }

    /** Tests that setTrafficDelay rejects an infinite delay. */
    @Test
    void testSetTrafficDelayInfinite() {
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setTrafficDelay(Double.POSITIVE_INFINITY));
    }

    /** Tests that a NaN or infinite speed is rejected. */
    @Test
    void testTravelTimeNaNOrInfiniteSpeed() {
        assertThrows(IllegalArgumentException.class, () -> myRoad.getTravelTime(Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.getTravelTime(Double.POSITIVE_INFINITY));
    }

    // ---------- added: hasDelay ----------

    /** Tests that hasDelay is true only when the delay is above zero. */
    @Test
    void testHasDelay() {
        assertFalse(myRoad.hasDelay());
        myRoad.setTrafficDelay(5.0);
        assertTrue(myRoad.hasDelay());
        myRoad.setTrafficDelay(0.0);
        assertFalse(myRoad.hasDelay());
    }

    // ---------- added: shape ----------

    /** Tests that a new road has no shape points. */
    @Test
    void testShapeEmptyByDefault() {
        assertTrue(myRoad.getShape().isEmpty());
    }

    /** Tests that setShape stores the points in order. */
    @Test
    void testSetShape() {
        myRoad.setShape(List.of(new int[] {1, 2}, new int[] {3, 4}, new int[] {5, 6}));
        final List<int[]> shape = myRoad.getShape();
        assertEquals(3, shape.size());
        assertArrayEquals(new int[] {1, 2}, shape.get(0));
        assertArrayEquals(new int[] {5, 6}, shape.get(2));
    }

    /** Tests that an empty shape clears the old shape. */
    @Test
    void testSetShapeEmptyMeansStraightLine() {
        myRoad.setShape(List.of(new int[] {1, 2}, new int[] {3, 4}));
        myRoad.setShape(List.of());
        assertTrue(myRoad.getShape().isEmpty());
    }

    /** Tests that changing the list passed to setShape does not change the road. */
    @Test
    void testShapeIsCopiedOnSet() {
        final int[] point = {1, 2};
        final List<int[]> points = new ArrayList<>(List.of(point, new int[] {3, 4}));
        myRoad.setShape(points);
        point[0] = 99;
        points.clear();
        assertEquals(2, myRoad.getShape().size());
        assertArrayEquals(new int[] {1, 2}, myRoad.getShape().get(0));
    }

    /** Tests that the shape returned by getShape cannot change the road. */
    @Test
    void testShapeIsCopiedOnGet() {
        myRoad.setShape(List.of(new int[] {1, 2}, new int[] {3, 4}));
        myRoad.getShape().get(0)[0] = 99;
        assertArrayEquals(new int[] {1, 2}, myRoad.getShape().get(0));
        assertThrows(UnsupportedOperationException.class,
                () -> myRoad.getShape().add(new int[] {5, 6}));
    }

    /** Tests that a null shape is rejected. */
    @Test
    void testSetShapeNull() {
        assertThrows(IllegalArgumentException.class, () -> myRoad.setShape(null));
    }

    /** Tests that a null point or a point without exactly two values is rejected. */
    @Test
    void testSetShapeBadPoint() {
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setShape(Arrays.asList(new int[] {1, 2}, null)));
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setShape(List.of(new int[] {1, 2, 3})));
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setShape(List.of(new int[] {1})));
    }

    /** Tests that a rejected shape leaves the old shape in place. */
    @Test
    void testBadShapeKeepsOldShape() {
        myRoad.setShape(List.of(new int[] {1, 2}, new int[] {3, 4}));
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setShape(List.of(new int[] {5, 6}, new int[] {7})));
        assertArrayEquals(new int[] {3, 4}, myRoad.getShape().get(1));
    }

    // ---------- added: equals and hashCode ----------

    /** Tests that roads with the same ID are equal and have the same hash code. */
    @Test
    void testEqualsUsesIdOnly() {
        final Road sameId = new Road(7, "X", "Y", 1.0, 5.0);
        sameId.setBlocked(true);
        assertEquals(myRoad, sameId);
        assertEquals(myRoad.hashCode(), sameId.hashCode());
    }

    /** Tests that a road is not equal to a different road, another type or null. */
    @Test
    void testNotEqual() {
        assertNotEquals(myRoad, new Road(8, "A", "B", 30.0, 60.0));
        assertNotEquals(myRoad, "Road 7");
        assertNotEquals(myRoad, null);
        assertEquals(myRoad, myRoad);
    }

    /** Tests that toString shows the ID, distance and speed limit. */
    @Test
    void testToStringDetails() {
        final String text = myRoad.toString();
        assertTrue(text.contains("Road 7"));
        assertTrue(text.contains("30.0 mi"));
        assertTrue(text.contains("60.0 mph"));
    }
}
