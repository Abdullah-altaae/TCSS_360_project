package controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import model.*;
import model.EnvironmentSimulator.WeatherCondition;
import view.PlannerDashboard;

/**
 * The controller in the MVC design. It sits between the
 * {@link PlannerDashboard} (view) and the model classes.
 * <p>
 * The view passes user actions to this class, such as "plan a route from
 * A to G" or "make the weather snowy". The controller checks the input,
 * asks the model to do the work and tells the view what to display. The
 * view never calls the model's logic directly.
 * </p>
 * <p>
 * When a condition changes (weather, traffic or a blocked road or
 * intersection), the last planned route is planned again so the user
 * immediately sees the effect.
 * </p>
 * <p>
 * After every route is planned, the controller asks the
 * {@link SafetyChecker} for the route's hazards and safety rating and
 * sends a {@link SafetyReport} to the view.
 * </p>
 * <p>
 * When a database URL is given, routes can be saved together with a
 * simulation run and its hazards ({@link RouteDatabase}).
 * </p>
 * <p>
 * The map highlights the selection of whichever panel was used last: the
 * Simulation panel's intersection and road, or the intersection last
 * chosen in Route Input.
 * </p>
 *
 * @author Anjana Virani
 * @version 11 December 2026
 */
public class PlannerController {

    /** How many routes to ask the planner for when looking for a safer one. */
    private static final int ALTERNATIVES_TO_CHECK = 3;

    /** The most routes the user can switch between for one start and end. */
    private static final int ROUTE_OPTIONS = 3;

    /**
     * The traffic delay, in minutes, that counts as the heaviest traffic
     * (intensity 1.0). A 10 minute delay is intensity 0.5.
     */
    private static final double MINUTES_FOR_FULL_TRAFFIC = 20.0;

    /** Traffic intensity at which SafetyChecker reports heavy traffic. */
    private static final double HEAVY_TRAFFIC = 0.7;

    /** Traffic intensity at which SafetyChecker reports rain with traffic. */
    private static final double RAIN_TRAFFIC = 0.5;

    /** Number of minutes in one hour, used when exporting route plans. */
    private static final double MINUTES_PER_HOUR = 60.0;

    /** The Url used to create the RouteDatabase object. */
    private static final String myDBUrl = "jdbc:sqlite:CarPlanner_Database.db";

    /** The city map. */
    private final MapGraph myMap;

    /** The planner used to compute routes. */
    private final RoutePlanner myPlanner;

    /** The simulator that applies weather, traffic and obstacles. */
    private final EnvironmentSimulator mySimulator;

    /** The safety checker that finds hazards on a route. */
    private final SafetyChecker mySafetyChecker;

    /** Writes routes to the database, or null if there is no database. */
    private final RouteDatabase myDatabase;

    /** Whether the database tables are ready to use. */
    private boolean myDatabaseReady;

    /** Why the database cannot be used, or null if it can. */
    private String myDatabaseProblem = "No database was set up.";

    /** The view that displays results, or null until it is set. */
    private PlannerDashboard myView;

    /** The start of the last successfully planned route, or null. */
    private String myLastStartId;

    /** The end of the last successfully planned route, or null. */
    private String myLastEndId;

    /** The last route shown to the user, or null. */
    private Route myLastRoute;

    /** The routes the user can switch between, fastest first. */
    private List<List<Road>> myRouteOptions = new ArrayList<>();

    /** The index in myRouteOptions of the route being shown. */
    private int myRouteIndex;

    /** The last simulation run that was created or saved, or null. */
    private SimulationRun myLastSimulationRun;

    /** The name of the intersection selected in the view, or null if none. */
    private String mySelectedIntersectionId;

    /** The ID of the road selected in the view, or null if none. */
    private Integer mySelectedRoadId;

    /** The intersection last chosen in Route Input, or null if none. */
    private String myPlannerIntersectionId;

    /** Which panel's selection the map shows. */
    private SelectionFocus myFocus = SelectionFocus.SIMULATION;

    /**
     * Creates a controller for the given map, route planner and simulator
     * that saves to the default database file. Call
     * {@link #initializeDatabase()} before saving routes.
     *
     * @param theMap the city map
     * @param thePlanner the route planner
     * @param theSimulator the environment simulator
     * @throws NullPointerException if any argument is null
     */
    public PlannerController(final MapGraph theMap, final RoutePlanner thePlanner,
                             final EnvironmentSimulator theSimulator) {
        this(theMap, thePlanner, theSimulator, myDBUrl);
    }

    /**
     * Creates a controller for the given map, route planner, simulator and
     * database. Call {@link #initializeDatabase()} before saving routes.
     *
     * @param theMap the city map
     * @param thePlanner the route planner
     * @param theSimulator the environment simulator
     * @param theDatabaseUrl the database URL, for example
     *                       "jdbc:sqlite:CarPlanner_DataBase.db", or null for
     *                       no database
     * @throws NullPointerException if theMap, thePlanner or theSimulator is null
     */
    public PlannerController(final MapGraph theMap, final RoutePlanner thePlanner,
                             final EnvironmentSimulator theSimulator,
                             final String theDatabaseUrl) {
        myMap = Objects.requireNonNull(theMap, "map must not be null");
        myPlanner = Objects.requireNonNull(thePlanner, "planner must not be null");
        mySimulator = Objects.requireNonNull(theSimulator, "simulator must not be null");
        mySafetyChecker = new SafetyChecker(mySimulator, myMap);
        myDatabase = theDatabaseUrl == null ? null : new RouteDatabase(theDatabaseUrl);
    }

    /**
     * Sets the view that this controller sends results to.
     *
     * @param theView the dashboard to update
     * @throws NullPointerException if theView is null
     */
    public void setView(final PlannerDashboard theView) {
        myView = Objects.requireNonNull(theView, "view must not be null");
    }

    // ------------------------------------------------------------------
    // Data for the view
    // ------------------------------------------------------------------

    /**
     * Returns the names of all intersections on the map, in the order they
     * were added. The view uses these to fill its drop-downs.
     *
     * @return an unmodifiable list of intersection names
     */
    public List<String> getIntersectionNames() {
        final List<String> names = new ArrayList<>();
        for (final Intersection intersection : myMap.getIntersections()) {
            names.add(intersection.getId());
        }
        return Collections.unmodifiableList(names);
    }

    /**
     * Returns all roads on the map. The view uses these to fill its road
     * drop-down.
     *
     * @return an unmodifiable list of roads
     */
    public List<Road> getRoads() {
        return Collections.unmodifiableList(new ArrayList<>(myMap.getRoads()));
    }

    /**
     * Finds the intersection with the given name on the map.
     *
     * @param theId the intersection name to look for
     * @return the matching intersection, or null if there is none
     */
    public Intersection findIntersection(final String theId) {
        for (final Intersection intersection : myMap.getIntersections()) {
            if (intersection.getId().equals(theId)) {
                return intersection;
            }
        }
        return null;
    }

    /**
     * Finds the road with the given ID on the map.
     *
     * @param theId the road ID to look for
     * @return the matching road, or null if there is none
     */
    public Road findRoad(final int theId) {
        for (final Road road : myMap.getRoads()) {
            if (road.getId() == theId) {
                return road;
            }
        }
        return null;
    }

    /**
     * Returns the current weather condition.
     *
     * @return the current weather
     */
    public WeatherCondition getWeather() {
        return mySimulator.getWeather();
    }

