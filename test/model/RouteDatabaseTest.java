/*
 * TCSS 360 - Software Development and Quality Assurance Techniques
 * Group Project: Car Route Planner
 */

package model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;

import model.EnvironmentSimulator.WeatherCondition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for the RouteDatabase class. Each test uses a new, empty SQLite file.
 *
 * @author Felix Kiama
 * @version 6 December 2026
 */
class RouteDatabaseTest {

    /** The URL of the test database file. */
    private String myUrl;

    /** The database under test. */
    private RouteDatabase myDatabase;

    /** The map that saved routes are loaded with. */
    private MapGraph myMap;

    /** Road 0, from A to B. */
    private Road myAToB;

    /** Road 2, from B to C. */
    private Road myBToC;

    /** A condition that blocks intersection B. */
    private RouteCondition myBlockedB;

    /** A condition that adds a 15 minute delay to road 0. */
    private RouteCondition myDelayOnRoad0;

    /**
     * Creates a new database file and the map A - B - C before each test.
     *
     * @throws IOException if the temporary file cannot be created
     * @throws SQLException if the tables cannot be created
     */
    @BeforeEach
    void setUp() throws IOException, SQLException {
        final File file = Files.createTempFile("route-database-test", ".db").toFile();
        file.delete();
        file.deleteOnExit();
        myUrl = "jdbc:sqlite:" + file.getAbsolutePath();
        myDatabase = new RouteDatabase(myUrl);
        myDatabase.createTables();

        myMap = new MapGraph();
        myMap.addIntersection(new Intersection("A"));
        myMap.addIntersection(new Intersection("B"));
        myMap.addIntersection(new Intersection("C"));
        myAToB = new Road(0, "A", "B", 1.0, 30);
        myBToC = new Road(2, "B", "C", 1.0, 30);
        myMap.addRoad(myAToB);
        myMap.addRoad(new Road(1, "B", "A", 1.0, 30));
        myMap.addRoad(myBToC);
        myMap.addRoad(new Road(3, "C", "B", 1.0, 30));

        myBlockedB = new RouteCondition("B", 0,
                RouteCondition.ConditionType.BLOCKED_INTERSECTION);
        myDelayOnRoad0 = new RouteCondition("0", 15,
                RouteCondition.ConditionType.TRAFFIC_DELAY);
    }

    // ---------- routes ----------

    /** Creating the tables again keeps the data that is already saved. */
    @Test
    void testCreateTablesKeepsData() throws SQLException {
        final int id = myDatabase.saveRoute("A", "C", "0,2", 2.0);
        myDatabase.createTables();
        assertEquals("C", myDatabase.loadRoute(id, myMap).getEnd());
    }

    /** A saved route loads back with its start, end, roads and distance. */
    @Test
    void testSaveAndLoadRoute() throws SQLException {
        final int id = myDatabase.saveRoute("A", "C", "0,2", 2.0);
        final Route loaded = myDatabase.loadRoute(id, myMap);
        assertEquals(id, loaded.getId());
        assertEquals("A", loaded.getStart());
        assertEquals("C", loaded.getEnd());
        assertEquals(List.of(myAToB, myBToC), loaded.getPath());
        assertEquals(2.0, loaded.getDistance(), 1e-9);
    }

    /** Each saved route gets its own ID. */
    @Test
    void testSavedRoutesGetDifferentIds() throws SQLException {
        final int first = myDatabase.saveRoute("A", "C", "0,2", 2.0);
        final int second = myDatabase.saveRoute("A", "B", "0", 1.0);
        assertTrue(first >= 1);
        assertNotEquals(first, second);
    }

    /** A route saved with an empty path loads back with no roads. */
    @Test
    void testLoadRouteEmptyPath() throws SQLException {
        final int id = myDatabase.saveRoute("A", "A", "", 0.0);
        assertTrue(myDatabase.loadRoute(id, myMap).getPath().isEmpty());
    }

    /** Loading a route ID that was never saved fails. */
    @Test
    void testLoadRouteUnknownId() {
        assertThrows(SQLException.class, () -> myDatabase.loadRoute(999, myMap));
    }

    /** Loading a route that uses a road that is not on the map fails. */
    @Test
    void testLoadRouteRoadNotOnMap() throws SQLException {
        final int id = myDatabase.saveRoute("A", "C", "0,99", 2.0);
        assertThrows(SQLException.class, () -> myDatabase.loadRoute(id, myMap));
    }

