/*
 * TCSS 360 - Software Development and Quality Assurance Techniques
 * Group Project: Car Route Planner
 */

package model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests for the Intersection class.
 *
 * @author Felix Kiama
 * @version 6 December 2026
 */
class IntersectionTest {

    /** A road from A to B used by the tests. */
    private final Road myRoad = new Road(0, "A", "B", 1.0, 30);

    /** A second road from B to A used by the tests. */
    private final Road myOtherRoad = new Road(1, "B", "A", 1.0, 30);

    /** The name-only constructor makes an open intersection at (0, 0) with no roads. */
    @Test
    void testNameConstructorDefaults() {
        final Intersection intersection = new Intersection("A");
        assertEquals("A", intersection.getName());
        assertEquals("A", intersection.getId());
        assertEquals(0, intersection.getX());
        assertEquals(0, intersection.getY());
        assertFalse(intersection.isBlocked());
        assertEquals(0, intersection.getConnectedRoadCount());
    }

    /** The coordinate constructor stores the position and blocked state. */
    @Test
    void testCoordinateConstructor() {
        final Intersection intersection = new Intersection("A", 120, 45, true);
        assertEquals(120, intersection.getX());
        assertEquals(45, intersection.getY());
        assertTrue(intersection.isBlocked());
    }

    /** A null name is rejected. */
    @Test
    void testNullName() {
        assertThrows(NullPointerException.class, () -> new Intersection(null));
    }

    /** An empty or whitespace-only name is rejected. */
    @Test
    void testBlankName() {
        assertThrows(IllegalArgumentException.class, () -> new Intersection(""));
        assertThrows(IllegalArgumentException.class, () -> new Intersection("   "));
    }

    /** The road list given to the constructor is copied. */
    @Test
    void testListConstructorCopiesList() {
        final List<Road> roads = new ArrayList<>(List.of(myRoad));
        final Intersection intersection = new Intersection("A", roads);
        roads.add(myOtherRoad);
        assertEquals(1, intersection.getConnectedRoadCount());
        assertTrue(intersection.hasRoad(myRoad));
        assertFalse(intersection.hasRoad(myOtherRoad));
    }

    /** A road list with the same road twice is rejected. */
    @Test
    void testListConstructorDuplicateRoad() {
        assertThrows(IllegalArgumentException.class,
                () -> new Intersection("A", List.of(myRoad, myRoad)));
    }

    /** A null road list, or a null road in the list, is rejected. */
    @Test
    void testListConstructorNulls() {
        assertThrows(NullPointerException.class, () -> new Intersection("A", null));
        assertThrows(NullPointerException.class,
                () -> new Intersection("A", Arrays.asList(myRoad, null)));
    }

    /** Adding a road connects it to the intersection. */
    @Test
    void testAddRoad() {
        final Intersection intersection = new Intersection("A");
        intersection.addRoad(myRoad);
        assertTrue(intersection.hasRoad(myRoad));
        assertEquals(List.of(myRoad), intersection.getRoadsConnected());
    }

    /** Adding a road that is already connected is rejected. */
    @Test
    void testAddDuplicateRoad() {
        final Intersection intersection = new Intersection("A");
        intersection.addRoad(myRoad);
        assertThrows(IllegalArgumentException.class, () -> intersection.addRoad(myRoad));
        assertEquals(1, intersection.getConnectedRoadCount());
    }

    /** A null road cannot be added or looked up. */
    @Test
    void testNullRoad() {
        final Intersection intersection = new Intersection("A");
        assertThrows(NullPointerException.class, () -> intersection.addRoad(null));
        assertThrows(NullPointerException.class, () -> intersection.hasRoad(null));
    }

    /** The connected road list cannot be changed from outside. */
    @Test
    void testRoadsConnectedIsUnmodifiable() {
        final Intersection intersection = new Intersection("A");
        assertThrows(UnsupportedOperationException.class,
                () -> intersection.getRoadsConnected().add(myRoad));
    }

    /** An intersection can be blocked and unblocked. */
    @Test
    void testSetBlocked() {
        final Intersection intersection = new Intersection("A");
        intersection.setBlocked(true);
        assertTrue(intersection.isBlocked());
        intersection.setBlocked(false);
        assertFalse(intersection.isBlocked());
    }

    /** Intersections are equal when their names match, whatever else differs. */
    @Test
    void testEqualsAndHashCodeUseName() {
        final Intersection first = new Intersection("A", 0, 0, false);
        final Intersection second = new Intersection("A", 50, 70, true);
        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
        assertNotEquals(first, new Intersection("B"));
        assertNotEquals(first, "A");
        assertNotEquals(first, null);
    }
}