    /**
     * Returns the travel time of a road adjusted for the current weather
     * and the road's traffic delay.
     *
     * @param theRoad the road
     * @return the adjusted travel time, in hours
     */
    public double getAdjustedTravelTime(final Road theRoad) {
        return mySimulator.calculateAdjustedTravelTime(theRoad);
    }

    // ------------------------------------------------------------------
    // Selection
    // ------------------------------------------------------------------

    /** The panel whose selection the map shows. */
    public enum SelectionFocus {
        /** The Simulation panel's intersection and road. */
        SIMULATION,
        /** The intersection last chosen in Route Input, with no road. */
        ROUTE_INPUT
    }

    /**
     * Selects an intersection from the Simulation panel and moves the focus
     * there. A null or unknown name clears the selection.
     *
     * @param theId the name of the intersection, or null for none
     */
    public void selectIntersection(final String theId) {
        mySelectedIntersectionId = findIntersection(theId) == null ? null : theId;
        myFocus = SelectionFocus.SIMULATION;
        showSelection();
    }

    /**
     * Selects a road from the Simulation panel and moves the focus there. A
     * null or unknown ID clears the selection.
     *
     * @param theId the ID of the road, or null for none
     */
    public void selectRoad(final Integer theId) {
        mySelectedRoadId = theId == null || findRoad(theId) == null ? null : theId;
        myFocus = SelectionFocus.SIMULATION;
        showSelection();
    }

    /**
     * Selects an intersection from the Route Input Start or End box and
     * moves the focus there. A null or unknown name clears the selection.
     *
     * @param theId the name of the intersection, or null for none
     */
    public void selectPlannerIntersection(final String theId) {
        myPlannerIntersectionId = findIntersection(theId) == null ? null : theId;
        myFocus = SelectionFocus.ROUTE_INPUT;
        showSelection();
    }

    /**
     * Returns the name of the selected intersection.
     *
     * @return the selected intersection's name, or null if none is selected
     */
    public String getSelectedIntersectionId() {
        return mySelectedIntersectionId;
    }

    /**
     * Returns the ID of the selected road.
     *
     * @return the selected road's ID, or null if none is selected
     */
    public Integer getSelectedRoadId() {
        return mySelectedRoadId;
    }

    /**
     * Returns the name of the intersection last chosen in Route Input.
     *
     * @return the intersection's name, or null if none is selected
     */
    public String getPlannerIntersectionId() {
        return myPlannerIntersectionId;
    }

    /**
     * Returns the panel whose selection the map shows.
     *
     * @return the current focus
     */
    public SelectionFocus getFocus() {
        return myFocus;
    }

    /**
     * Returns the name of the intersection the map highlights.
     *
     * @return the focused panel's intersection, or null if none
     */
    public String getShownIntersectionId() {
        return myFocus == SelectionFocus.ROUTE_INPUT
                ? myPlannerIntersectionId : mySelectedIntersectionId;
    }

    /**
     * Returns the ID of the road the map highlights. No road is shown while
     * Route Input has the focus.
     *
     * @return the selected road's ID, or null if none is shown
     */
    public Integer getShownRoadId() {
        return myFocus == SelectionFocus.ROUTE_INPUT ? null : mySelectedRoadId;
    }

    /**
     * Tells the view which intersection and road to highlight. Does nothing
     * if no view has been set.
     */
    private void showSelection() {
        if (myView != null) {
            myView.showSelectedIntersection(getShownIntersectionId());
            myView.showSelectedRoad(getShownRoadId());
        }
    }

    // ------------------------------------------------------------------
    // Route planning
    // ------------------------------------------------------------------

    /**
     * Checks the input and computes a route between two intersections.
     * This method does not touch the view, so it can be unit tested
     * without opening a window.
     *
     * @param theStartId the name of the start intersection
     * @param theEndId the name of the end intersection
     * @return the route as an ordered list of roads
     * @throws IllegalArgumentException if either name is missing or unknown,
     *                                  if both names are the same, or if no
     *                                  route exists
     */
    public Route computeRoute(final String theStartId, final String theEndId) {
        if (theStartId == null || theEndId == null) {
            throw new IllegalArgumentException(
                    "Please choose both a start and an end intersection.");
        }
        if (theStartId.equals(theEndId)) {
            throw new IllegalArgumentException(
                    "Start and end intersections must be different.");
        }

        final Intersection start = findIntersection(theStartId);
        final Intersection end = findIntersection(theEndId);
        if (start == null || end == null) {
            throw new IllegalArgumentException("Unknown intersection: "
                    + (start == null ? theStartId : theEndId));
        }
        if (start.isBlocked()) {
            throw new IllegalArgumentException(
                    "Start intersection " + theStartId + " is blocked.");
        }
        if (end.isBlocked()) {
            throw new IllegalArgumentException(
                    "End intersection " + theEndId + " is blocked.");
        }

        final List<Road> route = myPlanner.findRoute(start, end);
        if (route == null || route.isEmpty()) {
            throw new IllegalArgumentException(
                    "No route found from " + theStartId + " to " + theEndId + ".");
        }
        return new Route(theStartId, theEndId, route);
    }

    /**
     * Handles a "Plan Route" request from the view. Computes the route and
     * tells the view to show it, or tells the view to show an error and
     * clears the old route from the map.
     *
     * @param theStartId the name of the start intersection
     * @param theEndId the name of the end intersection
     * @throws IllegalStateException if no view has been set
     */
    public void planRoute(final String theStartId, final String theEndId) {
        planRoute(theStartId, theEndId, false);
    }

    /**
     * Plans a route and tells the view the result. Automatic re-plans (after
     * a condition changes) only log errors, so the user does not get a
     * pop-up for every change.
     *
     * @param theStartId the name of the start intersection
     * @param theEndId the name of the end intersection
     * @param theAutomatic true if this is an automatic re-plan
     * @throws IllegalStateException if no view has been set
     */
    private void planRoute(final String theStartId, final String theEndId,
                           final boolean theAutomatic) {
        if (myView == null) {
            throw new IllegalStateException("setView must be called before planRoute");
        }
        try {
            final Route best = computeRoute(theStartId, theEndId);
            final List<List<Road>> options = myPlanner.findAlternativeRoutes(
                    findIntersection(theStartId), findIntersection(theEndId), ROUTE_OPTIONS);
            if (options.isEmpty()) {
                options.add(best.getPath());
            }
            // An automatic re-plan keeps the route the user switched to, if
            // there is still one at that position.
            final boolean sameEnds = theStartId.equals(myLastStartId)
                    && theEndId.equals(myLastEndId);
            myRouteIndex = theAutomatic && sameEnds && myRouteIndex < options.size()
                    ? myRouteIndex : 0;
            myRouteOptions = options;
            myLastStartId = theStartId;
            myLastEndId = theEndId;
            showRouteOption();
        } catch (final RuntimeException ex) {
            final String message = ex instanceof IllegalArgumentException
                    ? ex.getMessage() : "Route planning failed: " + ex.getMessage();
            myLastRoute = null;
            myRouteOptions = new ArrayList<>();
            myRouteIndex = 0;
            myView.clearRoute();
            myView.showRouteOptions(0, 0);
            if (theAutomatic) {
                myView.logError(message);
            } else {
                myView.showError(message);
            }
        }
    }

    /**
     * Handles the "Switch Route" button: shows the next route between the
     * same start and end, going back to the first after the last. Does
     * nothing if there is only one route.
     *
     * @throws IllegalStateException if no view has been set
     */
    public void switchRoute() {
        if (myView == null) {
            throw new IllegalStateException("setView must be called before switchRoute");
        }
        if (myRouteOptions.size() < 2) {
            return;
        }
        myRouteIndex = (myRouteIndex + 1) % myRouteOptions.size();
        showRouteOption();
    }

