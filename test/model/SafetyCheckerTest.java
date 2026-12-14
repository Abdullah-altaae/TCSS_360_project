package model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the SafetyChecker class.
 *
 * @author Allia Hussain
 * @version 4 December 2026
 */
public class SafetyCheckerTest {
    private MapGraph myMapGraph;
    private EnvironmentSimulator mySimulator;
    private SafetyChecker mySafetyChecker;
    private Road myRoad;

    @BeforeEach
    void setUp() {
        myMapGraph = new MapGraph(new ArrayList<>(), new ArrayList<>());
        myRoad = new Road(1, "A", "B", 10.0, 60.0);
        mySimulator = new EnvironmentSimulator(myMapGraph);
        mySafetyChecker = new SafetyChecker(mySimulator, myMapGraph);
    }

    // ==================== BLOCKED ROAD TESTS ====================

    /**
     * Tests that findBlockedRoads returns roads that are blocked.
     */
    @Test void testFindBlockedRoads() {
        myRoad.setBlocked(true);
        List<Road> roads = new ArrayList<>();
        roads.add(myRoad);

        List<Road> blockedRoads = mySafetyChecker.findBlockedRoads(roads);

        assertEquals(1, blockedRoads.size());
        assertEquals(myRoad, blockedRoads.getFirst());
    }

    /**
     * Tests that findBlockedRoads excludes roads that are not blocked.
     */
    @Test void testFindBlockedRoadsUnblocked() {
        List<Road> roads = new ArrayList<>();
        roads.add(myRoad);

        List<Road> blockedRoads = mySafetyChecker.findBlockedRoads(roads);
        assertEquals(0, blockedRoads.size());
    }

    // ==================== SAFETY RATING TESTS ====================

    /**
     * Tests that a route with a blocked road receives a safety rating of zero.
     */
    @Test void testBlockedRoadSafetyRating() {
        myRoad.setBlocked(true);
        List<Road> route = new ArrayList<>();
        route.add(myRoad);

        int rating = mySafetyChecker.calculateSafetyRating(route);

        assertEquals(0, rating);
    }

    /**
     * Tests that a route without blocked roads is not automatically rated zero.
     */
    @Test void testUnblockedRoadSafetyRating() {
        List<Road> route = new ArrayList<>();
        route.add(myRoad);

        int rating = mySafetyChecker.calculateSafetyRating(route);
        assertEquals(100, rating);
    }

    /**
     * Tests that a route with a high safety score is marked as SAFE.
     */
    @Test void testGetSafetyRatingSafe() {
        List<Road> route = new ArrayList<>();
        route.add(myRoad);

        SafetyRating rating = mySafetyChecker.getSafetyRating(route);

        assertEquals(SafetyRating.SAFE, rating);
    }

    /**
     * Tests that a route with a Medium safety score is marked as Moderate.
     */
    @Test void testGetSafetyRatingModerate() {
        mySimulator.setWeather(EnvironmentSimulator.WeatherCondition.SNOWY);
        mySimulator.setTrafficIntensity(myRoad, 0.7);

        List<Road> route = new ArrayList<>();
        route.add(myRoad);

        SafetyRating rating = mySafetyChecker.getSafetyRating(route);

        assertEquals(SafetyRating.MODERATE, rating);
    }

    /**
     * Tests that a route with a low safety score is marked as Unsafe.
     */
    @Test void testGetSafetyRatingUnsafe() {
        Road road2 = new Road(2, "B", "C", 10.0, 60.0);
        Road road3 = new Road(3, "C", "D", 10.0, 60.0);
        Road road4 = new Road(4, "D", "E", 10.0, 60.0);
        List<Road> route = new ArrayList<>();
        route.add(myRoad);
        route.add(road2);
        route.add(road3);
        route.add(road4);


        mySimulator.setWeather(EnvironmentSimulator.WeatherCondition.SNOWY);
        mySimulator.setTrafficIntensity(myRoad, 0.7);
        mySimulator.setTrafficIntensity(road2, 0.7);
        mySimulator.setTrafficIntensity(road3, 0.7);
        mySimulator.setTrafficIntensity(road4, 0.7);

        SafetyRating rating = mySafetyChecker.getSafetyRating(route);

        assertEquals(SafetyRating.UNSAFE, rating);
    }

