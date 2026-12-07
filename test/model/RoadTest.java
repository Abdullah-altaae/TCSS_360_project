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

    private static final double DELTA = 0.0001;

    private Road myRoad;

    @BeforeEach
    void setUp() {
        myRoad = new Road(7, "A", "B", 30.0, 60.0);
    }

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

    @Test
    void testConstructorWithDelay() {
        Road road = new Road(1, "A", "B", 10.0, 20.0, 15.0);
        assertEquals(15.0, road.getTrafficDelay(), DELTA);
        assertFalse(road.isBlocked());
    }

    @Test
    void testIdZero() {
        Road road = new Road(0, "A", "B", 1.0, 1.0);
        assertEquals(0, road.getId());
    }

    @Test
    void testNegativeId() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(-1, "A", "B", 1.0, 1.0));
    }

    @Test
    void testNullStart() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, null, "B", 1.0, 1.0));
    }

    @Test
    void testNullEnd() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", null, 1.0, 1.0));
    }

    @Test
    void testZeroDistance() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 0.0, 1.0));
    }

    @Test
    void testNegativeDistance() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", -5.0, 1.0));
    }

    @Test
    void testNaNDistance() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", Double.NaN, 1.0));
    }

    @Test
    void testZeroSpeedLimit() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 1.0, 0.0));
    }

    @Test
    void testNegativeSpeedLimit() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 1.0, -5.0));
    }

    @Test
    void testInfiniteSpeedLimit() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 1.0, Double.POSITIVE_INFINITY));
    }

    @Test
    void testNegativeDelayInConstructor() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 1.0, 1.0, -0.1));
    }

    @Test
    void testSetTrafficDelay() {
        myRoad.setTrafficDelay(30.0);
        assertEquals(30.0, myRoad.getTrafficDelay(), DELTA);
    }

    @Test
    void testSetTrafficDelayNegative() {
        myRoad.setTrafficDelay(30.0);
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setTrafficDelay(-1.0));
        assertEquals(30.0, myRoad.getTrafficDelay(), DELTA);
    }

    @Test
    void testSetTrafficDelayNaN() {
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setTrafficDelay(Double.NaN));
    }

    @Test
    void testSetBlocked() {
        myRoad.setBlocked(true);
        assertTrue(myRoad.isBlocked());
        myRoad.setBlocked(false);
        assertFalse(myRoad.isBlocked());
    }

    @Test
    void testTravelTime() {
        assertEquals(0.5, myRoad.getTravelTime(), DELTA);
    }

    @Test
    void testTravelTimeWithDelay() {
        myRoad.setTrafficDelay(15.0);
        assertEquals(0.75, myRoad.getTravelTime(), DELTA);
    }

    @Test
    void testTravelTimeAtSpeed() {
        assertEquals(1.0, myRoad.getTravelTime(30.0), DELTA);
    }

    @Test
    void testTravelTimeAtSpeedWithDelay() {
        myRoad.setTrafficDelay(30.0);
        assertEquals(1.5, myRoad.getTravelTime(30.0), DELTA);
    }

    @Test
    void testTravelTimeZeroSpeed() {
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.getTravelTime(0.0));
    }

    @Test
    void testTravelTimeNegativeSpeed() {
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.getTravelTime(-10.0));
    }

    @Test
    void testToString() {
        assertTrue(myRoad.toString().contains("A -> B"));
        assertFalse(myRoad.toString().contains("BLOCKED"));
    }

    @Test
    void testToStringBlocked() {
        myRoad.setBlocked(true);
        assertTrue(myRoad.toString().contains("BLOCKED"));
    }

    // ---------- added: more validation ----------

    @Test
    void testInfiniteDistance() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", Double.POSITIVE_INFINITY, 1.0));
    }

    @Test
    void testNaNSpeedLimit() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 1.0, Double.NaN));
    }

    @Test
    void testNaNDelayInConstructor() {
        assertThrows(IllegalArgumentException.class,
                () -> new Road(1, "A", "B", 1.0, 1.0, Double.NaN));
    }

    @Test
    void testSetTrafficDelayInfinite() {
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setTrafficDelay(Double.POSITIVE_INFINITY));
    }

    @Test
    void testTravelTimeNaNOrInfiniteSpeed() {
        assertThrows(IllegalArgumentException.class, () -> myRoad.getTravelTime(Double.NaN));
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.getTravelTime(Double.POSITIVE_INFINITY));
    }

    // ---------- added: hasDelay ----------

    @Test
    void testHasDelay() {
        assertFalse(myRoad.hasDelay());
        myRoad.setTrafficDelay(5.0);
        assertTrue(myRoad.hasDelay());
        myRoad.setTrafficDelay(0.0);
        assertFalse(myRoad.hasDelay());
    }

    // ---------- added: shape ----------

    @Test
    void testShapeEmptyByDefault() {
        assertTrue(myRoad.getShape().isEmpty());
    }

    @Test
    void testSetShape() {
        myRoad.setShape(List.of(new int[] {1, 2}, new int[] {3, 4}, new int[] {5, 6}));
        final List<int[]> shape = myRoad.getShape();
        assertEquals(3, shape.size());
        assertArrayEquals(new int[] {1, 2}, shape.get(0));
        assertArrayEquals(new int[] {5, 6}, shape.get(2));
    }

    @Test
    void testSetShapeEmptyMeansStraightLine() {
        myRoad.setShape(List.of(new int[] {1, 2}, new int[] {3, 4}));
        myRoad.setShape(List.of());
        assertTrue(myRoad.getShape().isEmpty());
    }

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

    @Test
    void testShapeIsCopiedOnGet() {
        myRoad.setShape(List.of(new int[] {1, 2}, new int[] {3, 4}));
        myRoad.getShape().get(0)[0] = 99;
        assertArrayEquals(new int[] {1, 2}, myRoad.getShape().get(0));
        assertThrows(UnsupportedOperationException.class,
                () -> myRoad.getShape().add(new int[] {5, 6}));
    }

    @Test
    void testSetShapeNull() {
        assertThrows(IllegalArgumentException.class, () -> myRoad.setShape(null));
    }

    @Test
    void testSetShapeBadPoint() {
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setShape(Arrays.asList(new int[] {1, 2}, null)));
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setShape(List.of(new int[] {1, 2, 3})));
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setShape(List.of(new int[] {1})));
    }

    @Test
    void testBadShapeKeepsOldShape() {
        myRoad.setShape(List.of(new int[] {1, 2}, new int[] {3, 4}));
        assertThrows(IllegalArgumentException.class,
                () -> myRoad.setShape(List.of(new int[] {5, 6}, new int[] {7})));
        assertArrayEquals(new int[] {3, 4}, myRoad.getShape().get(1));
    }

    // ---------- added: equals and hashCode ----------

    @Test
    void testEqualsUsesIdOnly() {
        final Road sameId = new Road(7, "X", "Y", 1.0, 5.0);
        sameId.setBlocked(true);
        assertEquals(myRoad, sameId);
        assertEquals(myRoad.hashCode(), sameId.hashCode());
    }

    @Test
    void testNotEqual() {
        assertNotEquals(myRoad, new Road(8, "A", "B", 30.0, 60.0));
        assertNotEquals(myRoad, "Road 7");
        assertNotEquals(myRoad, null);
        assertEquals(myRoad, myRoad);
    }

    @Test
    void testToStringDetails() {
        final String text = myRoad.toString();
        assertTrue(text.contains("Road 7"));
        assertTrue(text.contains("30.0 mi"));
        assertTrue(text.contains("60.0 mph"));
    }
}