    /** Updating a route changes what loads back. */
    @Test
    void testUpdateRoute() throws SQLException {
        final int id = myDatabase.saveRoute("A", "C", "0,2", 2.0);
        myDatabase.updateRoute(id, "A", "B", "0", 1.0);
        final Route loaded = myDatabase.loadRoute(id, myMap);
        assertEquals("B", loaded.getEnd());
        assertEquals(List.of(myAToB), loaded.getPath());
        assertEquals(1.0, loaded.getDistance(), 1e-9);
    }

    /** Updating a route ID that was never saved fails. */
    @Test
    void testUpdateRouteUnknownId() {
        assertThrows(SQLException.class,
                () -> myDatabase.updateRoute(999, "A", "B", "0", 1.0));
    }

    // ---------- simulation runs ----------

    /** Saving a run gives the run and each of its conditions an ID. */
    @Test
    void testSaveSimulationRunGivesIds() throws SQLException {
        final Route route = savedRoute();
        final SimulationRun saved = myDatabase.saveSimulationRun(
                newRun(route, List.of(myBlockedB, myDelayOnRoad0)), route);
        assertTrue(saved.isSaved());
        assertEquals(route.getId(), saved.getRoute().getId());
        assertEquals(2, saved.getRouteConditions().size());
        for (final RouteCondition condition : saved.getRouteConditions()) {
            assertTrue(condition.isSaved());
            assertEquals(saved.getId(), condition.getSimId());
        }
    }

    /** A run for a route that is not in the database is not saved, nor its conditions. */
    @Test
    void testSaveSimulationRunUnknownRouteSavesNothing() throws SQLException {
        final Route unsavedRoute = new Route("A", "C", List.of(myAToB, myBToC)).withId(999);
        assertThrows(SQLException.class, () -> myDatabase.saveSimulationRun(
                newRun(unsavedRoute, List.of(myBlockedB)), unsavedRoute));
        assertEquals(0, count("simulation_runs"));
        assertEquals(0, count("route_conditions"));
    }

    /** A saved run loads back with its route, traffic, weather, rating and times. */
    @Test
    void testLoadSimulationRunKeepsValues() throws SQLException {
        final Route route = savedRoute();
        final SimulationRun saved =
                myDatabase.saveSimulationRun(newRun(route, List.of()), route);
        final SimulationRun loaded = myDatabase.loadSimulationRun(saved.getId(), myMap);
        assertEquals(route.getId(), loaded.getRoute().getId());
        assertEquals("0,2", loaded.getRoute().getPathString());
        assertEquals(0.4, loaded.getAverageTraffic(), 1e-9);
        assertEquals(WeatherCondition.RAINY, loaded.getWeather());
        assertEquals(75, loaded.getSafetyRating());
        assertEquals(0.1, loaded.getNormalTime(), 1e-9);
        assertEquals(0.15, loaded.getSimulatedTime(), 1e-9);
    }

    /** Loading a run ID that was never saved fails. */
    @Test
    void testLoadSimulationRunUnknownId() {
        assertThrows(SQLException.class, () -> myDatabase.loadSimulationRun(999, myMap));
    }

    /** A run saved without conditions loads an empty condition list. */
    @Test
    void testLoadRouteConditionsNone() throws SQLException {
        final Route route = savedRoute();
        final SimulationRun saved =
                myDatabase.saveSimulationRun(newRun(route, List.of()), route);
        assertTrue(myDatabase.loadRouteConditionssForSimulationRun(saved.getId()).isEmpty());
    }

    /** Updating a run changes its values and replaces all of its old conditions. */
    @Test
    void testUpdateSimulationRunReplacesConditions() throws SQLException {
        final Route route = savedRoute();
        final SimulationRun saved = myDatabase.saveSimulationRun(
                newRun(route, List.of(myBlockedB, myDelayOnRoad0)), route);
        final RouteCondition blockedC = new RouteCondition("C", 0,
                RouteCondition.ConditionType.BLOCKED_INTERSECTION);
        final SimulationRun changed = new SimulationRun(saved.getId(), route, 0.9,
                WeatherCondition.SNOWY, saved.getHazards(), List.of(blockedC), 40, 0.1, 0.3);

        myDatabase.updateSimulationRun(changed, route);

        final SimulationRun loaded = myDatabase.loadSimulationRun(saved.getId(), myMap);
        assertEquals(WeatherCondition.SNOWY, loaded.getWeather());
        assertEquals(40, loaded.getSafetyRating());
        assertEquals(1, loaded.getRouteConditions().size());
        assertEquals("C", loaded.getRouteConditions().get(0).getLocationId());
        assertEquals(1, count("route_conditions"));
    }