    /**
     * Tests that an empty route gives a safety score of 0.0.
     */
    @Test void testCalculateSafetyRatingEmptyRoute() {
        List<Road> route = new ArrayList<>();
        double rating = mySafetyChecker.calculateSafetyRating(route);

        assertEquals(0.0, rating, 0.0);
    }

    /**
     * Tests that safety rating doesn't go below zero.
     */
    @Test void testSafetyRatingDoesNotGoBelowZero() {
        Intersection intersectionA = new Intersection("A", 0, 0, false);
        Intersection intersectionB = new Intersection("B", 10, 0, false);
        Intersection intersectionC = new Intersection("C", 10, 10, false);
        Intersection intersectionD = new Intersection("D", 20, 10, false);
        Intersection intersectionE = new Intersection("E", 20, 20, false);

        Road road = new Road(1, "A", "B", 10.0, 60.0);
        Road road2 = new Road(2, "B", "C", 10.0, 60.0);
        Road road3 = new Road(3, "C", "D", 10.0, 60.0);
        Road road4 = new Road(4, "D", "E", 10.0, 60.0);


        List<Intersection> intersections = new ArrayList<>();
        intersections.add(intersectionA);
        intersections.add(intersectionB);
        intersections.add(intersectionC);
        intersections.add(intersectionD);
        intersections.add(intersectionE);

        List<Road> roads = new ArrayList<>();
        roads.add(road);
        roads.add(road2);
        roads.add(road3);
        roads.add(road4);

        myMapGraph = new MapGraph(intersections, roads);
        mySimulator = new EnvironmentSimulator(myMapGraph);
        mySafetyChecker = new SafetyChecker(mySimulator, myMapGraph);

        mySimulator.setWeather(EnvironmentSimulator.WeatherCondition.SNOWY);
        mySimulator.setTrafficIntensity(road, 0.7);
        mySimulator.setTrafficIntensity(road2, 0.7);
        mySimulator.setTrafficIntensity(road3, 0.7);
        mySimulator.setTrafficIntensity(road4, 0.7);

        List<Road> route = new ArrayList<>();
        route.add(road);
        route.add(road2);
        route.add(road3);
        route.add(road4);

        int result = mySafetyChecker.calculateSafetyRating(route);

        assertEquals(0, result);
    }


    /**
     * Tests that an empty list is returned when there is not blocked roads.
     */
    @Test void testFindBlockedRoadsEmptyList() {
        List<Road> route = new ArrayList<>();
        List<Road> blockedRoads = mySafetyChecker.findBlockedRoads(route);

        assertEquals(0, blockedRoads.size());
    }

    // ==================== HAZARD TESTS ====================
    /**
     * Tests that an empty list is returned when there are no hazards.
     */
    @Test void testFindHazardsEmptyRoute() {
        List<Road> route = new ArrayList<>();
        List<Hazard> hazards = mySafetyChecker.findHazards(route);

        assertEquals(0, hazards.size());
    }

    /**
     * Tests that a blocked road is rightfully considered a hazard
     * and added to the hazard list.
     */
    @Test void testFindHazardsBlockedRoad() {
        myRoad.setBlocked(true);
        List<Road> route = new ArrayList<>();
        route.add(myRoad);

        List<Hazard> hazards = mySafetyChecker.findHazards(route);

        boolean blockedRoad = false;

        for (Hazard hazard : hazards) {
            if (hazard.getType() == Hazard.HazardType.BLOCKED_ROAD) {
                blockedRoad = true;
                break;
            }
        }
        assertTrue(blockedRoad);
    }

    /**
     * Tests that an unblocked road is not considered a hazard
     * and is not added to the hazard list.
     */
    @Test void testFindHazardsUnblockedRoad() {
        myRoad.setBlocked(false);
        List<Road> route = new ArrayList<>();
        route.add(myRoad);

        List<Hazard> hazards = mySafetyChecker.findHazards(route);

        boolean blockedRoad = false;

        for (Hazard hazard : hazards) {
            if (hazard.getType() == Hazard.HazardType.BLOCKED_ROAD) {
                blockedRoad = true;
                break;
            }
        }
        assertFalse(blockedRoad);
    }

