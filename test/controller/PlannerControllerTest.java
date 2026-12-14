package controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import model.EnvironmentSimulator.WeatherCondition;

/**
 * Unit tests for {@link PlannerController}.
 * <p>
 * The tests use a small map with three connected intersections in a line
 * (A - B - C) and one isolated intersection (H) that no road reaches.
 * Only the methods that do not need the GUI are tested, including the
 * simulation methods, which work without a view.
 * </p>
 *
 * @author Anjana Virani
 * @version 11 December 2026
 */
class PlannerControllerTest {

    /** The map used by each test. */
    private MapGraph myMap;

    /** The route planner used by each test. */
    private RoutePlanner myPlanner;

    /** The environment simulator used by each test. */
    private EnvironmentSimulator mySimulator;

    /** The controller under test. */
    private PlannerController myController;

    /**
     * Builds a fresh map and controller before each test:
     * A - B - C connected by two-way roads, and H with no roads.
     */
    @BeforeEach
    void setUp() {
        myMap = new MapGraph(new ArrayList<>(), new ArrayList<>());
        myMap.addIntersection(new Intersection("A", 0, 0, false));
        myMap.addIntersection(new Intersection("B", 100, 0, false));
        myMap.addIntersection(new Intersection("C", 200, 0, false));
        myMap.addIntersection(new Intersection("H", 300, 300, false));

        myMap.addRoad(new Road(0, "A", "B", 1.0, 30));
        myMap.addRoad(new Road(1, "B", "A", 1.0, 30));
        myMap.addRoad(new Road(2, "B", "C", 1.0, 30));
        myMap.addRoad(new Road(3, "C", "B", 1.0, 30));

        mySimulator = new EnvironmentSimulator(myMap);
        myPlanner = new RoutePlanner(myMap, mySimulator);
        myController = new PlannerController(myMap, myPlanner, mySimulator);
    }

    // ---------- constructor and setView ----------

    /** A null map is rejected. */
    @Test
    void testConstructorNullMap() {
        assertThrows(NullPointerException.class,
                () -> new PlannerController(null, myPlanner, mySimulator));
    }

    /** A null route planner is rejected. */
    @Test
    void testConstructorNullPlanner() {
        assertThrows(NullPointerException.class,
                () -> new PlannerController(myMap, null, mySimulator));
    }

    /** A null simulator is rejected. */
    @Test
    void testConstructorNullSimulator() {
        assertThrows(NullPointerException.class,
                () -> new PlannerController(myMap, myPlanner, null));
    }

    /** A null view is rejected. */
    @Test
    void testSetViewNull() {
        assertThrows(NullPointerException.class, () -> myController.setView(null));
    }

    /** Planning a route before a view is set is an error. */
    @Test
    void testPlanRouteWithoutView() {
        assertThrows(IllegalStateException.class,
                () -> myController.planRoute("A", "C"));
    }

    // ---------- getIntersectionNames ----------

    /** The names match the map's intersections, in the order they were added. */
    @Test
    void testGetIntersectionNames() {
        assertEquals(List.of("A", "B", "C", "H"), myController.getIntersectionNames());
    }

    /** The returned list cannot be changed by the caller. */
    @Test
    void testGetIntersectionNamesUnmodifiable() {
        final List<String> names = myController.getIntersectionNames();
        assertThrows(UnsupportedOperationException.class, () -> names.add("Z"));
    }

    // ---------- findIntersection ----------

    /** An intersection on the map is found by its name. */
    @Test
    void testFindIntersectionFound() {
        final Intersection found = myController.findIntersection("B");
        assertNotNull(found);
        assertEquals("B", found.getId());
    }

    /** A name that is not on the map gives null. */
    @Test
    void testFindIntersectionNotFound() {
        assertNull(myController.findIntersection("Z"));
    }

    /** A null name gives null instead of crashing. */
    @Test
    void testFindIntersectionNull() {
        assertNull(myController.findIntersection(null));
    }

    // ---------- computeRoute: valid routes ----------

    /** A route between neighbors is one road long. */
    @Test
    void testComputeRouteOneRoad() {
        final Route route = myController.computeRoute("A", "B");
        assertEquals(1, route.getPath().size());
        assertEquals("A", route.getPath().get(0).getStart());
        assertEquals("B", route.getPath().get(0).getEnd());
    }

    /** A route from A to C starts at A, ends at C and passes through B. */
    @Test
    void testComputeRouteTwoRoads() {
        final Route route = myController.computeRoute("A", "C");
        assertEquals(2, route.getPath().size());
        assertEquals("A", route.getPath().get(0).getStart());
        assertEquals("C", route.getPath().get(route.getPath().size() - 1).getEnd());
    }

    /** Each road in a route starts where the previous road ended. */
    @Test
    void testComputeRouteIsConnected() {
        final Route route = myController.computeRoute("A", "C");
        for (int i = 1; i < route.getPath().size(); i++) {
            assertEquals(route.getPath().get(i - 1).getEnd(), route.getPath().get(i).getStart());
        }
    }

    /** Routes work in the reverse direction too. */
    @Test
    void testComputeRouteReverse() {
        final Route route = myController.computeRoute("C", "A");
        assertFalse(route.getPath().isEmpty());
        assertEquals("C", route.getPath().get(0).getStart());
        assertEquals("A", route.getPath().get(route.getPath().size() - 1).getEnd());
    }

    // ---------- computeRoute: invalid input ----------