    /**
     * Returns how many routes the user can switch between.
     *
     * @return the number of routes, or 0 if no route is planned
     */
    public int getRouteOptionCount() {
        return myRouteOptions.size();
    }

    /**
     * Returns which route option is being shown.
     *
     * @return the index of the shown route, starting at 0
     */
    public int getRouteOptionIndex() {
        return myRouteIndex;
    }

    /**
     * Makes the route at myRouteIndex the last route and shows it with its
     * safety report.
     */
    private void showRouteOption() {
        Route route = new Route(myLastStartId, myLastEndId, myRouteOptions.get(myRouteIndex));
        if (myLastRoute != null && myLastRoute.isSaved() && !routeChanged(myLastRoute, route)) {
            route = route.withId(myLastRoute.getId());     // New Route has the same path as the Last Route so it keeps the same ID
        }
        myLastRoute = route;
        myView.showRoute(route.getPath());
        myView.showSafetyReport(checkSafety(route.getPath()));
        myView.showRouteOptions(myRouteIndex, myRouteOptions.size());
    }

    /**
     * Returns a route's travel time at the speed limits, with no weather or
     * traffic.
     *
     * @param theRoute the route
     * @return the normal travel time, in hours
     */
    public double getNormalTime(final List<Road> theRoute) {
        return myPlanner.getNormalTime(theRoute);
    }

    /**
     * Returns a route's travel time under the current weather and traffic.
     *
     * @param theRoute the route
     * @return the simulated travel time, in hours
     */
    public double getSimulatedTime(final List<Road> theRoute) {
        return myPlanner.getSimulatedTime(theRoute);
    }

    // ------------------------------------------------------------------
    // Saving routes (database)
    // ------------------------------------------------------------------

    /**
     * Creates the database tables if they do not exist yet. Saving only works
     * after this returns true.
     *
     * @return true if the database is ready, false if there is no database
     *         or it cannot be used (see {@link #getDatabaseProblem()})
     */
    public boolean initializeDatabase() {
        myDatabaseReady = false;
        if (myDatabase == null) {
            myDatabaseProblem = "No database was set up.";
            return false;
        }
        try {
            myDatabase.createTables();
            myDatabaseReady = true;
            myDatabaseProblem = null;
        } catch (final SQLException ex) {
            myDatabaseProblem = "The database cannot be used (" + ex.getMessage() + ").";
        }
        return myDatabaseReady;
    }

    /**
     * Returns whether routes can be saved.
     *
     * @return true if the database is ready
     */
    public boolean hasDatabase() {
        return myDatabaseReady;
    }

    /**
     * Returns why the database cannot be used.
     *
     * @return a description of the problem, or null if the database is ready
     */
    public String getDatabaseProblem() {
        return myDatabaseProblem;
    }

    /**
     * Saves a route to the database together with one simulation run under the
     * current conditions (weather, average traffic, safety score, normal and
     * simulated travel times) and every hazard found on it. A route or run
     * that is already in the database with exactly the same values is not
     * saved again.
     *
     * @param theRoute the route to save
     * @return the saved route's database ID
     * @throws IllegalStateException if the database is not ready
     * @throws IllegalArgumentException if theRoute is empty
     * @throws NullPointerException if theRoute is null
     * @throws SQLException if the route cannot be saved
     */
    public int saveRoute(final List<Road> theRoute) throws SQLException {
        return saveRouteAndRun(theRoute).routeId();
    }

    /**
     * Saves a route and one simulation run, the same way as {@link #saveRoute(List)}.
     *
     * @param theRoute the route to save
     * @return the saved route and run IDs and what happened to each
     * @throws IllegalStateException if the database is not ready
     * @throws IllegalArgumentException if theRoute is empty
     * @throws NullPointerException if theRoute is null
     * @throws SQLException if the route or run cannot be saved
     */
    public SaveOutcome saveRouteAndRun(final List<Road> theRoute) throws SQLException {
        requireDatabase();
        Objects.requireNonNull(theRoute, "route must not be null");
        if (theRoute.isEmpty()) {
            throw new IllegalArgumentException("There is no route to save.");
        }
        final Route route = new Route(theRoute.get(0).getStart(),
                theRoute.get(theRoute.size() - 1).getEnd(), theRoute);
        if (myLastRoute == null || routeChanged(myLastRoute, route)) {
            myLastRoute = route;
        }
        final SaveResult routeResult = storeRoute();
        myLastSimulationRun = new SimulationRun(myLastRoute,
                mySimulator.averageTrafficIntensity(myLastRoute), mySimulator.getWeather(),
                mySafetyChecker.hazardCounts(myLastRoute), mySafetyChecker.getRouteConditions(),
                mySafetyChecker.calculateSafetyRating(theRoute),
                getNormalTime(theRoute), getSimulatedTime(theRoute));
        final SaveResult runResult = storeSimulationRun();
        return new SaveOutcome(myLastRoute.getId(), myLastSimulationRun.getId(),
                routeResult, runResult);
    }

    /**
     * Handles File &gt; Save Route: saves the route currently shown and
     * reports the result in the view.
     */
    public void handleSaveRoute() {
        if (!myDatabaseReady) {
            myView.showError("Routes cannot be saved. " + myDatabaseProblem);
            return;
        }
        if (myLastRoute == null) {
            myView.showError("Plan a route before saving it.");
            return;
        }
        try {
            myView.showMessage(saveMessage(saveRouteAndRun(myLastRoute.getPath())));
        } catch (final SQLException ex) {
            myView.showError("Could not save the route: " + ex.getMessage()
                    + ". If the database file was made by an older version of the "
                    + "program, delete it and restart.");
        }
    }

    /**
     * Returns the message shown after File &gt; Save Route.
     *
     * @param theOutcome what happened when the route and run were saved
     * @return the message to show
     */
    private String saveMessage(final SaveOutcome theOutcome) {
        final String details = " (" + myLastRoute.getStart() + " -> " + myLastRoute.getEnd()
                + ", weather " + getWeather() + ").";
        if (theOutcome.routeResult() == SaveResult.SAVED) {
            return "Route saved as #" + theOutcome.routeId()
                    + " with run #" + theOutcome.runId() + details;
        }
        if (theOutcome.runResult() == SaveResult.NO_CHANGES) {
            return "Already saved as route #" + theOutcome.routeId()
                    + ", run #" + theOutcome.runId() + details;
        }
        return "Run #" + theOutcome.runId() + " saved to route #" + theOutcome.routeId() + details;
        // Saved Route adds a new SimulationRun, to reflect updated simulation conditions.
    }

    /**
     * Checks that the database is ready.
     *
     * @throws IllegalStateException if it is not
     */
    private void requireDatabase() {
        if (!myDatabaseReady) {
            throw new IllegalStateException("The database is not ready: " + myDatabaseProblem);
        }
    }

    /** What happened when the controller was asked to save an object. */
    public enum SaveResult {
        /** The object was new and was inserted into the database. */
        SAVED,
        /** The object was already saved, had changes, and was updated. */
        UPDATED,
        /** The object was already saved and matched the database, so nothing was written. */
        NO_CHANGES
    }

