package model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Tests for the RoutePlanner class.
 *
 * @author Abdullah Altaae
 * @version 1 November 2026
 */
class RoutePlannerTest {

    /** Tolerance for comparing doubles. */
    private static final double DELTA = 0.0001;

    /** Intersection A, where most test routes start. */
    private Intersection myA;
    /** Intersection B, on the slow route from A to D. */
    private Intersection myB;
    /** Intersection C, on the fastest route from A to D. */
    private Intersection myC;
    /** Intersection D, where most test routes end. */
    private Intersection myD;
    /** Intersection E, which no road reaches. */
    private Intersection myE;

    /** Road from A to B: 2 hours. */
    private Road myAB;
    /** Road from B to D: 2 hours. */
    private Road myBD;
    /** Road from A to C: half an hour. */
    private Road myAC;
    /** Road from C to D: half an hour. */
    private Road myCD;
    /** Direct road from A to D: 3 hours. */
    private Road myAD;
    /** The only road back from D to A: 6 minutes. */
    private Road myDA;

    /** The map holding the test intersections and roads. */
    private MapGraph myGraph;
    /** The planner under test, with no simulator. */
    private RoutePlanner myPlanner;

    /** Creates the test class. */
    RoutePlannerTest() {
    }

    /** Builds the test map and a planner for it before each test. */
    @BeforeEach
    void setUp() {
        myA = new Intersection("A", 0, 0, false);
        myB = new Intersection("B", 1, 1, false);
        myC = new Intersection("C", 1, -1, false);
        myD = new Intersection("D", 2, 0, false);
        myE = new Intersection("E", 9, 9, false);

        // A to D through B takes 4 hours, through C takes 1 hour,
        // and the direct road takes 3 hours
        myAB = new Road(1, "A", "B", 120.0, 60.0);
        myBD = new Road(2, "B", "D", 120.0, 60.0);
        myAC = new Road(3, "A", "C", 30.0, 60.0);
        myCD = new Road(4, "C", "D", 30.0, 60.0);
        myAD = new Road(5, "A", "D", 90.0, 30.0);
        myDA = new Road(6, "D", "A", 6.0, 60.0);

        myGraph = new MapGraph(
                new ArrayList<>(Arrays.asList(myA, myB, myC, myD, myE)),
                new ArrayList<>(Arrays.asList(myAB, myBD, myAC, myCD, myAD, myDA)));
        myPlanner = new RoutePlanner(myGraph);
    }

    /** Tests that a null map is rejected. */
    @Test
    void testNullGraph() {
        assertThrows(IllegalArgumentException.class,
                () -> new RoutePlanner(null));
    }

    /** Tests that a null simulator is rejected by the two-argument constructor. */
    @Test
    void testNullRoads() {
        assertThrows(IllegalArgumentException.class,
                () -> new RoutePlanner(myGraph, null));
    }

    /** Tests that findRoute rejects a null start. */
    @Test
    void testNullStart() {
        assertThrows(IllegalArgumentException.class,
                () -> myPlanner.findRoute(null, myD));
    }

    /** Tests that findRoute rejects a null end. */
    @Test
    void testNullEnd() {
        assertThrows(IllegalArgumentException.class,
                () -> myPlanner.findRoute(myA, null));
    }

    /** Tests that findRoute picks the fastest route, A to C to D. */
    @Test
    void testFastestRoute() {
        assertEquals(List.of(myAC, myCD), myPlanner.findRoute(myA, myD));
    }

    /** Tests that the route starts at A, ends at D and each road joins the next. */
    @Test
    void testRouteIsConnected() {
        List<Road> route = myPlanner.findRoute(myA, myD);
        assertEquals("A", route.get(0).getStart());
        assertEquals("D", route.get(route.size() - 1).getEnd());
        for (int i = 1; i < route.size(); i++) {
            assertEquals(route.get(i - 1).getEnd(), route.get(i).getStart());
        }
    }

    /** Tests a route made of a single road. */
    @Test
    void testOneRoadRoute() {
        assertEquals(List.of(myAB), myPlanner.findRoute(myA, myB));
    }

    /** Tests that heavy traffic on the fastest route makes the planner pick another. */
    @Test
    void testTrafficChangesRoute() {
        myCD.setTrafficDelay(300.0);
        assertEquals(List.of(myAD), myPlanner.findRoute(myA, myD));
    }