    /** The same start and end is an error with a clear message. */
    @Test
    void testComputeRouteSameStartAndEnd() {
        final IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> myController.computeRoute("A", "A"));
        assertTrue(ex.getMessage().contains("different"));
    }

    /** A missing start is an error. */
    @Test
    void testComputeRouteNullStart() {
        assertThrows(IllegalArgumentException.class,
                () -> myController.computeRoute(null, "C"));
    }

    /** A missing end is an error. */
    @Test
    void testComputeRouteNullEnd() {
        assertThrows(IllegalArgumentException.class,
                () -> myController.computeRoute("A", null));
    }

    /** A start name that is not on the map is an error that names it. */
    @Test
    void testComputeRouteUnknownStart() {
        final IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> myController.computeRoute("Z", "C"));
        assertTrue(ex.getMessage().contains("Z"));
    }

    /** An end name that is not on the map is an error that names it. */
    @Test
    void testComputeRouteUnknownEnd() {
        final IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> myController.computeRoute("A", "Z"));
        assertTrue(ex.getMessage().contains("Z"));
    }

    /** An intersection that no road reaches has no route.getPath(). */
    @Test
    void testComputeRouteNoRoute() {
        final IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> myController.computeRoute("A", "H"));
        assertTrue(ex.getMessage().contains("No route"));
    }

    // ---------- findRoad and getRoads ----------

    /** A road on the map is found by its ID. */
    @Test
    void testFindRoadFound() {
        final Road road = myController.findRoad(2);
        assertNotNull(road);
        assertEquals("B", road.getStart());
        assertEquals("C", road.getEnd());
    }

    /** An ID that is not on the map gives null. */
    @Test
    void testFindRoadNotFound() {
        assertNull(myController.findRoad(99));
    }

    /** getRoads returns every road on the map. */
    @Test
    void testGetRoads() {
        assertEquals(4, myController.getRoads().size());
    }

    // ---------- selection ----------

    /** Nothing is selected when the controller is created. */
    @Test
    void testSelectionStartsEmpty() {
        assertNull(myController.getSelectedIntersectionId());
        assertNull(myController.getSelectedRoadId());
    }

    /** Selecting an intersection on the map stores its name. */
    @Test
    void testSelectIntersection() {
        myController.selectIntersection("B");
        assertEquals("B", myController.getSelectedIntersectionId());
    }

    /** Selecting a different intersection replaces the old selection. */
    @Test
    void testSelectIntersectionReplaces() {
        myController.selectIntersection("B");
        myController.selectIntersection("C");
        assertEquals("C", myController.getSelectedIntersectionId());
    }

    /** An unknown intersection name clears the selection. */
    @Test
    void testSelectIntersectionUnknownClears() {
        myController.selectIntersection("B");
        myController.selectIntersection("Z");
        assertNull(myController.getSelectedIntersectionId());
    }

    /** A null intersection name clears the selection. */
    @Test
    void testSelectIntersectionNullClears() {
        myController.selectIntersection("B");
        myController.selectIntersection(null);
        assertNull(myController.getSelectedIntersectionId());
    }

    /** Selecting a road on the map stores its ID. */
    @Test
    void testSelectRoad() {
        myController.selectRoad(2);
        assertEquals(2, myController.getSelectedRoadId());
    }

    /** Selecting a different road replaces the old selection. */
    @Test
    void testSelectRoadReplaces() {
        myController.selectRoad(2);
        myController.selectRoad(0);
        assertEquals(0, myController.getSelectedRoadId());
    }

    /** An unknown road ID clears the selection. */
    @Test
    void testSelectRoadUnknownClears() {
        myController.selectRoad(2);
        myController.selectRoad(99);
        assertNull(myController.getSelectedRoadId());
    }

    /** A null road ID clears the selection. */
    @Test
    void testSelectRoadNullClears() {
        myController.selectRoad(2);
        myController.selectRoad(null);
        assertNull(myController.getSelectedRoadId());
    }

    /** Selecting does not block anything or change traffic. */
    @Test
    void testSelectionDoesNotChangeConditions() {
        myController.selectIntersection("B");
        myController.selectRoad(0);
        assertFalse(myController.findIntersection("B").isBlocked());
        assertFalse(myController.findRoad(0).isBlocked());
        assertEquals(0.0, myController.findRoad(0).getTrafficDelay(), 1e-9);
    }

    /** A Route Input pick is shown and the road is hidden. */
    @Test
    void testPlannerSelectionHidesRoad() {
        myController.selectRoad(0);
        myController.selectPlannerIntersection("C");
        assertEquals(PlannerController.SelectionFocus.ROUTE_INPUT, myController.getFocus());
        assertEquals("C", myController.getShownIntersectionId());
        assertNull(myController.getShownRoadId());
        assertEquals(0, myController.getSelectedRoadId());
    }

    /** Picking a road in the Simulation panel shows its picks again. */
    @Test
    void testSimulationSelectionComesBack() {
        myController.selectIntersection("B");
        myController.selectPlannerIntersection("C");
        myController.selectRoad(0);
        assertEquals("B", myController.getShownIntersectionId());
        assertEquals(0, myController.getShownRoadId());
    }

    /** An unknown Route Input name shows nothing. */
    @Test
    void testPlannerSelectionUnknownClears() {
        myController.selectPlannerIntersection("C");
        myController.selectPlannerIntersection("Z");
        assertNull(myController.getShownIntersectionId());
    }

    /** Blocking moves the focus back to the Simulation panel. */
    @Test
    void testBlockReturnsFocus() {
        myController.selectIntersection("B");
        myController.selectPlannerIntersection("C");
        myController.setIntersectionBlocked("B", true);
        assertEquals(PlannerController.SelectionFocus.SIMULATION, myController.getFocus());
        assertEquals("B", myController.getShownIntersectionId());
    }

    // ---------- weather ----------

    /** The weather starts clear. */
    @Test
    void testWeatherStartsClear() {
        assertEquals(WeatherCondition.CLEAR, myController.getWeather());
    }

    /** setWeather changes the simulator's weather. */
    @Test
    void testSetWeather() {
        myController.setWeather(WeatherCondition.SNOWY);
        assertEquals(WeatherCondition.SNOWY, mySimulator.getWeather());
    }

    /** A null weather is rejected. */
    @Test
    void testSetWeatherNull() {
        assertThrows(NullPointerException.class, () -> myController.setWeather(null));
    }

    /** Bad weather makes the adjusted travel time longer. */
    @Test
    void testAdjustedTravelTimeLongerInRain() {
        final Road road = myController.findRoad(0);
        final double clearTime = myController.getAdjustedTravelTime(road);
        myController.setWeather(WeatherCondition.RAINY);
        assertTrue(myController.getAdjustedTravelTime(road) > clearTime);
    }

    // ---------- blocking intersections ----------

    /** An intersection can be blocked and unblocked. */
    @Test
    void testBlockAndUnblockIntersection() {
        myController.setIntersectionBlocked("B", true);
        assertTrue(myController.findIntersection("B").isBlocked());
        myController.setIntersectionBlocked("B", false);
        assertFalse(myController.findIntersection("B").isBlocked());
    }

    /** Blocking an unknown intersection is an error. */
    @Test
    void testBlockUnknownIntersection() {
        assertThrows(IllegalArgumentException.class,
                () -> myController.setIntersectionBlocked("Z", true));
    }

    // ---------- blocking roads ----------

    /** A road can be blocked and unblocked. */
    @Test
    void testBlockAndUnblockRoad() {
        myController.setRoadBlocked(0, true);
        assertTrue(myController.findRoad(0).isBlocked());
        myController.setRoadBlocked(0, false);
        assertFalse(myController.findRoad(0).isBlocked());
    }

    /** Blocking an unknown road is an error. */
    @Test
    void testBlockUnknownRoad() {
        assertThrows(IllegalArgumentException.class,
                () -> myController.setRoadBlocked(99, true));
    }

    /** Blocking the only road from A to B means there is no route from A to C. */
    @Test
    void testBlockedRoadPreventsRoute() {
        myController.setRoadBlocked(0, true);
        assertThrows(IllegalArgumentException.class,
                () -> myController.computeRoute("A", "C"));
    }

    // ---------- traffic ----------

    /** A traffic delay in minutes is stored on the road in minutes. */
    @Test
    void testSetTrafficDelay() {
        myController.setTrafficDelay(0, 30);
        assertEquals(30.0, myController.findRoad(0).getTrafficDelay(), 1e-9);
    }

    /** A negative traffic delay is an error. */
    @Test
    void testSetTrafficDelayNegative() {
        assertThrows(IllegalArgumentException.class,
                () -> myController.setTrafficDelay(0, -5));
    }

    /** Setting traffic on an unknown road is an error. */
    @Test
    void testSetTrafficDelayUnknownRoad() {
        assertThrows(IllegalArgumentException.class,
                () -> myController.setTrafficDelay(99, 10));
    }

    // ---------- reset ----------

    /** Reset clears the weather, blocked items and traffic. */
    @Test
    void testResetConditions() {
        myController.setWeather(WeatherCondition.SNOWY);
        myController.setIntersectionBlocked("B", true);
        myController.setRoadBlocked(2, true);
        myController.setTrafficDelay(0, 15);

        myController.resetConditions();

        assertEquals(WeatherCondition.CLEAR, myController.getWeather());
        assertFalse(myController.findIntersection("B").isBlocked());
        assertFalse(myController.findRoad(2).isBlocked());
        assertEquals(0.0, myController.findRoad(0).getTrafficDelay(), 1e-9);
    }

    // ---------- safety checking ----------

    /** A straight route in clear weather has no hazards and a perfect score. */
    @Test
    void testCheckSafetyNoHazards() {
        final PlannerController.SafetyReport report =
                myController.checkSafety(myController.computeRoute("A", "C").getPath());
        assertEquals(100, report.getScore());
        assertEquals(SafetyRating.SAFE, report.getRating());
        assertFalse(report.hasHazards());
        assertFalse(report.hasAlternative());
    }

    /** Snow is reported as a hazard and lowers the score. */
    @Test
    void testCheckSafetySnow() {
        myController.setWeather(WeatherCondition.SNOWY);
        final PlannerController.SafetyReport report =
                myController.checkSafety(myController.computeRoute("A", "C").getPath());
        assertTrue(report.getScore() < 100);
        assertTrue(report.hasHazards());
        assertTrue(report.getWarnings().get(0).contains("Snow"));
    }

    /** Rain with no traffic is reported as a hazard and lowers the score. */
    @Test
    void testCheckSafetyRain() {
        final List<Road> route = myController.computeRoute("A", "C").getPath();
        final int clearScore = myController.checkSafety(route).getScore();
        myController.setWeather(WeatherCondition.RAINY);
        final PlannerController.SafetyReport report = myController.checkSafety(route);
        assertTrue(report.getScore() < clearScore);
        assertTrue(report.hasHazards());
        assertTrue(report.getWarnings().get(0).contains("Rain"));
    }

    /** A blocked road on the route makes it UNSAFE and is marked by ID. */
    @Test
    void testCheckSafetyBlockedRoad() {
        final Route route = myController.computeRoute("A", "C");
        myController.setRoadBlocked(2, true);
        final PlannerController.SafetyReport report = myController.checkSafety(route.getPath());
        assertEquals(0, report.getScore());
        assertEquals(SafetyRating.UNSAFE, report.getRating());
        assertTrue(report.getHazardRoadIds().contains(2));
    }

    /** A blocked intersection on the route is marked by name. */
    @Test
    void testCheckSafetyBlockedIntersection() {
        final Route route = myController.computeRoute("A", "C");
        myController.setIntersectionBlocked("B", true);
        final PlannerController.SafetyReport report = myController.checkSafety(route.getPath());
        assertEquals(SafetyRating.UNSAFE, report.getRating());
        assertTrue(report.getHazardIntersections().contains("B"));
    }

    /** A null route is rejected. */
    @Test
    void testCheckSafetyNull() {
        assertThrows(NullPointerException.class, () -> myController.checkSafety(null));
    }

    /** A 90 degree turn is reported as a sharp turn at the corner intersection. */
    @Test
    void testCheckSafetySharpTurn() {
        final MapGraph map = new MapGraph(new ArrayList<>(), new ArrayList<>());
        map.addIntersection(new Intersection("A", 0, 0, false));
        map.addIntersection(new Intersection("B", 100, 0, false));
        map.addIntersection(new Intersection("C", 100, 100, false));
        map.addRoad(new Road(0, "A", "B", 1.0, 30));
        map.addRoad(new Road(1, "B", "C", 1.0, 30));
        final EnvironmentSimulator simulator = new EnvironmentSimulator(map);
        final PlannerController controller = new PlannerController(
                map, new RoutePlanner(map, simulator), simulator);

        final PlannerController.SafetyReport report =
                controller.checkSafety(controller.computeRoute("A", "C").getPath());
        assertTrue(report.getHazardIntersections().contains("B"));
        assertTrue(report.getScore() < 100);
    }

    /**
     * When the fastest route has a sharp turn and a slower straight route
     * exists, the straight route is suggested as a safer alternative.
     */
    @Test
    void testCheckSafetySuggestsSaferRoute() {
        final MapGraph map = new MapGraph(new ArrayList<>(), new ArrayList<>());
        map.addIntersection(new Intersection("S", 0, 0, false));
        map.addIntersection(new Intersection("P", 100, 100, false));
        map.addIntersection(new Intersection("Q", 100, 0, false));
        map.addIntersection(new Intersection("E", 200, 0, false));
        // Fast route with a sharp turn at P.
        map.addRoad(new Road(0, "S", "P", 1.0, 60));
        map.addRoad(new Road(1, "P", "E", 1.0, 60));
        // Slower straight route through Q.
        map.addRoad(new Road(2, "S", "Q", 1.0, 20));
        map.addRoad(new Road(3, "Q", "E", 1.0, 20));
        final EnvironmentSimulator simulator = new EnvironmentSimulator(map);
        final PlannerController controller = new PlannerController(
                map, new RoutePlanner(map, simulator), simulator);

        final Route fastest = controller.computeRoute("S", "E");
        assertEquals("P", fastest.getPath().get(0).getEnd());

        final PlannerController.SafetyReport report = controller.checkSafety(fastest.getPath());
        assertTrue(report.hasAlternative());
        assertEquals("Q", report.getAlternative().get(0).getEnd());
        assertTrue(report.getAlternativeScore() > report.getScore());
    }

    // ---------- blocked start and end ----------

    /** A blocked start intersection gives a clear message. */
    @Test
    void testComputeRouteBlockedStart() {
        myController.setIntersectionBlocked("A", true);
        final IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> myController.computeRoute("A", "C"));
        assertTrue(ex.getMessage().contains("Start intersection A is blocked"));
    }

    /** A blocked end intersection gives a clear message. */
    @Test
    void testComputeRouteBlockedEnd() {
        myController.setIntersectionBlocked("C", true);
        final IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> myController.computeRoute("A", "C"));
        assertTrue(ex.getMessage().contains("End intersection C is blocked"));
    }

    // ---------- normal vs simulated time ----------

    /** In clear weather with no traffic, simulated time equals normal time. */
    @Test
    void testSimulatedTimeEqualsNormalWhenClear() {
        final List<Road> route = myController.computeRoute("A", "C").getPath();
        assertEquals(myController.getNormalTime(route),
                myController.getSimulatedTime(route), 1e-9);
    }

    /** Rain makes the simulated time longer than the normal time. */
    @Test
    void testSimulatedTimeLongerInRain() {
        final List<Road> route = myController.computeRoute("A", "C").getPath();
        myController.setWeather(WeatherCondition.RAINY);
        assertTrue(myController.getSimulatedTime(route) > myController.getNormalTime(route));
    }

    // ---------- traffic intensity ----------

    /** A traffic delay also sets the road's traffic intensity. */
    @Test
    void testTrafficDelaySetsIntensity() {
        myController.setTrafficDelay(0, 10);
        assertEquals(0.5, mySimulator.getTrafficIntensity(myController.findRoad(0)), 1e-9);
        myController.setTrafficDelay(0, 60);
        assertEquals(1.0, mySimulator.getTrafficIntensity(myController.findRoad(0)), 1e-9);
    }

    /** Reset clears the traffic intensity. */
    @Test
    void testResetClearsTrafficIntensity() {
        myController.setTrafficDelay(0, 20);
        myController.resetConditions();
        assertEquals(0.0, mySimulator.getTrafficIntensity(myController.findRoad(0)), 1e-9);
    }

    /** Heavy traffic on a road of the route is reported and marked by road ID. */
    @Test
    void testHeavyTrafficHazardIsLocated() {
        final List<Road> route = myController.computeRoute("A", "C").getPath();
        myController.setTrafficDelay(route.get(0).getId(), 20);
        final PlannerController.SafetyReport report = myController.checkSafety(route);
        assertTrue(report.getHazardRoadIds().contains(route.get(0).getId()));
        assertTrue(report.getWarnings().get(0).contains("Heavy traffic"));
        assertTrue(report.getScore() < 100);
    }

    /** Rain with moderate traffic is reported as rain combined with traffic. */
    @Test
    void testRainAndTrafficHazard() {
        final List<Road> route = myController.computeRoute("A", "C").getPath();
        myController.setWeather(WeatherCondition.RAINY);
        myController.setTrafficDelay(route.get(0).getId(), 10);
        final PlannerController.SafetyReport report = myController.checkSafety(route);
        assertTrue(report.getWarnings().get(0).contains("Rain combined with heavy traffic"));
    }

    // ---------- database: saving routes ----------

    /** The URL of the database used by the most recent databaseController call. */
    private String myDatabaseUrl;

    /**
     * Creates a controller on the test map that uses a new, empty database file.
     *
     * @return a controller whose database is ready
     * @throws IOException if the temporary file cannot be created
     */
    private PlannerController databaseController() throws IOException {
        final File file = Files.createTempFile("planner-test", ".db").toFile();
        file.delete();
        file.deleteOnExit();
        myDatabaseUrl = "jdbc:sqlite:" + file.getAbsolutePath();
        final PlannerController controller =
                new PlannerController(myMap, myPlanner, mySimulator, myDatabaseUrl);
        assertTrue(controller.initializeDatabase());
        return controller;
    }

    /**
     * Runs a query that returns one number, directly with JDBC, so the checks
     * do not depend on the code being tested.
     *
     * @param theSql the query
     * @return the number in the first column of the first row
     * @throws SQLException if the query fails
     */
    private double queryNumber(final String theSql) throws SQLException {
        try (Connection conn = DriverManager.getConnection(myDatabaseUrl);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(theSql)) {
            assertTrue(rs.next());
            return rs.getDouble(1);
        }
    }

    /**
     * Runs a query that returns one piece of text, directly with JDBC.
     *
     * @param theSql the query
     * @return the text in the first column of the first row
     * @throws SQLException if the query fails
     */
    private String queryText(final String theSql) throws SQLException {
        try (Connection conn = DriverManager.getConnection(myDatabaseUrl);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(theSql)) {
            assertTrue(rs.next());
            return rs.getString(1);
        }
    }

    /** Without a database, saving is not available. */
    @Test
    void testNoDatabase() {
        final PlannerController controller =
                new PlannerController(myMap, myPlanner, mySimulator, null);
        assertFalse(controller.initializeDatabase());
        assertFalse(controller.hasDatabase());
        assertNotNull(controller.getDatabaseProblem());
        assertThrows(IllegalStateException.class,
                () -> controller.saveRoute(controller.computeRoute("A", "C").getPath()));
    }

    /** A new database is ready to use. */
    @Test
    void testDatabaseReady() throws IOException {
        final PlannerController controller = databaseController();
        assertTrue(controller.hasDatabase());
        assertEquals(null, controller.getDatabaseProblem());
    }

    /** Saving a route stores its start, end, path and distance. */
    @Test
    void testSaveRoute() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        final int id = controller.saveRoute(controller.computeRoute("A", "C").getPath());
        assertTrue(id >= 1);
        assertEquals(1.0, queryNumber("SELECT COUNT(*) FROM routes"), 1e-9);
        assertEquals(2.0, queryNumber("SELECT distance FROM routes WHERE route_id = " + id),
                1e-9);
        assertEquals(1.0, queryNumber("SELECT COUNT(*) FROM routes WHERE start_node = 'A' "
                + "AND end_node = 'C' AND path = '0,2'"), 1e-9);
    }

    /** Saving stores a simulation run with the safety score and both times. */
    @Test
    void testSaveStoresSimulationRun() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        final List<Road> route = controller.computeRoute("A", "C").getPath();
        controller.setWeather(WeatherCondition.RAINY);
        final int id = controller.saveRoute(route);

        final String where = " FROM simulation_runs WHERE route_id = " + id;
        assertEquals(1.0, queryNumber("SELECT COUNT(*)" + where), 1e-9);
        assertEquals(controller.checkSafety(route).getScore(),
                queryNumber("SELECT safety_rating" + where), 1e-9);
        assertEquals(1.0, queryNumber("SELECT COUNT(*)" + where + " AND weather = 'RAINY'"),
                1e-9);
        assertTrue(queryNumber("SELECT simulated_time" + where)
                > queryNumber("SELECT normal_time" + where));
    }

    /**
     * Saving in snow stores the weather on the run. SNOW is not saved as a
     * hazard type, because the weather column already covers it.
     */
    @Test
    void testSaveStoresHazards() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        final List<Road> route = controller.computeRoute("A", "C").getPath();
        controller.setWeather(WeatherCondition.SNOWY);
        final int id = controller.saveRoute(route);
        final String where = " FROM simulation_runs WHERE route_id = " + id;
        assertEquals("SNOWY", queryText("SELECT weather" + where));
        assertEquals("", queryText("SELECT hazard_types" + where));
    }

    /** A route with no hazards saves an empty hazard_types and no route conditions. */
    @Test
    void testSaveSafeRouteHasNoHazards() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        controller.saveRoute(controller.computeRoute("A", "C").getPath());
        assertEquals("", queryText("SELECT hazard_types FROM simulation_runs"));
        assertEquals(0.0, queryNumber("SELECT COUNT(*) FROM route_conditions"), 1e-9);
        final SimulationRun loaded = new RouteDatabase(myDatabaseUrl)
                .loadSimulationRun(controller.getLastSimulationRun().getId(), myMap);
        assertTrue(loaded.getHazards().isEmpty());
        assertTrue(loaded.getRouteConditions().isEmpty());
    }

    /**
     * The hazard types are saved by name in enum order, and load back with a
     * count of 1 each.
     */
    @Test
    void testSaveAndLoadHazardTypes() throws IOException, SQLException {
        myMap.addIntersection(new Intersection("D", 100, 100, false));
        myMap.addRoad(new Road(4, "B", "D", 1.0, 30));
        final PlannerController controller = databaseController();
        final List<Road> route = controller.computeRoute("A", "D").getPath();
        controller.setTrafficDelay(4, 20);
        controller.saveRoute(route);

        assertEquals("SHARP_TURN,HEAVY_TRAFFIC",
                queryText("SELECT hazard_types FROM simulation_runs"));
        final SimulationRun loaded = new RouteDatabase(myDatabaseUrl)
                .loadSimulationRun(controller.getLastSimulationRun().getId(), myMap);
        assertEquals(List.of(Hazard.HazardType.SHARP_TURN, Hazard.HazardType.HEAVY_TRAFFIC),
                new ArrayList<>(loaded.getHazards().keySet()));
        assertEquals(1, loaded.getHazardTypeCount(Hazard.HazardType.SHARP_TURN));
        assertEquals(1, loaded.getHazardTypeCount(Hazard.HazardType.HEAVY_TRAFFIC));
        assertEquals(0, loaded.getHazardTypeCount(Hazard.HazardType.RAIN_AND_TRAFFIC));
    }

    /**
     * A blocked intersection, a blocked road and a 15 minute delay are saved with
     * the run and load back with the same types, locations, minutes and order.
     */
    @Test
    void testSaveAndLoadRouteConditions() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        final List<Road> route = controller.computeRoute("A", "C").getPath();
        controller.setIntersectionBlocked("H", true);
        controller.setRoadBlocked(3, true);
        controller.setTrafficDelay(0, 15);
        controller.saveRoute(route);

        final SimulationRun loaded = new RouteDatabase(myDatabaseUrl)
                .loadSimulationRun(controller.getLastSimulationRun().getId(), myMap);
        final List<RouteCondition> conditions = loaded.getRouteConditions();
        assertEquals(3, conditions.size());

        assertEquals(RouteCondition.ConditionType.BLOCKED_INTERSECTION, conditions.get(0).getType());
        assertEquals("H", conditions.get(0).getLocationId());
        assertEquals(0.0, conditions.get(0).getDelay(), 1e-9);

        assertEquals(RouteCondition.ConditionType.TRAFFIC_DELAY, conditions.get(1).getType());
        assertEquals("0", conditions.get(1).getLocationId());
        assertEquals(15.0, conditions.get(1).getDelay(), 1e-9);

        assertEquals(RouteCondition.ConditionType.BLOCKED_ROAD, conditions.get(2).getType());
        assertEquals("3", conditions.get(2).getLocationId());
        assertEquals(0.0, conditions.get(2).getDelay(), 1e-9);

        final List<RouteCondition> saved = controller.getLastSimulationRun().getRouteConditions();
        for (int i = 0; i < conditions.size(); i++) {
            assertEquals(saved.get(i).getId(), conditions.get(i).getId());
            assertEquals(loaded.getId(), conditions.get(i).getSimId());
        }
    }

    /** Storing a saved run again without any changes writes nothing. */
    @Test
    void testStoreUnchangedRunHasNoChanges() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        final List<Road> route = controller.computeRoute("A", "C").getPath();
        controller.setTrafficDelay(0, 20);
        controller.setTrafficDelay(2, 20);
        controller.setRoadBlocked(3, true);
        controller.saveRoute(route);
        assertEquals(2, controller.getLastSimulationRun()
                .getHazardTypeCount(Hazard.HazardType.HEAVY_TRAFFIC));

        assertEquals(PlannerController.SaveResult.NO_CHANGES, controller.storeSimulationRun());
        assertEquals(1.0, queryNumber("SELECT COUNT(*) FROM simulation_runs"), 1e-9);
        assertEquals(3.0, queryNumber("SELECT COUNT(*) FROM route_conditions"), 1e-9);
    }

    /** An empty route cannot be saved. */
    @Test
    void testSaveEmptyRoute() throws IOException {
        final PlannerController controller = databaseController();
        assertThrows(IllegalArgumentException.class, () -> controller.saveRoute(List.of()));
    }

    /** Saving the same route twice keeps one route but adds a second simulation run. */
    @Test
    void testSaveSameRouteTwice() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        final List<Road> route = controller.computeRoute("A", "C").getPath();
        final int first = controller.saveRoute(route);
        controller.setWeather(WeatherCondition.RAINY);
        final int second = controller.saveRoute(route);
        assertEquals(first, second);
        assertEquals(1.0, queryNumber("SELECT COUNT(*) FROM routes"), 1e-9);
        assertEquals(2.0, queryNumber("SELECT COUNT(*) FROM simulation_runs"), 1e-9);
    }

    /** Saving the same route twice with nothing changed saves nothing new. */
    @Test
    void testSaveUnchangedRouteTwiceSavesNothingNew() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        final List<Road> route = controller.computeRoute("A", "C").getPath();
        final int first = controller.saveRoute(route);
        final int runId = controller.getLastSimulationRun().getId();
        final int second = controller.saveRoute(route);
        assertEquals(first, second);
        assertEquals(runId, controller.getLastSimulationRun().getId());
        assertEquals(1.0, queryNumber("SELECT COUNT(*) FROM routes"), 1e-9);
        assertEquals(1.0, queryNumber("SELECT COUNT(*) FROM simulation_runs"), 1e-9);
    }

    /** After a restart, saving a route that is already in the database saves nothing new. */
    @Test
    void testSaveSameRouteAfterRestart() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        final int first = controller.saveRoute(controller.computeRoute("A", "C").getPath());
        final PlannerController restarted =
                new PlannerController(myMap, myPlanner, mySimulator, myDatabaseUrl);
        assertTrue(restarted.initializeDatabase());
        final int second = restarted.saveRoute(restarted.computeRoute("A", "C").getPath());
        assertEquals(first, second);
        assertEquals(1.0, queryNumber("SELECT COUNT(*) FROM routes"), 1e-9);
        assertEquals(1.0, queryNumber("SELECT COUNT(*) FROM simulation_runs"), 1e-9);
    }

    /** Saving a route again after saving a different one reuses the first route. */
    @Test
    void testSaveRouteAgainAfterAnotherRoute() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        final int first = controller.saveRoute(controller.computeRoute("A", "C").getPath());
        controller.saveRoute(controller.computeRoute("A", "B").getPath());
        final int third = controller.saveRoute(controller.computeRoute("A", "C").getPath());
        assertEquals(first, third);
        assertEquals(2.0, queryNumber("SELECT COUNT(*) FROM routes"), 1e-9);
        assertEquals(2.0, queryNumber("SELECT COUNT(*) FROM simulation_runs"), 1e-9);
    }

    /** A run with the same values but different conditions is saved as a new run. */
    @Test
    void testSaveSameValuesDifferentConditionsIsNewRun() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        final List<Road> route = controller.computeRoute("A", "C").getPath();
        final int routeId = controller.saveRoute(route);
        controller.setIntersectionBlocked("H", true);
        controller.saveRoute(route);

        final List<RunSummary> runs = controller.getRunSummaries(routeId);
        assertEquals(2, runs.size());
        assertEquals(runs.get(0).weather(), runs.get(1).weather());
        assertEquals(runs.get(0).safetyRating(), runs.get(1).safetyRating());
        assertEquals(runs.get(0).simulatedTime(), runs.get(1).simulatedTime(), 1e-9);
        assertEquals(0, runs.get(0).conditionCount());
        assertEquals(1, runs.get(1).conditionCount());
    }

    // ---------- database: storing routes and runs ----------

    /** Storing a route before one is planned is an error. */
    @Test
    void testStoreRouteWithoutRoute() throws IOException {
        final PlannerController controller = databaseController();
        assertThrows(IllegalStateException.class, controller::storeRoute);
    }

    /** Storing a route without a ready database is an error. */
    @Test
    void testStoreRouteWithoutDatabase() {
        myController.setLastRoute(myController.computeRoute("A", "C"));
        assertThrows(IllegalStateException.class, myController::storeRoute);
    }

    /** A new route is saved and gets an ID; storing it again writes nothing. */
    @Test
    void testStoreRouteThenNoChanges() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        controller.setLastRoute(controller.computeRoute("A", "C"));
        assertEquals(PlannerController.SaveResult.SAVED, controller.storeRoute());
        assertTrue(controller.getLastRoute().isSaved());
        assertEquals(PlannerController.SaveResult.NO_CHANGES, controller.storeRoute());
        assertEquals(1.0, queryNumber("SELECT COUNT(*) FROM routes"), 1e-9);
    }

    /** The last route and run cannot be set to null. */
    @Test
    void testSetLastRouteAndRunRejectNull() {
        assertThrows(NullPointerException.class, () -> myController.setLastRoute(null));
        assertThrows(NullPointerException.class, () -> myController.setLastSimulationRun(null));
    }

    /** Storing a run before one is created is an error. */
    @Test
    void testStoreSimulationRunWithoutRun() throws IOException {
        final PlannerController controller = databaseController();
        assertThrows(IllegalStateException.class, controller::storeSimulationRun);
    }

    /** A run whose route has not been saved cannot be stored. */
    @Test
    void testStoreRunForUnsavedRoute() throws IOException {
        final PlannerController controller = databaseController();
        controller.setLastSimulationRun(newRun(controller.computeRoute("A", "C")));
        assertThrows(IllegalStateException.class, controller::storeSimulationRun);
    }

    /** A run holding an unsaved copy of the saved last route is stored under that route. */
    @Test
    void testStoreRunUsesSavedLastRoute() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        final Route route = controller.computeRoute("A", "C");
        controller.setLastRoute(route);
        controller.storeRoute();
        controller.setLastSimulationRun(newRun(route));
        assertEquals(PlannerController.SaveResult.SAVED, controller.storeSimulationRun());
        final int routeId = controller.getLastRoute().getId();
        assertEquals(routeId, controller.getLastSimulationRun().getRoute().getId());
        assertEquals(routeId, queryNumber("SELECT route_id FROM simulation_runs"), 1e-9);
    }

    /** A saved run whose weather changed is updated, not saved a second time. */
    @Test
    void testStoreRunChangedWeatherIsUpdated() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        controller.saveRoute(controller.computeRoute("A", "C").getPath());
        final SimulationRun saved = controller.getLastSimulationRun();
        controller.setLastSimulationRun(changedRun(saved, WeatherCondition.SNOWY,
                saved.getHazards(), saved.getRouteConditions()));
        assertEquals(PlannerController.SaveResult.UPDATED, controller.storeSimulationRun());
        assertEquals("SNOWY", queryText("SELECT weather FROM simulation_runs"));
        assertEquals(1.0, queryNumber("SELECT COUNT(*) FROM simulation_runs"), 1e-9);
    }

    /** A saved run with a new hazard type is updated. */
    @Test
    void testStoreRunNewHazardTypeIsUpdated() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        controller.saveRoute(controller.computeRoute("A", "C").getPath());
        final SimulationRun saved = controller.getLastSimulationRun();
        final EnumMap<Hazard.HazardType, Integer> hazards = saved.getHazards();
        hazards.put(Hazard.HazardType.RAIN_AND_TRAFFIC, 1);
        controller.setLastSimulationRun(changedRun(saved, saved.getWeather(), hazards,
                saved.getRouteConditions()));
        assertEquals(PlannerController.SaveResult.UPDATED, controller.storeSimulationRun());
        assertEquals("RAIN_AND_TRAFFIC", queryText("SELECT hazard_types FROM simulation_runs"));
    }

    /** A saved run whose conditions changed is updated and its conditions are replaced. */
    @Test
    void testStoreRunChangedConditionsIsUpdated() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        controller.setTrafficDelay(0, 10);
        controller.saveRoute(controller.computeRoute("A", "C").getPath());
        final SimulationRun saved = controller.getLastSimulationRun();
        final List<RouteCondition> longerDelay = List.of(
                new RouteCondition("0", 25, RouteCondition.ConditionType.TRAFFIC_DELAY));
        controller.setLastSimulationRun(changedRun(saved, saved.getWeather(),
                saved.getHazards(), longerDelay));
        assertEquals(PlannerController.SaveResult.UPDATED, controller.storeSimulationRun());
        assertEquals(1.0, queryNumber("SELECT COUNT(*) FROM route_conditions"), 1e-9);
        assertEquals(25.0, queryNumber("SELECT penalty FROM route_conditions"), 1e-9);
    }

    // ---------- database: saved route and run summaries ----------

    /** The summaries list each saved route with its run count, and each run of a route. */
    @Test
    void testRouteAndRunSummaries() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        final List<Road> aToC = controller.computeRoute("A", "C").getPath();
        final int first = controller.saveRoute(aToC);
        controller.setWeather(WeatherCondition.RAINY);
        controller.saveRoute(aToC);
        final int second = controller.saveRoute(controller.computeRoute("A", "B").getPath());

        final List<RouteSummary> routes = controller.getRouteSummaries();
        assertEquals(2, routes.size());
        assertEquals(first, routes.get(0).routeId());
        assertEquals(2, routes.get(0).runCount());
        assertEquals(second, routes.get(1).routeId());
        assertEquals(1, routes.get(1).runCount());

        final List<RunSummary> runs = controller.getRunSummaries(first);
        assertEquals(2, runs.size());
        assertEquals(WeatherCondition.CLEAR, runs.get(0).weather());
        assertEquals(WeatherCondition.RAINY, runs.get(1).weather());
    }

    /** A new database has no saved route summaries. */
    @Test
    void testRouteSummariesEmpty() throws IOException, SQLException {
        assertTrue(databaseController().getRouteSummaries().isEmpty());
    }

    // ---------- database: loading saved runs ----------

    /** Loading a run puts back its weather, blocked intersection, blocked road and traffic. */
    @Test
    void testLoadRunRestoresConditions() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        controller.setWeather(WeatherCondition.RAINY);
        controller.setIntersectionBlocked("H", true);
        controller.setRoadBlocked(3, true);
        controller.setTrafficDelay(0, 15);
        controller.saveRoute(controller.computeRoute("A", "C").getPath());
        final int runId = controller.getLastSimulationRun().getId();
        controller.resetConditions();

        controller.loadRun(runId);

        assertEquals(WeatherCondition.RAINY, controller.getWeather());
        assertTrue(controller.findIntersection("H").isBlocked());
        assertTrue(controller.findRoad(3).isBlocked());
        assertEquals(15.0, controller.findRoad(0).getTrafficDelay(), 1e-9);
        assertEquals(0.75, mySimulator.getTrafficIntensity(controller.findRoad(0)), 1e-9);
    }

    /** Loading a run brings back its road obstacles, which can then be removed. */
    @Test
    void testLoadRunRestoresObstacle() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        controller.addRoadObstacle(3, RoadObstacle.ObstacleType.CONSTRUCTION);
        controller.saveRoute(controller.computeRoute("A", "C").getPath());
        final int runId = controller.getLastSimulationRun().getId();
        controller.resetConditions();
        assertFalse(controller.findRoad(3).isBlocked());

        controller.loadRun(runId);

        assertTrue(controller.findRoad(3).isBlocked());
        controller.removeRoadObstacle(3, RoadObstacle.ObstacleType.CONSTRUCTION);
        assertFalse(controller.findRoad(3).isBlocked());
    }

    /** Saving again after loading a run with an obstacle saves nothing new. */
    @Test
    void testSaveAfterLoadingObstacleRunSavesNothingNew() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        controller.addRoadObstacle(3, RoadObstacle.ObstacleType.ACCIDENT);
        final List<Road> route = controller.computeRoute("A", "C").getPath();
        controller.saveRoute(route);
        final int runId = controller.getLastSimulationRun().getId();
        controller.resetConditions();
        controller.loadRun(runId);

        controller.saveRoute(route);

        assertEquals(runId, controller.getLastSimulationRun().getId());
        assertEquals(1.0, queryNumber("SELECT COUNT(*) FROM simulation_runs"), 1e-9);
        assertEquals("OBSTACLE_ACCIDENT",
                queryText("SELECT condition_type FROM route_conditions"));
    }

    /** Loading a run clears conditions that were not part of it. */
    @Test
    void testLoadRunClearsOtherConditions() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        controller.saveRoute(controller.computeRoute("A", "C").getPath());
        final int runId = controller.getLastSimulationRun().getId();
        controller.setWeather(WeatherCondition.SNOWY);
        controller.setIntersectionBlocked("B", true);
        controller.setTrafficDelay(2, 30);

        controller.loadRun(runId);

        assertEquals(WeatherCondition.CLEAR, controller.getWeather());
        assertFalse(controller.findIntersection("B").isBlocked());
        assertEquals(0.0, controller.findRoad(2).getTrafficDelay(), 1e-9);
    }

    /**
     * Loading a run makes its saved route and run the current ones, so storing
     * the run again finds nothing to change.
     */
    @Test
    void testLoadRunSetsLastRouteAndRun() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        final int routeId = controller.saveRoute(controller.computeRoute("A", "C").getPath());
        final int runId = controller.getLastSimulationRun().getId();
        controller.saveRoute(controller.computeRoute("A", "B").getPath());

        final SimulationRun loaded = controller.loadRun(runId);

        assertEquals(runId, loaded.getId());
        assertEquals(routeId, controller.getLastRoute().getId());
        assertEquals("0,2", controller.getLastRoute().getPathString());
        assertEquals(runId, controller.getLastSimulationRun().getId());
        assertEquals(PlannerController.SaveResult.NO_CHANGES, controller.storeSimulationRun());
    }

    /** Loading a run ID that was never saved fails. */
    @Test
    void testLoadRunUnknownId() throws IOException {
        final PlannerController controller = databaseController();
        assertThrows(SQLException.class, () -> controller.loadRun(999));
    }

    /** Loading a run without a ready database is an error. */
    @Test
    void testLoadRunWithoutDatabase() {
        assertThrows(IllegalStateException.class, () -> myController.loadRun(1));
    }

    /**
     * A run with a condition on an intersection that is not on the map is
     * not loaded, and the current conditions are left as they were.
     */
    @Test
    void testLoadRunUnknownLocationChangesNothing() throws IOException, SQLException {
        final PlannerController controller = databaseController();
        controller.setIntersectionBlocked("H", true);
        controller.saveRoute(controller.computeRoute("A", "C").getPath());
        final int runId = controller.getLastSimulationRun().getId();

        final MapGraph mapWithoutH = new MapGraph(new ArrayList<>(), new ArrayList<>());
        mapWithoutH.addIntersection(new Intersection("A", 0, 0, false));
        mapWithoutH.addIntersection(new Intersection("B", 100, 0, false));
        mapWithoutH.addIntersection(new Intersection("C", 200, 0, false));
        mapWithoutH.addRoad(new Road(0, "A", "B", 1.0, 30));
        mapWithoutH.addRoad(new Road(1, "B", "A", 1.0, 30));
        mapWithoutH.addRoad(new Road(2, "B", "C", 1.0, 30));
        mapWithoutH.addRoad(new Road(3, "C", "B", 1.0, 30));
        final EnvironmentSimulator simulator = new EnvironmentSimulator(mapWithoutH);
        final PlannerController other = new PlannerController(mapWithoutH,
                new RoutePlanner(mapWithoutH, simulator), simulator, myDatabaseUrl);
        assertTrue(other.initializeDatabase());
        other.setWeather(WeatherCondition.SNOWY);

        assertThrows(IllegalArgumentException.class, () -> other.loadRun(runId));
        assertEquals(WeatherCondition.SNOWY, other.getWeather());
        assertNull(other.getLastSimulationRun());
    }

    /**
     * Creates an unsaved simulation run on a route with clear weather, no
     * hazards and no conditions.
     *
     * @param theRoute the route that was simulated
     * @return the new run
     */
    private static SimulationRun newRun(final Route theRoute) {
        return new SimulationRun(theRoute, 0.0, WeatherCondition.CLEAR,
                new EnumMap<>(Hazard.HazardType.class), List.of(), 100, 0.1, 0.1);
    }

    /**
     * Copies a run with a different weather, hazards and conditions, keeping its
     * ID, route, traffic, rating and times.
     *
     * @param theRun the run to copy
     * @param theWeather the weather of the copy
     * @param theHazards the hazard counts of the copy
     * @param theConditions the conditions of the copy
     * @return the changed copy
     */
    private static SimulationRun changedRun(final SimulationRun theRun,
                                            final WeatherCondition theWeather,
                                            final EnumMap<Hazard.HazardType, Integer> theHazards,
                                            final List<RouteCondition> theConditions) {
        return new SimulationRun(theRun.getId(), theRun.getRoute(), theRun.getAverageTraffic(),
                theWeather, theHazards, theConditions, theRun.getSafetyRating(),
                theRun.getNormalTime(), theRun.getSimulatedTime());
    }

    // ---------- exporting route plans (CSV) ----------

    /** The exported plan has a summary with the start, end, weather and safety. */
    @Test
    void testCsvSummary() {
        final String csv = myController.buildRoutePlanCsv(
                myController.computeRoute("A", "C").getPath());
        assertTrue(csv.startsWith("Route Plan"));
        assertTrue(csv.contains("Start,A"));
        assertTrue(csv.contains("End,C"));
        assertTrue(csv.contains("Weather,CLEAR"));
        assertTrue(csv.contains("Total distance (mi),2.0"));
        assertTrue(csv.contains("Normal time (min),4.0"));
        assertTrue(csv.contains("Safety score,100"));
        assertTrue(csv.contains("Safety rating,SAFE"));
    }

    /** The exported plan has one row per road, in travel order. */
    @Test
    void testCsvRoadRows() {
        final String csv = myController.buildRoutePlanCsv(
                myController.computeRoute("A", "C").getPath());
        assertTrue(csv.contains("Step,From,To,Distance (mi)"));
        assertTrue(csv.contains("1,A,B,1.0,30.0,0.0,2.0,No,No"));
        assertTrue(csv.contains("2,B,C,1.0,30.0,0.0,2.0,No,No"));
    }

    /** A route with no hazards says so in the plan. */
    @Test
    void testCsvNoHazards() {
        final String csv = myController.buildRoutePlanCsv(
                myController.computeRoute("A", "C").getPath());
        assertTrue(csv.contains("No hazards found on this route"));
    }

    /** Weather and its effect on the time are part of the plan. */
    @Test
    void testCsvSnowHazard() {
        final List<Road> route = myController.computeRoute("A", "C").getPath();
        myController.setWeather(WeatherCondition.SNOWY);
        final String csv = myController.buildRoutePlanCsv(route);
        assertTrue(csv.contains("Weather,SNOWY"));
        assertTrue(csv.contains("Snowy weather"));
        assertFalse(csv.contains("Simulated time (min),4.0"));
    }

    /** A road with heavy traffic is marked as a hazard in its row. */
    @Test
    void testCsvTrafficRowMarked() {
        final List<Road> route = myController.computeRoute("A", "C").getPath();
        myController.setTrafficDelay(route.get(0).getId(), 20);
        final String csv = myController.buildRoutePlanCsv(route);
        assertTrue(csv.contains("1,A,B,1.0,30.0,20.0,22.0,No,Yes"));
        assertTrue(csv.contains("Heavy traffic on A -> B"));
    }

    /** A blocked road on the route is shown as blocked in its row. */
    @Test
    void testCsvBlockedRoad() {
        final List<Road> route = myController.computeRoute("A", "C").getPath();
        myController.setRoadBlocked(route.get(1).getId(), true);
        final String csv = myController.buildRoutePlanCsv(route);
        assertTrue(csv.contains("2,B,C,1.0,30.0,0.0,2.0,Yes,Yes"));
        assertTrue(csv.contains("Safety rating,UNSAFE"));
    }

    /** An empty route cannot be exported. */
    @Test
    void testCsvEmptyRoute() {
        assertThrows(IllegalArgumentException.class,
                () -> myController.buildRoutePlanCsv(List.of()));
    }

    /** A null route cannot be exported. */
    @Test
    void testCsvNullRoute() {
        assertThrows(NullPointerException.class,
                () -> myController.buildRoutePlanCsv(null));
    }

    /** Values with commas or quotes are quoted so the CSV stays valid. */
    @Test
    void testCsvEscape() {
        assertEquals("plain", PlannerController.csvEscape("plain"));
        assertEquals("\"A, B\"", PlannerController.csvEscape("A, B"));
        assertEquals("\"say \"\"hi\"\"\"", PlannerController.csvEscape("say \"hi\""));
    }

    /** The plan is written to a file with the same text. */
    @Test
    void testExportRoutePlanWritesFile() throws IOException {
        final List<Road> route = myController.computeRoute("A", "C").getPath();
        final Path file = Files.createTempFile("route-plan", ".csv");
        file.toFile().deleteOnExit();
        myController.exportRoutePlan(route, file);
        assertEquals(myController.buildRoutePlanCsv(route), Files.readString(file));
    }

    /** Exporting needs a file. */
    @Test
    void testExportRoutePlanNullFile() {
        final List<Road> route = myController.computeRoute("A", "C").getPath();
        assertThrows(NullPointerException.class,
                () -> myController.exportRoutePlan(route, null));
    }
}