    /**
     * What happened when a route and its simulation run were saved.
     *
     * @param routeId the saved route's ID
     * @param runId the saved run's ID
     * @param routeResult what happened to the route
     * @param runResult what happened to the run
     */
    public record SaveOutcome(int routeId, int runId, SaveResult routeResult,
                              SaveResult runResult) { }

    /**
     * Sets the route currently shown to the user, for example after a saved
     * route is loaded, so it can be saved again or exported.
     *
     * @param theRoute the route now shown
     * @throws NullPointerException if theRoute is null
     */
    public void setLastRoute(final Route theRoute) {
        myLastRoute = Objects.requireNonNull(theRoute, "route must not be null");
    }

    /**
     * Returns the last route shown to the user.
     *
     * @return the last route, or null if no route is shown
     */
    public Route getLastRoute() {
        return myLastRoute;
    }

    /**
     * Sets the simulation run that matches the route currently shown, for
     * example after a saved run is loaded.
     *
     * @param theRun the simulation run now shown
     * @throws NullPointerException if theRun is null
     */
    public void setLastSimulationRun(final SimulationRun theRun) {
        myLastSimulationRun = Objects.requireNonNull(theRun, "simulation run must not be null");
    }

    /**
     * Returns the simulation run that matches the route currently shown.
     *
     * @return the last simulation run, or null if there is none
     */
    public SimulationRun getLastSimulationRun() {
        return myLastSimulationRun;
    }

    /**
     * Saves the last planned route. If the database already has a route with
     * the same start, end, path and distance, that route's ID is used and
     * nothing is written.
     *
     * @return whether the route was saved or was already saved
     * @throws IllegalStateException if there is no route to save
     * @throws SQLException if the database cannot be read or written
     */
    public SaveResult storeRoute() throws SQLException {
        if (myLastRoute == null) {
            throw new IllegalStateException("Create a route before attempting to save.");
        }
        requireDatabase();
        final Route route = myLastRoute;
        if (route.isSaved()) {
            final Route stored = myDatabase.loadRoute(route.getId(), myMap);
            if (!routeChanged(stored, route)) {
                return SaveResult.NO_CHANGES;
            }
        }
        final int matchingId = myDatabase.findMatchingRoute(route.getStart(), route.getEnd(),
                route.getPathString(), route.getDistance());
        if (matchingId != Route.UNSAVED_ID) {
            myLastRoute = route.withId(matchingId);
            return SaveResult.NO_CHANGES;
        }
        final int routeId = myDatabase.saveRoute(route.getStart(), route.getEnd(),
                route.getPathString(), route.getDistance());
        myLastRoute = route.withId(routeId);
        return SaveResult.SAVED;
    }

    /**
     * Saves the last simulation run and its RouteConditions. A new run is inserted
     * unless the route already has an identical saved run, in which case that
     * run's ID is used and nothing is written. A saved run is updated only if it
     * or its RouteConditions differ from the database copy. The run and its
     * RouteConditions are always written together in one transaction, and the
     * run keeps the hazards it was created with. The run's route must be saved first.
     * This method does not touch the view, so it can be unit tested.
     *
     * @return whether the run was saved, updated or unchanged
     * @throws IllegalStateException if there is no run to save, or its route
     *                               has not been saved
     * @throws SQLException if the database cannot be read or written
     */
    public SaveResult storeSimulationRun() throws SQLException {
        if (myLastSimulationRun == null) {
            throw new IllegalStateException(
                    "Run a simulation before attempting to save it.");
        }
        requireDatabase();
        final SimulationRun run = myLastSimulationRun;
        final Route savedRoute = findSavedRoute(run.getRoute());

        if (!run.isSaved()) {
            final SimulationRun matchingRun = findMatchingSavedRun(run, savedRoute);
            if (matchingRun != null) {
                myLastSimulationRun = matchingRun;
                return SaveResult.NO_CHANGES;
            }
            myLastSimulationRun = myDatabase.saveSimulationRun(run, savedRoute);
            return SaveResult.SAVED;
        }

        final SimulationRun stored = myDatabase.loadSimulationRun(run.getId(), myMap);
        final boolean runChanged = simulationRunChanged(stored, run, savedRoute.getId());
        final boolean conditionsChanged = routeConditionsChanged(stored.getRouteConditions(), run.getRouteConditions());
        if (!runChanged && !conditionsChanged) {
            return SaveResult.NO_CHANGES;
        }
        myLastSimulationRun = myDatabase.updateSimulationRun(run, savedRoute);
        return SaveResult.UPDATED;
    }

    /**
     * Looks for a saved run of the route that is identical to the given run,
     * including its RouteConditions.
     *
     * @param theRun the unsaved run to look for
     * @param theSavedRoute the saved route the run belongs to
     * @return a copy of theRun with the matching run's ID, or null if there is no match
     * @throws SQLException if the database cannot be read
     */
    private SimulationRun findMatchingSavedRun(final SimulationRun theRun,
                                               final Route theSavedRoute) throws SQLException {
        for (final int simId : myDatabase.findMatchingSimulationRunIds(theRun, theSavedRoute)) {
            final List<RouteCondition> stored = myDatabase.loadRouteConditionssForSimulationRun(simId);
            if (!routeConditionsChanged(stored, theRun.getRouteConditions())) {
                return theRun.withSavedData(simId, theSavedRoute, theRun.getHazards(), stored);
            }
        }
        return null;
    }

    /**
     * Returns a short summary of every saved route, used to fill the Load
     * Route window.
     *
     * @return one summary per saved route
     * @throws SQLException if the saved routes cannot be read
     */
    public List<RouteSummary> getRouteSummaries() throws SQLException {
        return myDatabase.getRouteSummaries();
    }

    /**
     * Returns a short summary of every saved simulation run of one route,
     * shown when the route is opened in the Load Route window.
     *
     * @param theRouteId the database ID of the saved route
     * @return one summary per simulation run of that route
     * @throws SQLException if the runs cannot be read
     */
    public List<RunSummary> getRunSummaries(final int theRouteId) throws SQLException {
        return myDatabase.getRunSummaries(theRouteId);
    }

    /**
     * Loads a saved simulation run and makes it the current run. The map is
     * set back to the run's weather and conditions, and the run's route
     * becomes the current route. This method does not touch the view, so it
     * can be unit tested.
     *
     * @param theSimId the ID of the run to load
     * @return the loaded run
     * @throws IllegalStateException if the database is not ready
     * @throws IllegalArgumentException if a saved condition is on an
     *                                  intersection or road that is not on the
     *                                  map; the map is left unchanged
     * @throws SQLException if the run cannot be loaded
     */
    public SimulationRun loadRun(final int theSimId) throws SQLException {
        requireDatabase();
        final SimulationRun run = myDatabase.loadSimulationRun(theSimId, myMap);
        restoreConditions(run);
        myLastRoute = run.getRoute();
        myLastStartId = myLastRoute.getStart();
        myLastEndId = myLastRoute.getEnd();
        myRouteOptions = new ArrayList<>(List.of(myLastRoute.getPath()));
        myRouteIndex = 0;
        myLastSimulationRun = run;
        return run;
    }