    /** Tests that roads are only driven in their own direction. */
    @Test
    void testOneWayRoads() {
        assertEquals(List.of(myDA), myPlanner.findRoute(myD, myA));
        assertEquals(List.of(myBD, myDA), myPlanner.findRoute(myB, myA));
        myDA.setBlocked(true);
        assertTrue(myPlanner.findRoute(myD, myA).isEmpty());
    }

    /** Tests that a blocked road is avoided. */
    @Test
    void testBlockedRoad() {
        myAC.setBlocked(true);
        assertEquals(List.of(myAD), myPlanner.findRoute(myA, myD));
    }

    /** Tests that a blocked intersection is avoided. */
    @Test
    void testBlockedIntersection() {
        myC.setBlocked(true);
        assertEquals(List.of(myAD), myPlanner.findRoute(myA, myD));
    }

    /** Tests that the slowest route is used when the faster ones are blocked. */
    @Test
    void testSlowRouteWhenOthersBlocked() {
        myAC.setBlocked(true);
        myAD.setBlocked(true);
        assertEquals(List.of(myAB, myBD), myPlanner.findRoute(myA, myD));
    }

    /** Tests that an unblocked road can be used again. */
    @Test
    void testUnblockRoad() {
        myAC.setBlocked(true);
        myPlanner.findRoute(myA, myD);
        myAC.setBlocked(false);
        assertEquals(List.of(myAC, myCD), myPlanner.findRoute(myA, myD));
    }

    /** Tests that there is no route from a blocked start. */
    @Test
    void testBlockedStart() {
        myA.setBlocked(true);
        assertTrue(myPlanner.findRoute(myA, myD).isEmpty());
    }

    /** Tests that there is no route to a blocked end. */
    @Test
    void testBlockedEnd() {
        myD.setBlocked(true);
        assertTrue(myPlanner.findRoute(myA, myD).isEmpty());
    }

    /** Tests that there is no route when every way is blocked. */
    @Test
    void testAllRoutesBlocked() {
        myAC.setBlocked(true);
        myAD.setBlocked(true);
        myAB.setBlocked(true);
        assertTrue(myPlanner.findRoute(myA, myD).isEmpty());
    }

    /** Tests that there is no route to an intersection no road reaches. */
    @Test
    void testNoRoute() {
        assertTrue(myPlanner.findRoute(myA, myE).isEmpty());
    }

    /** Tests that the route from an intersection to itself is empty. */
    @Test
    void testSameStartAndEnd() {
        assertTrue(myPlanner.findRoute(myA, myA).isEmpty());
    }

    /** Tests that there is no route to or from an intersection not on the map. */
    @Test
    void testIntersectionNotOnMap() {
        Intersection other = new Intersection("Z", 5, 5, false);
        assertTrue(myPlanner.findRoute(myA, other).isEmpty());
        assertTrue(myPlanner.findRoute(other, myA).isEmpty());
    }

    /** Tests that an empty map has no routes. */
    @Test
    void testEmptyMap() {
        RoutePlanner planner = new RoutePlanner(
                new MapGraph(new ArrayList<>(), new ArrayList<>()));
        assertTrue(planner.findRoute(myA, myD).isEmpty());
    }

    /** Tests that intersections and roads added after the planner is made are used. */
    @Test
    void testIntersectionAddedLater() {
        Intersection f = new Intersection("F", 3, 3, false);
        Road df = new Road(7, "D", "F", 60.0, 60.0);
        assertTrue(myPlanner.findRoute(myA, f).isEmpty());
        myGraph.addIntersection(f);
        myGraph.addRoad(df);
        assertEquals(List.of(myAC, myCD, df), myPlanner.findRoute(myA, f));
    }

    // ---------- setSimulator and getTravelTime ----------

    /** Tests that setSimulator rejects null. */
    @Test
    void testSetSimulatorNull() {
        assertThrows(IllegalArgumentException.class,
                () -> myPlanner.setSimulator(null));
    }

    /** Tests travel times at the speed limit when there is no simulator. */
    @Test
    void testTravelTimeWithoutSimulator() {
        assertEquals(0.5, myPlanner.getTravelTime(myAC), DELTA);
        assertEquals(3.0, myPlanner.getTravelTime(myAD), DELTA);
    }

    /** Tests that the traffic delay is added to the travel time. */
    @Test
    void testTravelTimeIncludesTraffic() {
        myAC.setTrafficDelay(30.0);
        assertEquals(1.0, myPlanner.getTravelTime(myAC), DELTA);
    }

    // ---------- getNormalTime and getSimulatedTime ----------