    /**
     * Tests that a snowy weather is considered a hazard
     * and is added to the hazard list.
     */
    @Test void testFindHazardsSnow() {
        mySimulator.setWeather(EnvironmentSimulator.WeatherCondition.SNOWY);
        List<Road> route = new ArrayList<>();
        route.add(myRoad);

        List<Hazard> hazards = mySafetyChecker.findHazards(route);

        boolean snowHazard = false;

        for (Hazard hazard : hazards) {
            if (hazard.getType() == Hazard.HazardType.SNOW) {
                snowHazard = true;
                break;
            }
        }
        assertTrue(snowHazard);
    }

    /**
     * Tests that rainy weather is a hazard even with no traffic, and that it
     * lowers the safety rating by the RAIN penalty.
     */
    @Test void testFindHazardsRain() {
        List<Road> route = new ArrayList<>();
        route.add(myRoad);
        int clearRating = mySafetyChecker.calculateSafetyRating(route);

        mySimulator.setWeather(EnvironmentSimulator.WeatherCondition.RAINY);
        List<Hazard> hazards = mySafetyChecker.findHazards(route);

        boolean rainHazard = false;

        for (Hazard hazard : hazards) {
            if (hazard.getType() == Hazard.HazardType.RAIN) {
                rainHazard = true;
            }
        }
        assertTrue(rainHazard);
        assertEquals(clearRating - Hazard.HazardType.RAIN.getPenalty(),
                mySafetyChecker.calculateSafetyRating(route));
    }

    /**
     * Tests that rainy weather and traffic intensity of at least 0.5 are
     * considered a hazard and are added to the hazard list.
     */
    @Test void testFindHazardsRainAndTraffic() {
        mySimulator.setWeather(EnvironmentSimulator.WeatherCondition.RAINY);
        mySimulator.setTrafficIntensity(myRoad, 0.5);

        List<Road> route = new ArrayList<>();
        route.add(myRoad);

        List<Hazard> hazards = mySafetyChecker.findHazards(route);

        boolean rainHazard = false;

        for (Hazard hazard : hazards) {
            if (hazard.getType() == Hazard.HazardType.RAIN_AND_TRAFFIC) {
                rainHazard = true;
                break;
            }
        }
        assertTrue(rainHazard);
    }

    /**
     * Tests that rainy weather and heavy traffic are not
     * considered a RAIN_AND_TRAFFIC hazard when the traffic intensity is 0.49.
     */
    @Test void testFindHazardsRainAndTrafficBelowThreshold() {
        mySimulator.setWeather(EnvironmentSimulator.WeatherCondition.RAINY);
        mySimulator.setTrafficIntensity(myRoad, 0.49);

        List<Road> route = new ArrayList<>();
        route.add(myRoad);

        List<Hazard> hazards = mySafetyChecker.findHazards(route);

        boolean rainHazard = false;

        for (Hazard hazard : hazards) {
            if (hazard.getType() == Hazard.HazardType.RAIN_AND_TRAFFIC) {
                rainHazard = true;
                break;
            }
        }
        assertFalse(rainHazard);
    }

    /**
     * Tests that a 0.69 traffic intensity is not considered HEAVY_TRAFFIC hazard.
     */
    @Test void testFindHazardsHeavyTrafficBelowThreshold() {
        mySimulator.setWeather(EnvironmentSimulator.WeatherCondition.CLEAR);
        mySimulator.setTrafficIntensity(myRoad, 0.69);

        List<Road> route = new ArrayList<>();
        route.add(myRoad);

        List<Hazard> hazards = mySafetyChecker.findHazards(route);

        boolean heavyTrafficHazard = false;

        for (Hazard hazard : hazards) {
            if (hazard.getType() == Hazard.HazardType.HEAVY_TRAFFIC) {
                heavyTrafficHazard = true;
                break;
            }
        }
        assertFalse(heavyTrafficHazard);
    }

