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
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for the MapGraph class.
 *
 * @author Felix Kiama
 * @version 6 December 2026
 */
class MapGraphTest {

    /** The graph used by each test. */
    private MapGraph myGraph;

    /** Intersection A of the test graph. */
    private Intersection myA;

    /** Intersection B of the test graph. */
    private Intersection myB;

    /** Builds a graph with intersections A and B and no roads before each test. */
    @BeforeEach
    void setUp() {
        myGraph = new MapGraph();
        myA = new Intersection("A");
        myB = new Intersection("B");
        myGraph.addIntersection(myA);
        myGraph.addIntersection(myB);
    }

    /** A new graph has no intersections or roads. */
    @Test
    void testNewGraphIsEmpty() {
        final MapGraph graph = new MapGraph();
        assertTrue(graph.isEmpty());
        assertTrue(graph.getIntersections().isEmpty());
        assertTrue(graph.getRoads().isEmpty());
    }

    /** The list constructor adds every intersection and road it is given. */
    @Test
    void testListConstructor() {
        final Intersection a = new Intersection("A");
        final Intersection b = new Intersection("B");
        final Road road = new Road(0, "A", "B", 1.0, 30);
        final MapGraph graph = new MapGraph(List.of(a, b), List.of(road));
        assertEquals(List.of(a, b), graph.getIntersections());
        assertEquals(List.of(road), graph.getRoads());
        assertTrue(a.hasRoad(road));
    }

    /** The list constructor rejects null lists. */
    @Test
    void testListConstructorNullLists() {
        assertThrows(NullPointerException.class, () -> new MapGraph(null, new ArrayList<>()));
        assertThrows(NullPointerException.class, () -> new MapGraph(new ArrayList<>(), null));
    }

    /** An added intersection is in the graph and the returned list. */
    @Test
    void testAddIntersection() {
        final Intersection c = new Intersection("C");
        final List<Intersection> all = myGraph.addIntersection(c);
        assertTrue(all.contains(c));
        assertTrue(myGraph.containsIntersection(c));
        assertFalse(myGraph.isEmpty());
    }

    /** An intersection whose name is already in the graph is rejected. */
    @Test
    void testAddDuplicateIntersection() {
        assertThrows(IllegalArgumentException.class,
                () -> myGraph.addIntersection(new Intersection("A", 10, 10, false)));
        assertEquals(2, myGraph.getIntersections().size());
    }

    /** A null intersection or road cannot be added, and a null intersection cannot be looked up. */
    @Test
    void testNullArguments() {
        assertThrows(NullPointerException.class, () -> myGraph.addIntersection(null));
        assertThrows(NullPointerException.class, () -> myGraph.containsIntersection(null));
        assertThrows(NullPointerException.class, () -> myGraph.addRoad(null));
    }

    /** containsIntersection matches by name and is false for unknown names. */
    @Test
    void testContainsIntersectionByName() {
        assertTrue(myGraph.containsIntersection(new Intersection("A")));
        assertFalse(myGraph.containsIntersection(new Intersection("Z")));
    }

    /** An added road is in the graph and connected to both of its intersections. */
    @Test
    void testAddRoadConnectsBothEnds() {
        final Road road = new Road(0, "A", "B", 1.0, 30);
        myGraph.addRoad(road);
        assertEquals(List.of(road), myGraph.getRoads());
        assertTrue(myA.hasRoad(road));
        assertTrue(myB.hasRoad(road));
    }

    /** A road whose ID is already in the graph is rejected. */
    @Test
    void testAddDuplicateRoadId() {
        myGraph.addRoad(new Road(0, "A", "B", 1.0, 30));
        assertThrows(IllegalArgumentException.class,
                () -> myGraph.addRoad(new Road(0, "B", "A", 1.0, 30)));
        assertEquals(1, myGraph.getRoads().size());
    }

    /** A road to an intersection that is not in the graph is rejected and not added. */
    @Test
    void testAddRoadUnknownEndpoint() {
        assertThrows(IllegalArgumentException.class,
                () -> myGraph.addRoad(new Road(0, "A", "Z", 1.0, 30)));
        assertTrue(myGraph.getRoads().isEmpty());
        assertEquals(0, myA.getConnectedRoadCount());
    }

    /** A road that starts and ends at the same intersection is recorded once. */
    @Test
    void testSelfLoopRecordedOnce() {
        final Road loop = new Road(0, "A", "A", 1.0, 30);
        myGraph.addRoad(loop);
        assertEquals(1, myA.getConnectedRoadCount());
        assertEquals(List.of(loop), myGraph.getRoute(myA));
    }

    /** getRoute returns only the roads that start at the intersection. */
    @Test
    void testGetRouteOnlyLeavingRoads() {
        final Road aToB = new Road(0, "A", "B", 1.0, 30);
        final Road bToA = new Road(1, "B", "A", 1.0, 30);
        myGraph.addRoad(aToB);
        myGraph.addRoad(bToA);
        assertEquals(List.of(aToB), myGraph.getRoute(myA));
        assertEquals(List.of(bToA), myGraph.getRoute(myB));
    }

    /** getRoute is empty for an intersection with no roads leaving it. */
    @Test
    void testGetRouteNoLeavingRoads() {
        myGraph.addRoad(new Road(0, "A", "B", 1.0, 30));
        assertTrue(myGraph.getRoute(myB).isEmpty());
    }

    /** getRoute rejects an intersection that is not in the graph, or null. */
    @Test
    void testGetRouteUnknownOrNull() {
        assertThrows(IllegalArgumentException.class,
                () -> myGraph.getRoute(new Intersection("Z")));
        assertThrows(NullPointerException.class, () -> myGraph.getRoute(null));
    }

    /** The lists the graph returns cannot be changed from outside. */
    @Test
    void testReturnedListsAreUnmodifiable() {
        final Road road = new Road(0, "A", "B", 1.0, 30);
        myGraph.addRoad(road);
        assertThrows(UnsupportedOperationException.class,
                () -> myGraph.getIntersections().add(new Intersection("C")));
        assertThrows(UnsupportedOperationException.class,
                () -> myGraph.getRoads().add(road));
        assertThrows(UnsupportedOperationException.class,
                () -> myGraph.getRoute(myA).add(road));
    }
}