    /** Tests the normal time of a route. */
    @Test
    void testNormalTime() {
        assertEquals(1.0, myPlanner.getNormalTime(List.of(myAC, myCD)), DELTA);
        assertEquals(4.0, myPlanner.getNormalTime(List.of(myAB, myBD)), DELTA);
    }

    /** Tests that the normal time leaves out traffic delays. */
    @Test
    void testNormalTimeIgnoresTraffic() {
        myAC.setTrafficDelay(60.0);
        assertEquals(1.0, myPlanner.getNormalTime(List.of(myAC, myCD)), DELTA);
    }

    /** Tests the simulated time of a route with no traffic. */
    @Test
    void testSimulatedTime() {
        assertEquals(1.0, myPlanner.getSimulatedTime(List.of(myAC, myCD)), DELTA);
    }

    /** Tests that the simulated time includes traffic delays. */
    @Test
    void testSimulatedTimeIncludesTraffic() {
        myAC.setTrafficDelay(60.0);
        assertEquals(2.0, myPlanner.getSimulatedTime(List.of(myAC, myCD)), DELTA);
    }

    /** Tests that an empty route takes no time. */
    @Test
    void testTimesOfEmptyRoute() {
        assertEquals(0.0, myPlanner.getNormalTime(List.of()), DELTA);
        assertEquals(0.0, myPlanner.getSimulatedTime(List.of()), DELTA);
    }

    /** Tests that the time methods reject a null route. */
    @Test
    void testTimesOfNullRoute() {
        assertThrows(IllegalArgumentException.class,
                () -> myPlanner.getNormalTime(null));
        assertThrows(IllegalArgumentException.class,
                () -> myPlanner.getSimulatedTime(null));
    }

    // ---------- findAlternativeRoutes ----------

    /** Tests that alternative routes come fastest first, with no repeats. */
    @Test
    void testAlternativesFastestFirst() {
        // Skipping A->C or C->D both give the direct road, so there is only one
        // alternative even though three were asked for.
        List<List<Road>> routes = myPlanner.findAlternativeRoutes(myA, myD, 3);
        assertEquals(List.of(List.of(myAC, myCD), List.of(myAD)), routes);
    }

    /** Tests that the first alternative is the route findRoute returns. */
    @Test
    void testAlternativesFirstMatchesFindRoute() {
        List<List<Road>> routes = myPlanner.findAlternativeRoutes(myA, myD, 3);
        assertEquals(myPlanner.findRoute(myA, myD), routes.get(0));
    }

    /** Tests that asking for one route returns only the fastest. */
    @Test
    void testAlternativesCountOne() {
        assertEquals(List.of(List.of(myAC, myCD)),
                myPlanner.findAlternativeRoutes(myA, myD, 1));
    }

    /** Tests that alternative routes are sorted by travel time. */
    @Test
    void testAlternativesSortedByTime() {
        // Add a second way around: A -> E -> D taking 2 hours.
        Road ae = new Road(7, "A", "E", 60.0, 60.0);
        Road ed = new Road(8, "E", "D", 60.0, 60.0);
        myGraph.addRoad(ae);
        myGraph.addRoad(ed);
        List<List<Road>> routes = myPlanner.findAlternativeRoutes(myA, myD, 3);
        assertEquals(List.of(List.of(myAC, myCD), List.of(ae, ed)), routes);
    }

    /** Tests that no two alternative routes are the same. */
    @Test
    void testAlternativesAreDifferent() {
        List<List<Road>> routes = myPlanner.findAlternativeRoutes(myA, myD, 5);
        for (int i = 0; i < routes.size(); i++) {
            for (int j = i + 1; j < routes.size(); j++) {
                assertFalse(routes.get(i).equals(routes.get(j)));
            }
        }
    }

    /** Tests that alternative routes avoid blocked roads. */
    @Test
    void testAlternativesSkipBlockedRoads() {
        myAD.setBlocked(true);
        assertEquals(List.of(List.of(myAC, myCD), List.of(myAB, myBD)),
                myPlanner.findAlternativeRoutes(myA, myD, 3));
    }

    /** Tests that only one route is returned when only one exists. */
    @Test
    void testAlternativesOnlyOneRoute() {
        assertEquals(List.of(List.of(myDA)),
                myPlanner.findAlternativeRoutes(myD, myA, 3));
    }

    /** Tests that no routes are returned when there is no route. */
    @Test
    void testAlternativesNoRoute() {
        assertTrue(myPlanner.findAlternativeRoutes(myA, myE, 3).isEmpty());
    }