    /**
     * Tests that heavy traffic is considered a hazard and
     * is added to the hazard list.
     */
    @Test void testFindHazardsHeavyTraffic() {
        mySimulator.setWeather(EnvironmentSimulator.WeatherCondition.CLEAR);
        mySimulator.setTrafficIntensity(myRoad, 0.7);

        List<Road> route = new ArrayList<>();
        route.add(myRoad);

        List<Hazard> hazards = mySafetyChecker.findHazards(route);

        boolean trafficHazard = false;

        for (Hazard hazard : hazards) {
            if (hazard.getType() == Hazard.HazardType.HEAVY_TRAFFIC) {
                trafficHazard = true;
                break;
            }
        }
        assertTrue(trafficHazard);
    }

    /**
     * Tests that blocked intersections are considered a hazard and
     * are added to the hazard list.
     */
    @Test void testFindHazardsBlockedIntersection() {
        Intersection intersectionA = new Intersection("A", 0, 0, false);
        Intersection intersectionB = new Intersection("B", 10, 0, true);

        Road road = new Road(2, "A", "B", 10.0, 60.0);

        List<Intersection> intersections = new ArrayList<>();
        intersections.add(intersectionA);
        intersections.add(intersectionB);

        List<Road> roads = new ArrayList<>();
        roads.add(road);

        myMapGraph = new MapGraph(intersections, roads);

        mySimulator = new EnvironmentSimulator(myMapGraph);
        mySafetyChecker = new SafetyChecker(mySimulator, myMapGraph);

        List<Road> route = new ArrayList<>();
        route.add(road);

        List<Hazard> hazards = mySafetyChecker.findHazards(route);

        boolean blockedIntersection = false;

        for (Hazard hazard : hazards) {
            if (hazard.getType() == Hazard.HazardType.BLOCKED_INTERSECTION) {
                blockedIntersection = true;
                break;
            }
        }
        assertTrue(blockedIntersection);
    }

    /**
     * Tests that sharp turns are considered a hazard and
     * are added to the hazard list.
     */
    @Test void testFindHazardsSharpTurn() {
        Intersection intersectionA = new Intersection("A", 0, 0, false);
        Intersection intersectionB = new Intersection("B", 10, 0, false);
        Intersection intersectionC = new Intersection("C", 10, 10, false);
        Road road = new Road(1, "A", "B", 10.0, 60.0);
        Road road2 = new Road(2, "B", "C", 10.0, 60.0);


        List<Intersection> intersections = new ArrayList<>();
        intersections.add(intersectionA);
        intersections.add(intersectionB);
        intersections.add(intersectionC);

        List<Road> roads = new ArrayList<>();
        roads.add(road);
        roads.add(road2);

        myMapGraph = new MapGraph(intersections, roads);
        mySimulator = new EnvironmentSimulator(myMapGraph);
        mySafetyChecker = new SafetyChecker(mySimulator, myMapGraph);

        List<Road> route = new ArrayList<>();
        route.add(road);
        route.add(road2);

        List<Hazard> hazards = mySafetyChecker.findHazards(route);

        boolean sharpTurn = false;

        for (Hazard hazard : hazards) {
            if (hazard.getType() == Hazard.HazardType.SHARP_TURN) {
                sharpTurn = true;
                break;
            }
        }
        assertTrue(sharpTurn);
    }

    // ==================== ROUTE TESTS ====================

    /**
     * Tests that a route containing two roads
     * returns its three endpoint intersections.
     */
    @Test void testFindRouteIntersections() {
        Intersection intersectionA = new Intersection("A", 0, 0, false);
        Intersection intersectionB = new Intersection("B", 10, 0, false);
        Intersection intersectionC = new Intersection("C", 20, 0, false);

        Road road = new Road(1, "A", "B", 10.0, 60.0);
        Road road2 = new Road(2, "B", "C", 10.0, 60.0);

        List<Intersection> intersections = new ArrayList<>();
        intersections.add(intersectionA);
        intersections.add(intersectionB);
        intersections.add(intersectionC);

        List<Road> roads = new ArrayList<>();
        roads.add(road);
        roads.add(road2);

        myMapGraph = new MapGraph(intersections, roads);
        mySimulator = new EnvironmentSimulator(myMapGraph);
        mySafetyChecker = new SafetyChecker(mySimulator, myMapGraph);

        List<Road> route = new ArrayList<>();
        route.add(road);
        route.add(road2);

        List<Intersection> routeIntersections =
                mySafetyChecker.findRouteIntersections(route);

        assertEquals(3, routeIntersections.size());

        assertEquals("A", routeIntersections.get(0).getName());
        assertEquals("B", routeIntersections.get(1).getName());
        assertEquals("C", routeIntersections.get(2).getName());
    }