    /** Updating a run ID that was never saved fails and leaves saved conditions alone. */
    @Test
    void testUpdateSimulationRunUnknownIdChangesNothing() throws SQLException {
        final Route route = savedRoute();
        myDatabase.saveSimulationRun(newRun(route, List.of(myBlockedB)), route);
        final SimulationRun missing = new SimulationRun(999, route, 0.4,
                WeatherCondition.CLEAR, new EnumMap<>(Hazard.HazardType.class),
                List.of(), 100, 0.1, 0.1);
        assertThrows(SQLException.class, () -> myDatabase.updateSimulationRun(missing, route));
        assertEquals(1, count("simulation_runs"));
        assertEquals(1, count("route_conditions"));
    }

    // ---------- deleting ----------

    /** Deleting a route also deletes its runs and their conditions. */
    @Test
    void testDeleteRouteDeletesRunsAndConditions() throws SQLException {
        final Route route = savedRoute();
        myDatabase.saveSimulationRun(newRun(route, List.of(myBlockedB)), route);
        myDatabase.deleteRoute(route.getId());
        assertEquals(0, count("routes"));
        assertEquals(0, count("simulation_runs"));
        assertEquals(0, count("route_conditions"));
    }

    /** Deleting a run deletes its conditions but keeps its route. */
    @Test
    void testDeleteSimulationRunKeepsRoute() throws SQLException {
        final Route route = savedRoute();
        final SimulationRun saved =
                myDatabase.saveSimulationRun(newRun(route, List.of(myBlockedB)), route);
        myDatabase.deleteSimulationRun(saved.getId());
        assertEquals(1, count("routes"));
        assertEquals(0, count("simulation_runs"));
        assertEquals(0, count("route_conditions"));
    }

    /** Deleting one condition keeps the run's other conditions. */
    @Test
    void testDeleteRouteCondition() throws SQLException {
        final Route route = savedRoute();
        final SimulationRun saved = myDatabase.saveSimulationRun(
                newRun(route, List.of(myBlockedB, myDelayOnRoad0)), route);
        myDatabase.deleteRouteCondition(saved.getRouteConditions().get(0).getId());
        final List<RouteCondition> left =
                myDatabase.loadRouteConditionssForSimulationRun(saved.getId());
        assertEquals(1, left.size());
        assertEquals(RouteCondition.ConditionType.TRAFFIC_DELAY, left.get(0).getType());
    }

    // ---------- summaries ----------

    /** Only routes with at least one run are summarized, with their run count. */
    @Test
    void testRouteSummaries() throws SQLException {
        final Route route = savedRoute();
        myDatabase.saveSimulationRun(newRun(route, List.of()), route);
        myDatabase.saveSimulationRun(newRun(route, List.of()), route);
        myDatabase.saveRoute("A", "B", "0", 1.0);

        final List<RouteSummary> summaries = myDatabase.getRouteSummaries();
        assertEquals(1, summaries.size());
        assertEquals(route.getId(), summaries.get(0).routeId());
        assertEquals("A", summaries.get(0).start());
        assertEquals("C", summaries.get(0).end());
        assertEquals(2.0, summaries.get(0).distance(), 1e-9);
        assertEquals(2, summaries.get(0).runCount());
    }

    /** A run summary has the run's weather, rating, hazard types and condition count. */
    @Test
    void testRunSummaries() throws SQLException {
        final Route route = savedRoute();
        final SimulationRun saved = myDatabase.saveSimulationRun(
                newRun(route, List.of(myBlockedB, myDelayOnRoad0)), route);

        final List<RunSummary> summaries = myDatabase.getRunSummaries(route.getId());
        assertEquals(1, summaries.size());
        final RunSummary summary = summaries.get(0);
        assertEquals(saved.getId(), summary.simId());
        assertEquals(WeatherCondition.RAINY, summary.weather());
        assertEquals(75, summary.safetyRating());
        assertEquals(EnumSet.of(Hazard.HazardType.SHARP_TURN, Hazard.HazardType.HEAVY_TRAFFIC),
                summary.hazardTypes());
        assertEquals(2, summary.conditionCount());
    }