    /** Tests that no routes are returned when the start is the end. */
    @Test
    void testAlternativesSameStartAndEnd() {
        assertTrue(myPlanner.findAlternativeRoutes(myA, myA, 3).isEmpty());
    }

    /** Tests that asking for zero routes is rejected. */
    @Test
    void testAlternativesCountZero() {
        assertThrows(IllegalArgumentException.class,
                () -> myPlanner.findAlternativeRoutes(myA, myD, 0));
    }

    /** Tests that findAlternativeRoutes rejects a null start or end. */
    @Test
    void testAlternativesNullStartOrEnd() {
        assertThrows(IllegalArgumentException.class,
                () -> myPlanner.findAlternativeRoutes(null, myD, 2));
        assertThrows(IllegalArgumentException.class,
                () -> myPlanner.findAlternativeRoutes(myA, null, 2));
    }

    // ---------- weather (with an EnvironmentSimulator) ----------

    /** Tests that snow halves the driving speed. */
    @Test
    void testTravelTimeInSnow() {
        EnvironmentSimulator simulator = new EnvironmentSimulator(myGraph);
        RoutePlanner planner = new RoutePlanner(myGraph, simulator);
        simulator.setWeather(EnvironmentSimulator.WeatherCondition.SNOWY);
        // 30 miles at half of 60 mph.
        assertEquals(1.0, planner.getTravelTime(myAC), DELTA);
    }

    /** Tests that rain slows driving and the traffic delay is still added. */
    @Test
    void testTravelTimeInRainWithTraffic() {
        EnvironmentSimulator simulator = new EnvironmentSimulator(myGraph);
        RoutePlanner planner = new RoutePlanner(myGraph, simulator);
        simulator.setWeather(EnvironmentSimulator.WeatherCondition.RAINY);
        myAC.setTrafficDelay(30.0);
        // 30 miles at 48 mph, plus half an hour.
        assertEquals(30.0 / 48.0 + 0.5, planner.getTravelTime(myAC), DELTA);
    }

    /** Tests that clear weather gives the same times and routes as no simulator. */
    @Test
    void testClearWeatherSameAsNoSimulator() {
        RoutePlanner planner = new RoutePlanner(myGraph, new EnvironmentSimulator(myGraph));
        assertEquals(myPlanner.getTravelTime(myAD), planner.getTravelTime(myAD), DELTA);
        assertEquals(myPlanner.findRoute(myA, myD), planner.findRoute(myA, myD));
    }

    /** Tests that a simulator set after the planner is made is used. */
    @Test
    void testSetSimulatorLater() {
        EnvironmentSimulator simulator = new EnvironmentSimulator(myGraph);
        simulator.setWeather(EnvironmentSimulator.WeatherCondition.SNOWY);
        assertEquals(0.5, myPlanner.getTravelTime(myAC), DELTA);
        myPlanner.setSimulator(simulator);
        assertEquals(1.0, myPlanner.getTravelTime(myAC), DELTA);
    }

    /** Tests that weather changes the simulated time but not the normal time. */
    @Test
    void testWeatherChangesSimulatedButNotNormalTime() {
        EnvironmentSimulator simulator = new EnvironmentSimulator(myGraph);
        RoutePlanner planner = new RoutePlanner(myGraph, simulator);
        List<Road> route = List.of(myAC, myCD);
        simulator.setWeather(EnvironmentSimulator.WeatherCondition.SNOWY);
        assertEquals(1.0, planner.getNormalTime(route), DELTA);
        assertEquals(2.0, planner.getSimulatedTime(route), DELTA);
    }

    /** Tests that snow can change which route is fastest. */
    @Test
    void testWeatherCanChangeFastestRoute() {
        // Weather slows driving but not traffic delays. With 150 minutes of
        // traffic on C-D, A-C-D takes 3.5 hours in clear weather, so the
        // 3 hour direct road wins. In snow driving takes twice as long:
        // A-C-D is 2 + 2.5 = 4.5 hours and the direct road is 6 hours.
        EnvironmentSimulator simulator = new EnvironmentSimulator(myGraph);
        RoutePlanner planner = new RoutePlanner(myGraph, simulator);
        myCD.setTrafficDelay(150.0);
        assertEquals(List.of(myAD), planner.findRoute(myA, myD));
        simulator.setWeather(EnvironmentSimulator.WeatherCondition.SNOWY);
        assertEquals(List.of(myAC, myCD), planner.findRoute(myA, myD));
    }
}