    /**
     * Tests that a route containing a single road
     * returns its two endpoint intersections.
     */
    @Test
    void testFindRouteIntersectionsSingleRoad() {
        Intersection intersectionA = new Intersection("A", 0, 0, false);
        Intersection intersectionB = new Intersection("B", 10, 0, false);

        Road road = new Road(1, "A", "B", 10.0, 60.0);

        List<Intersection> intersections = new ArrayList<>();
        intersections.add(intersectionA);
        intersections.add(intersectionB);

        List<Road> roads = new ArrayList<>();
        roads.add(road);

        myMapGraph = new MapGraph(intersections, roads);
        mySimulator = new EnvironmentSimulator(myMapGraph);
        mySafetyChecker = new SafetyChecker(mySimulator, myMapGraph);

        List<Road> route = new ArrayList<>();
        route.add(road);

        List<Intersection> routeIntersections =
                mySafetyChecker.findRouteIntersections(route);

        assertEquals(2, routeIntersections.size());
        assertEquals("A", routeIntersections.get(0).getName());
        assertEquals("B", routeIntersections.get(1).getName());
    }

    /**
     * Tests that getRouteConditions identifies a blocked
     * intersection and returns its intersection ID.
     */
    @Test void testGetRouteConditionsBlockedIntersection() {
        Intersection intersectionA = new Intersection("A", 0, 0, false);
        Intersection intersectionB = new Intersection("B", 10, 0, true);

        Road road = new Road(1, "A", "B", 10.0, 60.0);

        List<Intersection> intersections = new ArrayList<>();
        intersections.add(intersectionA);
        intersections.add(intersectionB);

        List<Road> roads = new ArrayList<>();
        roads.add(road);

        myMapGraph = new MapGraph(intersections, roads);
        mySimulator = new EnvironmentSimulator(myMapGraph);
        mySafetyChecker = new SafetyChecker(mySimulator, myMapGraph);

        List<Road> route = new ArrayList<>();
        route.add(road);

        List<RouteCondition> conditions = mySafetyChecker.getRouteConditions();
        boolean blockedIntersection = false;

        String blockedIntersectionId = "";

        for (RouteCondition condition : conditions) {
            if (condition.getType() == RouteCondition.ConditionType.BLOCKED_INTERSECTION) {
                blockedIntersection = true;
                blockedIntersectionId = condition.getLocationId();
            }
        }
        assertTrue(blockedIntersection);

        assertEquals("B", blockedIntersectionId);
    }

    /**
     * Tests that getRouteConditions identifies a blocked
     * roads and returns its roads ID.
     */
    @Test void testGetRouteConditionsBlockedRoad() {
        Intersection intersectionA = new Intersection("A", 0, 0, false);
        Intersection intersectionB = new Intersection("B", 10, 0, false);

        Road road = new Road(1, "A", "B", 10.0, 60.0);
        road.setBlocked(true);

        List<Intersection> intersections = new ArrayList<>();
        intersections.add(intersectionA);
        intersections.add(intersectionB);

        List<Road> roads = new ArrayList<>();
        roads.add(road);

        myMapGraph = new MapGraph(intersections, roads);
        mySimulator = new EnvironmentSimulator(myMapGraph);
        mySafetyChecker = new SafetyChecker(mySimulator, myMapGraph);

        List<RouteCondition> conditions = mySafetyChecker.getRouteConditions();
        boolean blockedRoad = false;

        String blockedRoadId = "";

        for (RouteCondition condition : conditions) {
            if (condition.getType() == RouteCondition.ConditionType.BLOCKED_ROAD) {
                blockedRoad = true;
                blockedRoadId = condition.getLocationId();
            }
        }
        assertTrue(blockedRoad);

        assertEquals("1", blockedRoadId);
    }

