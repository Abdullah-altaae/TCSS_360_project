/*
 * TCSS 360 - Software Development and Quality Assurance Techniques
 * Group Project: Car Route Planner
 */

package model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests for the Route class.
 *
 * @author Felix Kiama
 * @version 6 December 2026
 */
class RouteTest {

    /** A 1.5 mile road from A to B with ID 2. */
    private final Road myFirstRoad = new Road(2, "A", "B", 1.5, 30);

    /** A 2.25 mile road from B to C with ID 0. */
    private final Road mySecondRoad = new Road(0, "B", "C", 2.25, 30);

    /** A new route is unsaved and keeps its start, end and path. */
    @Test
    void testNewRouteIsUnsaved() {
        final Route route = new Route("A", "C", List.of(myFirstRoad, mySecondRoad));
        assertEquals(Route.UNSAVED_ID, route.getId());
        assertFalse(route.isSaved());
        assertEquals("A", route.getStart());
        assertEquals("C", route.getEnd());
        assertEquals(List.of(myFirstRoad, mySecondRoad), route.getPath());
    }

    /** The distance is the sum of the road lengths. */
    @Test
    void testDistanceIsSumOfRoads() {
        final Route route = new Route("A", "C", List.of(myFirstRoad, mySecondRoad));
        assertEquals(3.75, route.getDistance(), 1e-9);
    }

    /** The path string lists road IDs in travel order, not sorted. */
    @Test
    void testPathStringInTravelOrder() {
        final Route route = new Route("A", "C", List.of(myFirstRoad, mySecondRoad));
        assertEquals("2,0", route.getPathString());
    }

    /** An empty path has no distance and an empty path string. */
    @Test
    void testEmptyPath() {
        final Route route = new Route("A", "A", List.of());
        assertEquals(0.0, route.getDistance(), 1e-9);
        assertEquals("", route.getPathString());
        assertTrue(route.getPath().isEmpty());
    }

    /** The path is copied and cannot be changed from outside. */
    @Test
    void testPathIsCopiedAndUnmodifiable() {
        final List<Road> roads = new ArrayList<>(List.of(myFirstRoad));
        final Route route = new Route("A", "B", roads);
        roads.add(mySecondRoad);
        assertEquals(1, route.getPath().size());
        assertThrows(UnsupportedOperationException.class,
                () -> route.getPath().add(mySecondRoad));
    }

    /** withId gives a saved copy with the same data and leaves the original unsaved. */
    @Test
    void testWithId() {
        final Route route = new Route("A", "C", List.of(myFirstRoad, mySecondRoad));
        final Route saved = route.withId(5);
        assertEquals(5, saved.getId());
        assertTrue(saved.isSaved());
        assertEquals("A", saved.getStart());
        assertEquals("C", saved.getEnd());
        assertEquals("2,0", saved.getPathString());
        assertEquals(3.75, saved.getDistance(), 1e-9);
        assertFalse(route.isSaved());
    }

    /** withId rejects IDs below 1, including UNSAVED_ID. */
    @Test
    void testWithIdBelowOne() {
        final Route route = new Route("A", "B", List.of(myFirstRoad));
        assertThrows(IllegalArgumentException.class, () -> route.withId(0));
        assertThrows(IllegalArgumentException.class, () -> route.withId(Route.UNSAVED_ID));
    }

    /** The constructor rejects an ID that is not UNSAVED_ID or at least 1. */
    @Test
    void testInvalidId() {
        assertThrows(IllegalArgumentException.class,
                () -> new Route(0, "A", "B", List.of(myFirstRoad)));
        assertThrows(IllegalArgumentException.class,
                () -> new Route(-5, "A", "B", List.of(myFirstRoad)));
    }

    /** A null start, end, path or road in the path is rejected. */
    @Test
    void testNullArguments() {
        assertThrows(NullPointerException.class,
                () -> new Route(null, "B", List.of(myFirstRoad)));
        assertThrows(NullPointerException.class,
                () -> new Route("A", null, List.of(myFirstRoad)));
        assertThrows(NullPointerException.class, () -> new Route("A", "B", null));
        assertThrows(NullPointerException.class,
                () -> new Route("A", "B", Arrays.asList(myFirstRoad, null)));
    }
}