    /**
     * Handles loading a saved simulation run picked in the Load Route dialog:
     * restores its weather and conditions, then shows its route, safety
     * report and a message.
     *
     * @param theSimId the ID of the run to load
     */
    public void handleLoadRun(final int theSimId) {
        if (!myDatabaseReady) {
            myView.showError("Saved runs cannot be loaded. " + myDatabaseProblem);
            return;
        }
        try {
            final SimulationRun run = loadRun(theSimId);
            final List<Road> path = run.getRoute().getPath();
            myView.showWeather(run.getWeather());
            myView.refreshMap();
            myView.showMessage("Loaded run #" + theSimId + " (" + run.getRoute().getStart()
                    + " -> " + run.getRoute().getEnd() + ", weather " + run.getWeather() + ").");
            myView.showRoute(path);
            myView.showSafetyReport(checkSafety(path));
            myView.showRouteOptions(0, 1);
        } catch (final SQLException | IllegalArgumentException ex) {
            myView.showError("Could not load run #" + theSimId + ": " + ex.getMessage());
        }
    }

    /**
     * Sets the map back to a saved run's weather and conditions. Every other
     * condition is cleared first. Every condition's location is checked
     * before anything changes.
     *
     * @param theRun the run whose weather and conditions to restore
     * @throws IllegalArgumentException if a condition is on an intersection or
     *                                  road that is not on the map
     */
    private void restoreConditions(final SimulationRun theRun) {
        for (final RouteCondition condition : theRun.getRouteConditions()) {
            if (condition.getType() == RouteCondition.ConditionType.BLOCKED_INTERSECTION) {
                requireIntersection(condition.getLocationId());
            } else {
                requireRoad(Integer.parseInt(condition.getLocationId()));
            }
        }
        clearConditions();
        mySimulator.setWeather(theRun.getWeather());
        for (final RouteCondition condition : theRun.getRouteConditions()) {
            if (condition.getType() == RouteCondition.ConditionType.BLOCKED_INTERSECTION) {
                mySimulator.blockIntersection(requireIntersection(condition.getLocationId()));
            } else if (condition.getType() == RouteCondition.ConditionType.BLOCKED_ROAD) {
                mySimulator.blockRoad(requireRoad(Integer.parseInt(condition.getLocationId())));
            } else if (condition.getType().getObstacleType() != null) {
                mySimulator.addRoadObstacle(new RoadObstacle(
                        requireRoad(Integer.parseInt(condition.getLocationId())),
                        condition.getType().getObstacleType()));
            } else {
                applyTrafficDelay(requireRoad(Integer.parseInt(condition.getLocationId())),
                        condition.getDelay());
            }
        }
    }

    /**
     * Handles deleting a saved route from the Load Route dialog. Its
     * simulation runs and their conditions are deleted with it.
     *
     * @param theRouteId the ID of the route to delete
     * @return true if the route was deleted, false if it could not be
     */
    public boolean handleDeleteRoute(final int theRouteId) {
        if (!myDatabaseReady) {
            myView.showError("Saved routes cannot be deleted. " + myDatabaseProblem);
            return false;
        }
        try {
            myDatabase.deleteRoute(theRouteId);
            forgetDeletedRoute(theRouteId);
            myView.showMessage("Deleted saved route #" + theRouteId + ".");
            return true;
        } catch (final SQLException ex) {
            myView.showError("Could not delete route #" + theRouteId + ": " + ex.getMessage());
            return false;
        }
    }

    /**
     * Handles deleting a saved simulation run from the Load Route dialog.
     * If it was the route's last run, the route is deleted too.
     *
     * @param theSimId the ID of the run to delete
     * @param theRouteId the ID of the route the run belongs to
     * @return true if the run was deleted, false if it could not be
     */
    public boolean handleDeleteRun(final int theSimId, final int theRouteId) {
        if (!myDatabaseReady) {
            myView.showError("Saved runs cannot be deleted. " + myDatabaseProblem);
            return false;
        }
        try {
            myDatabase.deleteSimulationRun(theSimId);
            if (myLastSimulationRun != null && myLastSimulationRun.getId() == theSimId) {
                myLastSimulationRun = null;
            }
            if (myDatabase.getRunSummaries(theRouteId).isEmpty()) {
                myDatabase.deleteRoute(theRouteId);
                forgetDeletedRoute(theRouteId);
            }
            myView.showMessage("Deleted saved run #" + theSimId + ".");
            return true;
        } catch (final SQLException ex) {
            myView.showError("Could not delete run #" + theSimId + ": " + ex.getMessage());
            return false;
        }
    }

    /**
     * Forgets the database IDs of the last route and run if that route was
     * just deleted, so saving again adds a new route instead of looking for
     * one that no longer exists.
     *
     * @param theRouteId the ID of the deleted route
     */
    private void forgetDeletedRoute(final int theRouteId) {
        if (myLastRoute != null && myLastRoute.getId() == theRouteId) {
            myLastRoute = new Route(myLastRoute.getStart(), myLastRoute.getEnd(),
                    myLastRoute.getPath());
        }
        if (myLastSimulationRun != null
                && myLastSimulationRun.getRoute().getId() == theRouteId) {
            myLastSimulationRun = null;
        }
    }



    /**
     * Returns the saved version of a simulation run's route. The run may hold
     * an unsaved copy of a route that has since been saved: the route was
     * planned, the run was created, and then the route was saved, which gave
     * {@link #myLastRoute} an ID but left the run's copy without one. In that
     * case the saved last route is used if it matches the run's route.
     *
     * @param theRoute the route held by the simulation run
     * @return a saved route with the same data as theRoute
     * @throws IllegalStateException if no saved route matches theRoute
     */
    private Route findSavedRoute(final Route theRoute) {
        if (theRoute.isSaved()) {
            return theRoute;
        }
        if (myLastRoute != null && myLastRoute.isSaved() && !routeChanged(myLastRoute, theRoute)) {
            return myLastRoute;
        }
        throw new IllegalStateException(
                "Save the route before saving its simulation run.");
    }

    /**
     * Returns whether a route differs from its saved copy in its start, end,
     * path or distance.
     *
     * @param theStored the route as saved in the database
     * @param theCurrent the route as it is now
     * @return true if any saved value differs
     */
    private static boolean routeChanged(final Route theStored, final Route theCurrent) {
        return !theStored.getStart().equals(theCurrent.getStart())
                || !theStored.getEnd().equals(theCurrent.getEnd())
                || !theStored.getPathString().equals(theCurrent.getPathString())
                || Double.compare(theStored.getDistance(), theCurrent.getDistance()) != 0;
    }

    /**
     * Returns whether two routes use different roads.
     *
     * @param theStored the route as saved in the database
     * @param theCurrent the route as it is now
     * @return true if the roads of the two routes differ
     */
    private static boolean pathChanged(final Route theStored, final Route theCurrent) {
        return !theStored.getPath().equals(theCurrent.getPath());
    }

    /**
     * Returns whether a simulation run differs from its database copy. Hazards
     * are compared by type only, because a loaded run has a count of 1 for
     * each type.
     *
     * @param theStored the run as loaded from the database
     * @param theCurrent the run as it is now
     * @param theRouteId the ID of the saved route the run belongs to
     * @return true if any saved value differs
     */
    private static boolean simulationRunChanged(final SimulationRun theStored,
                                                final SimulationRun theCurrent,
                                                final int theRouteId) {
        return theStored.getRoute().getId() != theRouteId
                || Double.compare(theStored.getAverageTraffic(), theCurrent.getAverageTraffic()) != 0
                || theStored.getWeather() != theCurrent.getWeather()
                || theStored.getSafetyRating() != theCurrent.getSafetyRating()
                || Double.compare(theStored.getNormalTime(), theCurrent.getNormalTime()) != 0
                || Double.compare(theStored.getSimulatedTime(), theCurrent.getSimulatedTime()) != 0
                || !theStored.getHazards().keySet().equals(theCurrent.getHazards().keySet());
    }