    /**
     * Tests that getRouteConditions identifies traffic
     * delays and returns the affected road's ID.
     */
    @Test void testGetRouteConditionsTrafficDelay() {
        Intersection intersectionA = new Intersection("A", 0, 0, false);
        Intersection intersectionB = new Intersection("B", 10, 0, false);

        Road road = new Road(1, "A", "B", 10.0, 60.0);
        road.setTrafficDelay(5.0);

        List<Intersection> intersections = new ArrayList<>();
        intersections.add(intersectionA);
        intersections.add(intersectionB);

        List<Road> roads = new ArrayList<>();
        roads.add(road);

        myMapGraph = new MapGraph(intersections, roads);
        mySimulator = new EnvironmentSimulator(myMapGraph);
        mySafetyChecker = new SafetyChecker(mySimulator, myMapGraph);

        List<RouteCondition> conditions = mySafetyChecker.getRouteConditions();
        boolean trafficDelay = false;

        String trafficDelayRoadId = "";

        for (RouteCondition condition : conditions) {
            if (condition.getType() == RouteCondition.ConditionType.TRAFFIC_DELAY) {
                trafficDelay = true;
                trafficDelayRoadId = condition.getLocationId();
                assertEquals(5.0, condition.getDelay(), 0.001);
            }
        }
        assertTrue(trafficDelay);

        assertEquals("1", trafficDelayRoadId);
    }

    // ==================== HAZARD COUNT TESTS ====================

    /**
     * Tests that hazardCounts correctly counts multiple
     * heavy traffic hazards along a route.
     */
    @Test
    void testHazardCountsRepeatedHeavyTraffic() {
        Intersection intersectionA = new Intersection("A", 0, 0, false);
        Intersection intersectionB = new Intersection("B", 10, 0, false);
        Intersection intersectionC = new Intersection("C", 20, 0, false);

        Road road = new Road(1, "A", "B", 10.0, 60.0);
        Road road2 = new Road(2, "B", "C", 10.0, 60.0);


        List<Intersection> intersections = new ArrayList<>();
        intersections.add(intersectionA);
        intersections.add(intersectionB);
        intersections.add(intersectionC);

        List<Road> roads = new ArrayList<>();
        roads.add(road);
        roads.add(road2);

        myMapGraph = new MapGraph(intersections, roads);
        mySimulator = new EnvironmentSimulator(myMapGraph);
        mySafetyChecker = new SafetyChecker(mySimulator, myMapGraph);

        mySimulator.setTrafficIntensity(road, 0.7);
        mySimulator.setTrafficIntensity(road2, 0.7);

        Route testRoute = new Route("A", "C", roads);

        EnumMap<Hazard.HazardType, Integer> counts = mySafetyChecker.hazardCounts(testRoute);

        assertEquals(2, counts.get(Hazard.HazardType.HEAVY_TRAFFIC));
    }

    /**
     * Tests that hazardCounts correctly counts multiple
     * different types of hazards along a route.
     */
    @Test
    void testHazardCountsMultipleHazardTypes() {
        Intersection intersectionA = new Intersection("A", 0, 0, false);
        Intersection intersectionB = new Intersection("B", 10, 0, false);
        Intersection intersectionC = new Intersection("C", 10, 10, false);

        Road road = new Road(1, "A", "B", 10.0, 60.0);
        Road road2 = new Road(2, "B", "C", 10.0, 60.0);


        List<Intersection> intersections = new ArrayList<>();
        intersections.add(intersectionA);
        intersections.add(intersectionB);
        intersections.add(intersectionC);

        List<Road> roads = new ArrayList<>();
        roads.add(road);
        roads.add(road2);

        myMapGraph = new MapGraph(intersections, roads);
        mySimulator = new EnvironmentSimulator(myMapGraph);
        mySafetyChecker = new SafetyChecker(mySimulator, myMapGraph);

        mySimulator.setTrafficIntensity(road2, 0.7);

        Route testRoute = new Route("A", "C", roads);

        EnumMap<Hazard.HazardType, Integer> counts = mySafetyChecker.hazardCounts(testRoute);

        assertEquals(1, counts.get(Hazard.HazardType.SHARP_TURN));
        assertEquals(1, counts.get(Hazard.HazardType.HEAVY_TRAFFIC));
    }
}