    /** A route with no runs has no run summaries. */
    @Test
    void testRunSummariesNoRuns() throws SQLException {
        assertTrue(myDatabase.getRunSummaries(savedRoute().getId()).isEmpty());
    }

    // ---------- finding duplicates ----------

    /** A route with the same start, end, path and distance is found. */
    @Test
    void testFindMatchingRoute() throws SQLException {
        final int id = myDatabase.saveRoute("A", "C", "0,2", 2.0);
        assertEquals(id, myDatabase.findMatchingRoute("A", "C", "0,2", 2.0));
    }

    /** A route that differs in any column is not found. */
    @Test
    void testFindMatchingRouteNoMatch() throws SQLException {
        assertEquals(Route.UNSAVED_ID, myDatabase.findMatchingRoute("A", "C", "0,2", 2.0));
        myDatabase.saveRoute("A", "C", "0,2", 2.0);
        assertEquals(Route.UNSAVED_ID, myDatabase.findMatchingRoute("B", "C", "0,2", 2.0));
        assertEquals(Route.UNSAVED_ID, myDatabase.findMatchingRoute("A", "B", "0,2", 2.0));
        assertEquals(Route.UNSAVED_ID, myDatabase.findMatchingRoute("A", "C", "0", 2.0));
        assertEquals(Route.UNSAVED_ID, myDatabase.findMatchingRoute("A", "C", "0,2", 2.5));
    }

    /** A run with the same values on the same route is found. */
    @Test
    void testFindMatchingSimulationRunIds() throws SQLException {
        final Route route = savedRoute();
        final SimulationRun saved =
                myDatabase.saveSimulationRun(newRun(route, List.of()), route);
        assertEquals(List.of(saved.getId()),
                myDatabase.findMatchingSimulationRunIds(newRun(route, List.of()), route));
    }

    /** A run with a different weather is not found. */
    @Test
    void testFindMatchingSimulationRunIdsNoMatch() throws SQLException {
        final Route route = savedRoute();
        final SimulationRun saved =
                myDatabase.saveSimulationRun(newRun(route, List.of()), route);
        final SimulationRun snowy = new SimulationRun(route, saved.getAverageTraffic(),
                WeatherCondition.SNOWY, saved.getHazards(), List.of(),
                saved.getSafetyRating(), saved.getNormalTime(), saved.getSimulatedTime());
        assertTrue(myDatabase.findMatchingSimulationRunIds(snowy, route).isEmpty());
    }

    /**
     * Saves the route A to C (roads 0 and 2) and returns it with its new ID.
     *
     * @return the saved route
     * @throws SQLException if the route cannot be saved
     */
    private Route savedRoute() throws SQLException {
        final int id = myDatabase.saveRoute("A", "C", "0,2", 2.0);
        return new Route("A", "C", List.of(myAToB, myBToC)).withId(id);
    }

    /**
     * Creates an unsaved run on the given route with one sharp turn, two heavy
     * traffic hazards, rainy weather and a rating of 75.
     *
     * @param theRoute the route that was simulated
     * @param theConditions the conditions set during the run
     * @return the new run
     */
    private SimulationRun newRun(final Route theRoute, final List<RouteCondition> theConditions) {
        final EnumMap<Hazard.HazardType, Integer> hazards = new EnumMap<>(Hazard.HazardType.class);
        hazards.put(Hazard.HazardType.SHARP_TURN, 1);
        hazards.put(Hazard.HazardType.HEAVY_TRAFFIC, 2);
        return new SimulationRun(theRoute, 0.4, WeatherCondition.RAINY, hazards,
                theConditions, 75, 0.1, 0.15);
    }

    /**
     * Counts the rows in a table directly with JDBC, so the check does not
     * depend on the code being tested.
     *
     * @param theTable the table name
     * @return the number of rows
     * @throws SQLException if the query fails
     */
    private int count(final String theTable) throws SQLException {
        try (Connection conn = DriverManager.getConnection(myUrl);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM " + theTable)) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