    /**
     * Returns whether a list of route conditions (obstacles and traffic)
     * differs from its saved copy, comparing them in order.
     *
     * @param theStored the conditions as saved in the database
     * @param theCurrent the conditions as they are now
     * @return true if the lists have different sizes or any condition differs
     * @throws NullPointerException if either list is null
     */
    private static boolean routeConditionsChanged(final List<RouteCondition> theStored, final List<RouteCondition> theCurrent) {
        Objects.requireNonNull(theStored, "PlannerController: The stored RouteCondition conditions cannot be null.");
        Objects.requireNonNull(theCurrent, "PlannerController: The current RouteCondition conditions cannot be null.");
        if  (theStored.size() != theCurrent.size()) {
            return true;
        }
        for (int i  = 0; i < theStored.size(); i++) {
            if (routeConditionsChanged(theStored.get(i), theCurrent.get(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns whether one route condition differs from its saved copy in its
     * location, type or delay.
     *
     * @param theStored the condition as saved in the database
     * @param theCurrent the condition as it is now
     * @return true if any saved value differs
     */
    private static boolean routeConditionsChanged(final RouteCondition theStored, final RouteCondition theCurrent) {
        return !theStored.getLocationId().equals(theCurrent.getLocationId())
                || !theStored.getType().equals(theCurrent.getType())
                || Double.compare(theStored.getDelay(), theCurrent.getDelay()) != 0;
    }


    // ------------------------------------------------------------------
    // Exporting route plans (CSV)
    // ------------------------------------------------------------------

    /**
     * Builds a route plan with its hazard analysis as CSV (comma-separated)
     * text that a spreadsheet program can open. The plan has three parts:
     * a summary (start, end, weather, distance, normal and simulated time,
     * safety score and rating), one row per road of the route, and the list
     * of hazards with a safer alternative route if there is one.
     * This method does not touch the view, so it can be unit tested.
     *
     * @param theRoute the route to export
     * @return the route plan as CSV text
     * @throws NullPointerException if theRoute is null
     * @throws IllegalArgumentException if theRoute has no roads
     */
    public String buildRoutePlanCsv(final List<Road> theRoute) {
        Objects.requireNonNull(theRoute, "route must not be null");
        if (theRoute.isEmpty()) {
            throw new IllegalArgumentException("There is no route to export.");
        }
        final SafetyReport report = checkSafety(theRoute);
        final String start = theRoute.get(0).getStart();
        final String end = theRoute.get(theRoute.size() - 1).getEnd();
        double distance = 0;
        for (final Road road : theRoute) {
            distance += road.getDistance();
        }

        final StringBuilder csv = new StringBuilder();
        csvRow(csv, "Route Plan");
        csvRow(csv, "Start", start);
        csvRow(csv, "End", end);
        csvRow(csv, "Weather", String.valueOf(getWeather()));
        csvRow(csv, "Total distance (mi)", format(distance));
        csvRow(csv, "Normal time (min)", format(getNormalTime(theRoute) * MINUTES_PER_HOUR));
        csvRow(csv, "Simulated time (min)",
                format(getSimulatedTime(theRoute) * MINUTES_PER_HOUR));
        csvRow(csv, "Safety score", String.valueOf(report.getScore()));
        csvRow(csv, "Safety rating", String.valueOf(report.getRating()));
        csv.append(System.lineSeparator());

        csvRow(csv, "Step", "From", "To", "Distance (mi)", "Speed limit (mph)",
                "Traffic delay (min)", "Travel time (min)", "Blocked", "Hazard");
        int step = 1;
        for (final Road road : theRoute) {
            csvRow(csv, String.valueOf(step++), road.getStart(), road.getEnd(),
                    format(road.getDistance()), format(road.getSpeedLimit()),
                    format(road.getTrafficDelay()),
                    format(getAdjustedTravelTime(road) * MINUTES_PER_HOUR),
                    road.isBlocked() ? "Yes" : "No",
                    report.getHazardRoadIds().contains(road.getId()) ? "Yes" : "No");
        }
        csv.append(System.lineSeparator());

        csvRow(csv, "Hazards");
        if (report.hasHazards()) {
            for (final String warning : report.getWarnings()) {
                csvRow(csv, warning);
            }
        } else {
            csvRow(csv, "No hazards found on this route");
        }
        if (report.hasAlternative()) {
            final StringBuilder path = new StringBuilder(report.getAlternative().get(0).getStart());
            for (final Road road : report.getAlternative()) {
                path.append(" -> ").append(road.getEnd());
            }
            csvRow(csv, "Safer alternative", path.toString(),
                    "Score " + report.getAlternativeScore());
        }
        return csv.toString();
    }

    /**
     * Writes a route plan with its hazard analysis to a CSV file.
     *
     * @param theRoute the route to export
     * @param theFile the file to write; it is replaced if it already exists
     * @throws NullPointerException if theRoute or theFile is null
     * @throws IllegalArgumentException if theRoute has no roads
     * @throws IOException if the file cannot be written
     */
    public void exportRoutePlan(final List<Road> theRoute, final Path theFile)
            throws IOException {
        Objects.requireNonNull(theFile, "file must not be null");
        Files.writeString(theFile, buildRoutePlanCsv(theRoute), StandardCharsets.UTF_8);
    }

    /**
     * Handles File &gt; Export Route Plan: writes the route currently shown to
     * the given file and reports the result in the view.
     *
     * @param theFile the file chosen by the user
     */
    public void handleExportRoute(final Path theFile) {
        if (myLastRoute == null || myLastRoute.getPath().isEmpty()) {
            myView.showError("Plan or load a route before exporting it.");
            return;
        }
        try {
            exportRoutePlan(myLastRoute.getPath(), theFile);
            myView.showMessage("Route plan exported to " + theFile.toAbsolutePath());
        } catch (final IOException ex) {
            myView.showError("Could not export the route plan: " + ex.getMessage());
        }
    }

    /**
     * Escapes one CSV value. Values that contain a comma, a quote or a line
     * break are put in quotes, and quotes inside them are doubled.
     *
     * @param theValue the value
     * @return the value, safe to put in a CSV file
     */
    static String csvEscape(final String theValue) {
        if (theValue.contains(",") || theValue.contains("\"")
                || theValue.contains("\n") || theValue.contains("\r")) {
            return "\"" + theValue.replace("\"", "\"\"") + "\"";
        }
        return theValue;
    }

    /**
     * Adds one CSV row (values separated by commas, then a line break).
     *
     * @param theCsv the text to add the row to
     * @param theValues the values of the row
     */
    private static void csvRow(final StringBuilder theCsv, final String... theValues) {
        for (int i = 0; i < theValues.length; i++) {
            if (i > 0) {
                theCsv.append(',');
            }
            theCsv.append(csvEscape(theValues[i]));
        }
        theCsv.append(System.lineSeparator());
    }

    /**
     * Formats a number with one decimal place, always with a dot, so the CSV
     * reads the same on every computer.
     *
     * @param theNumber the number
     * @return the formatted number, for example "2.5"
     */
    private static String format(final double theNumber) {
        return String.format(java.util.Locale.US, "%.1f", theNumber);
    }

    // ------------------------------------------------------------------
    // Safety checking
    // ------------------------------------------------------------------

    /**
     * Checks a route for hazards using the {@link SafetyChecker}. The score
     * and rating come from the SafetyChecker. Because a {@link Hazard} only
     * stores its type, the locations of the hazards are found with the
     * SafetyChecker's helper methods so the view can mark them on the map.
     * If the route has hazards, the planner's alternative routes are checked
     * too, and the safest one with a higher score is suggested.
     * This method does not touch the view, so it can be unit tested.
     *
     * @param theRoute the route to check
     * @return a report of the route's hazards, score and rating
     * @throws NullPointerException if theRoute is null
     */
    public SafetyReport checkSafety(final List<Road> theRoute) {
        Objects.requireNonNull(theRoute, "route must not be null");
        final List<String> warnings = new ArrayList<>();
        final Set<String> hazardIntersections = new LinkedHashSet<>();
        final Set<Integer> hazardRoads = new LinkedHashSet<>();

        final List<Intersection> stops = mySafetyChecker.findRouteIntersections(theRoute);

        for (final Intersection blocked : mySafetyChecker.findBlockedIntersections(stops)) {
            warnings.add("Blocked intersection: " + blocked.getId());
            hazardIntersections.add(blocked.getId());
        }
        for (final Road blocked : mySafetyChecker.findBlockedRoads(theRoute)) {
            warnings.add("Blocked road: " + blocked.getStart() + " -> " + blocked.getEnd());
            hazardRoads.add(blocked.getId());
        }
        for (final Intersection turn : mySafetyChecker.findSharpTurns(stops)) {
            warnings.add("Sharp turn at " + turn.getId());
            hazardIntersections.add(turn.getId());
        }

        // Traffic hazards use the same rules as SafetyChecker.findHazards,
        // checked road by road so each one can be marked on the map.
        final boolean rainy = mySimulator.getWeather() == WeatherCondition.RAINY;
        for (final Road road : theRoute) {
            final double intensity = mySimulator.getTrafficIntensity(road);
            final String where = road.getStart() + " -> " + road.getEnd();
            if (rainy && intensity >= RAIN_TRAFFIC) {
                warnings.add("Rain combined with heavy traffic on " + where);
                hazardRoads.add(road.getId());
            } else if (intensity >= HEAVY_TRAFFIC) {
                warnings.add("Heavy traffic on " + where);
                hazardRoads.add(road.getId());
            }
        }

        for (final Hazard hazard : mySafetyChecker.findHazards(theRoute)) {
            if (hazard.getType() == Hazard.HazardType.SNOW) {
                warnings.add("Snowy weather: slower speeds and less traction");
            } else if (hazard.getType() == Hazard.HazardType.RAIN) {
                warnings.add("Rainy weather: wet roads and lower visibility");
            }
        }

        final int score = mySafetyChecker.calculateSafetyRating(theRoute);
        final List<Road> alternative = warnings.isEmpty()
                ? List.of() : findSaferRoute(theRoute, score);

        return new SafetyReport(score, mySafetyChecker.getSafetyRating(theRoute), warnings,
                hazardIntersections, hazardRoads, alternative,
                alternative.isEmpty() ? 0 : mySafetyChecker.calculateSafetyRating(alternative));
    }

    /**
     * Looks for a route between the same start and end with a higher safety
     * score than the given route.
     *
     * @param theRoute the current route
     * @param theScore the current route's safety score
     * @return the safest alternative route with a higher score, or an empty
     *         list if there is none
     */
    private List<Road> findSaferRoute(final List<Road> theRoute, final int theScore) {
        if (theRoute.isEmpty()) {
            return List.of();
        }
        final Intersection start = findIntersection(theRoute.get(0).getStart());
        final Intersection end = findIntersection(theRoute.get(theRoute.size() - 1).getEnd());
        if (start == null || end == null) {
            return List.of();
        }
        List<Road> best = List.of();
        int bestScore = theScore;
        for (final List<Road> candidate
                : myPlanner.findAlternativeRoutes(start, end, ALTERNATIVES_TO_CHECK)) {
            final int candidateScore = mySafetyChecker.calculateSafetyRating(candidate);
            if (!candidate.equals(theRoute) && candidateScore > bestScore) {
                best = candidate;
                bestScore = candidateScore;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------
    // Environment simulation
    // ------------------------------------------------------------------

    /**
     * Changes the weather.
     *
     * @param theWeather the new weather condition
     * @throws NullPointerException if theWeather is null
     */
    public void setWeather(final WeatherCondition theWeather) {
        Objects.requireNonNull(theWeather, "weather must not be null");
        mySimulator.setWeather(theWeather);
        conditionsChanged("Weather set to " + theWeather
                + " (risk factor " + theWeather.getRiskFactor() + ").");
    }

    /**
     * Blocks or unblocks an intersection and moves the selection focus back
     * to the Simulation panel.
     *
     * @param theId the name of the intersection
     * @param theBlocked true to block it, false to unblock it
     * @throws IllegalArgumentException if no intersection has that name
     */
    public void setIntersectionBlocked(final String theId, final boolean theBlocked) {
        final Intersection intersection = findIntersection(theId);
        if (intersection == null) {
            throw new IllegalArgumentException("Unknown intersection: " + theId);
        }
        if (theBlocked) {
            mySimulator.blockIntersection(intersection);
        } else {
            mySimulator.unblockIntersection(intersection);
        }
        myFocus = SelectionFocus.SIMULATION;
        showSelection();
        conditionsChanged("Intersection " + theId
                + (theBlocked ? " blocked." : " unblocked."));
    }

    /**
     * Blocks or unblocks a road.
     *
     * @param theId the ID of the road
     * @param theBlocked true to block it, false to unblock it
     * @throws IllegalArgumentException if no road has that ID
     */
    public void setRoadBlocked(final int theId, final boolean theBlocked) {
        final Road road = requireRoad(theId);
        if (theBlocked) {
            mySimulator.blockRoad(road);
        } else {
            mySimulator.unBlockedRoad(road);
        }
        conditionsChanged("Road " + road.getStart() + " -> " + road.getEnd()
                + (theBlocked ? " blocked." : " unblocked."));
    }

    /**
     * Allows you to add obstacles to a road.
     *
     * @param theRoadId the ID of the road
     * @param theType the type of obstacle
     * @throws IllegalArgumentException if no road has that ID
     * @throws NullPointerException if the obstacle type is null
     */
    public void addRoadObstacle(int theRoadId, RoadObstacle.ObstacleType theType) {
        final Road road = requireRoad(theRoadId);
        final RoadObstacle obstacle = new RoadObstacle(road, theType);
        mySimulator.addRoadObstacle(obstacle);

        conditionsChanged("Added " + theType + " obstacle to road " + road.getStart() + " -> " +
                road.getEnd() + ".");
    }

    /**
     * Removes one  active obstacle from a road.
     *
     * @param theRoadId the ID of the road
     * @param theType the type of obstacle
     * @throws IllegalArgumentException if no road has that ID
     */
    public void removeRoadObstacle(int theRoadId, RoadObstacle.ObstacleType theType) {
        final Road road = requireRoad(theRoadId);
        final List<RoadObstacle> obstacles = mySimulator.getRoadObstacles();

        for (RoadObstacle obstacle : obstacles) {
            if (obstacle.getRoad().equals(road) && obstacle.getObstacleType() == theType
                    && obstacle.isActive()) {
                mySimulator.removeRoadObstacle(obstacle);
                conditionsChanged("Removed " + theType + " obstacle from road "
                        + road.getStart() + " -> " + road.getEnd() + ".");
                return;
            }
        }
        conditionsChanged("No active " + theType + " obstacle found on road "
                + road.getStart() + " -> " + road.getEnd() + ".");
    }

    /**
     * Sets the traffic delay on a road. The delay also sets the road's
     * traffic intensity for the SafetyChecker: 20 minutes or more is the
     * heaviest traffic (1.0), and 10 minutes is 0.5.
     *
     * @param theId the ID of the road
     * @param theMinutes the extra travel time caused by traffic, in minutes
     * @throws IllegalArgumentException if no road has that ID, or if
     *                                  theMinutes is negative or not a number
     */
    public void setTrafficDelay(final int theId, final double theMinutes) {
        if (!Double.isFinite(theMinutes) || theMinutes < 0) {
            throw new IllegalArgumentException(
                    "Traffic delay must be zero or more minutes, was " + theMinutes);
        }
        final Road road = requireRoad(theId);
        applyTrafficDelay(road, theMinutes);
        conditionsChanged(String.format("Traffic on road %s -> %s set to %.0f minute(s).",
                road.getStart(), road.getEnd(), theMinutes));
    }

    /**
     * Resets every condition: clear weather, no traffic, clears active
     * road obstacles and no blocked roads or intersections.
     */
    public void resetConditions() {
        clearConditions();
        conditionsChanged("All conditions reset to normal.");
    }

    /**
     * Sets a road's traffic delay and the matching traffic intensity: 20
     * minutes or more is the heaviest traffic (1.0), and 10 minutes is 0.5.
     *
     * @param theRoad the road
     * @param theMinutes the extra travel time caused by traffic, in minutes
     */
    private void applyTrafficDelay(final Road theRoad, final double theMinutes) {
        mySimulator.changeTraffic(theRoad, theMinutes);
        mySimulator.setTrafficIntensity(theRoad,
                Math.min(1.0, theMinutes / MINUTES_FOR_FULL_TRAFFIC));
    }

    /**
     * Clears every condition without updating the view: clear weather, no
     * traffic, no active road obstacles and no blocked roads or intersections.
     */
    private void clearConditions() {
        mySimulator.setWeather(WeatherCondition.CLEAR);
        for (final Intersection intersection : myMap.getIntersections()) {
            mySimulator.unblockIntersection(intersection);
        }
        for (final RoadObstacle obstacle : mySimulator.getRoadObstacles()) {
            if (obstacle.isActive()) {
                mySimulator.removeRoadObstacle(obstacle);
            }
        }
        for (final Road road : myMap.getRoads()) {
            mySimulator.unBlockedRoad(road);
            mySimulator.changeTraffic(road, 0.0);
            mySimulator.setTrafficIntensity(road, 0.0);
        }
    }

    /**
     * Returns the intersection with the given name.
     *
     * @param theId the intersection name
     * @return the matching intersection
     * @throws IllegalArgumentException if no intersection has that name
     */
    private Intersection requireIntersection(final String theId) {
        final Intersection intersection = findIntersection(theId);
        if (intersection == null) {
            throw new IllegalArgumentException("Unknown intersection: " + theId);
        }
        return intersection;
    }

    /**
     * Returns the road with the given ID.
     *
     * @param theId the road ID
     * @return the matching road
     * @throws IllegalArgumentException if no road has that ID
     */
    private Road requireRoad(final int theId) {
        final Road road = findRoad(theId);
        if (road == null) {
            throw new IllegalArgumentException("Unknown road: " + theId);
        }
        return road;
    }

    /**
     * Updates the view after a condition changes: logs the change, redraws
     * the map and plans the last route again. Does nothing to the view if
     * none has been set, so the simulation methods can be unit tested.
     *
     * @param theMessage a description of the change for the safety log
     */
    private void conditionsChanged(final String theMessage) {
        if (myView == null) {
            return;
        }
        myView.showMessage(theMessage);
        myView.refreshMap();
        if (myLastStartId != null && myLastEndId != null) {
            planRoute(myLastStartId, myLastEndId, true);
        }
    }

    /**
     * The result of checking a route for hazards: a score from 0 to 100,
     * a rating (SAFE, MODERATE or UNSAFE), a readable warning for each
     * hazard, the intersections and roads where hazards were found, and a
     * safer alternative route if one exists.
     * All lists and sets are unmodifiable.
     */
    public static final class SafetyReport {

        /** The safety score from 0 to 100. */
        private final int myScore;

        /** The safety rating. */
        private final SafetyRating myRating;

        /** One readable warning per hazard. */
        private final List<String> myWarnings;

        /** Names of intersections where hazards were found. */
        private final Set<String> myHazardIntersections;

        /** IDs of roads where hazards were found. */
        private final Set<Integer> myHazardRoadIds;

        /** A safer alternative route, or an empty list if there is none. */
        private final List<Road> myAlternative;

        /** The alternative route's safety score, or 0 if there is none. */
        private final int myAlternativeScore;

        /**
         * Creates a safety report.
         *
         * @param theScore the safety score from 0 to 100
         * @param theRating the safety rating
         * @param theWarnings one readable warning per hazard
         * @param theHazardIntersections names of intersections with hazards
         * @param theHazardRoadIds IDs of roads with hazards
         * @param theAlternative a safer route, or an empty list if there is none
         * @param theAlternativeScore the safer route's score, or 0 if there is none
         */
        public SafetyReport(final int theScore, final SafetyRating theRating,
                            final List<String> theWarnings,
                            final Set<String> theHazardIntersections,
                            final Set<Integer> theHazardRoadIds,
                            final List<Road> theAlternative,
                            final int theAlternativeScore) {
            myScore = theScore;
            myRating = theRating;
            myWarnings = List.copyOf(theWarnings);
            myHazardIntersections = Collections.unmodifiableSet(
                    new LinkedHashSet<>(theHazardIntersections));
            myHazardRoadIds = Collections.unmodifiableSet(
                    new LinkedHashSet<>(theHazardRoadIds));
            myAlternative = List.copyOf(theAlternative);
            myAlternativeScore = theAlternativeScore;
        }

        /**
         * Returns a safer alternative route.
         *
         * @return the alternative route, or an empty list if there is none
         */
        public List<Road> getAlternative() {
            return myAlternative;
        }

        /**
         * Returns the alternative route's safety score.
         *
         * @return the score from 0 to 100, or 0 if there is no alternative
         */
        public int getAlternativeScore() {
            return myAlternativeScore;
        }

        /**
         * Returns whether a safer alternative route was found.
         *
         * @return true if there is an alternative route
         */
        public boolean hasAlternative() {
            return !myAlternative.isEmpty();
        }

        /**
         * Returns the safety score.
         *
         * @return the score from 0 to 100
         */
        public int getScore() {
            return myScore;
        }

        /**
         * Returns the safety rating.
         *
         * @return SAFE, MODERATE or UNSAFE
         */
        public SafetyRating getRating() {
            return myRating;
        }

        /**
         * Returns the warnings, one per hazard.
         *
         * @return an unmodifiable list of warnings
         */
        public List<String> getWarnings() {
            return myWarnings;
        }

        /**
         * Returns the names of intersections where hazards were found.
         *
         * @return an unmodifiable set of intersection names
         */
        public Set<String> getHazardIntersections() {
            return myHazardIntersections;
        }

        /**
         * Returns the IDs of roads where hazards were found.
         *
         * @return an unmodifiable set of road IDs
         */
        public Set<Integer> getHazardRoadIds() {
            return myHazardRoadIds;
        }

        /**
         * Returns whether any hazards were found.
         *
         * @return true if there is at least one warning
         */
        public boolean hasHazards() {
            return !myWarnings.isEmpty();
        }
    }
}