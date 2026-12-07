package controller;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;

import javax.swing.SwingUtilities;

import model.EnvironmentSimulator;
import model.Intersection;
import model.MapGraph;
import model.OsmMapLoader;
import model.Road;
import model.RoutePlanner;
import view.PlannerDashboard;

/**
 * Entry point for the Self-Driving Car Route Planner.
 * <p>
 * Loads the city map from the OpenStreetMap file map.osm (falling back to a
 * small sample map if it cannot be read), then connects the three MVC parts:
 * the model (map, route planner, environment simulator and database), the controller
 * ({@link PlannerController}) and the view ({@link PlannerDashboard}).
 * </p>
 *
 * @author Anjana Virani
 * @version 21 November 2026
 */
public final class CarPlannerApp {

    /** The SQLite database file that saved routes are stored in. */
    private static final String DATABASE_URL = "jdbc:sqlite:CarPlanner_Database.db";

    /**
     * The OpenStreetMap file to load, relative to the working directory
     * (the project folder when run from IntelliJ).
     */
    private static final Path MAP_FILE = Path.of("data", "map.osm");

    /** Private constructor so this class cannot be instantiated. */
    private CarPlannerApp() {
        // not used
    }

    /**
     * Starts the application.
     *
     * @param theArgs command-line arguments (not used)
     */
    public static void main(final String[] theArgs) {
        MapGraph loaded;
        String mapProblem = null;
        try {
            loaded = OsmMapLoader.load(MAP_FILE);
        } catch (final IOException ex) {
            loaded = buildSampleMap();
            mapProblem = "Could not load " + MAP_FILE.toAbsolutePath() + " ("
                    + ex.getMessage() + "). Showing the small sample map instead.";
        }
        final MapGraph map = loaded;
        final String mapError = mapProblem;
        final EnvironmentSimulator simulator = new EnvironmentSimulator(map);
        final RoutePlanner planner = new RoutePlanner(map, simulator);
        final PlannerController controller =
                new PlannerController(map, planner, simulator, DATABASE_URL);
        controller.initializeDatabase();

        SwingUtilities.invokeLater(() -> {
            final PlannerDashboard view = new PlannerDashboard(map, controller);
            controller.setView(view);
            view.setVisible(true);
            if (mapError != null) {
                view.logError(mapError);
            }
            if (!controller.hasDatabase()) {
                view.logError("Saving routes is not available. "
                        + controller.getDatabaseProblem());
            }
        });
    }

    /**
     * Builds a small sample city map with 7 intersections (A to G).
     * Distances are in miles and speed limits in mph.
     * Used when map.osm cannot be loaded.
     *
     * @return the sample map
     */
    private static MapGraph buildSampleMap() {
        final MapGraph map = new MapGraph(new ArrayList<>(), new ArrayList<>());

        map.addIntersection(new Intersection("A", 0, 0, false));
        map.addIntersection(new Intersection("B", 200, 0, false));
        map.addIntersection(new Intersection("C", 400, 0, false));
        map.addIntersection(new Intersection("D", 0, 200, false));
        map.addIntersection(new Intersection("E", 200, 200, false));
        map.addIntersection(new Intersection("F", 400, 200, false));
        map.addIntersection(new Intersection("G", 600, 100, false));

        addTwoWayRoad(map, "A", "B", 2.0, 35);
        addTwoWayRoad(map, "B", "C", 2.0, 35);
        addTwoWayRoad(map, "D", "E", 2.0, 25);
        addTwoWayRoad(map, "E", "F", 2.0, 25);
        addTwoWayRoad(map, "A", "D", 2.0, 25);
        addTwoWayRoad(map, "B", "E", 2.0, 25);
        addTwoWayRoad(map, "C", "F", 2.0, 25);
        addTwoWayRoad(map, "C", "G", 1.5, 45);
        addTwoWayRoad(map, "F", "G", 1.5, 45);

        return map;
    }

    /**
     * Adds a road in both directions so cars can travel either way.
     * Each direction is a separate one-way {@link Road} with its own ID.
     * Both intersections must already be on the map.
     *
     * @param theMap the map to add to
     * @param theFrom the name of one end of the road
     * @param theTo the name of the other end of the road
     * @param theDistance length of the road in miles
     * @param theSpeedLimit speed limit in mph
     */
    private static void addTwoWayRoad(final MapGraph theMap, final String theFrom,
                                      final String theTo, final double theDistance,
                                      final double theSpeedLimit) {
        final int id = theMap.getRoads().size();
        theMap.addRoad(new Road(id, theFrom, theTo, theDistance, theSpeedLimit));
        theMap.addRoad(new Road(id + 1, theTo, theFrom, theDistance, theSpeedLimit));
    }
}