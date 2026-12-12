/*
 * TCSS 360 - Software Development and Quality Assurance Techniques
 * Group Project: Car Route Planner
 */

package model;
import java.sql.*;
import java.util.*;

/**
 * Saves, loads, and deletes generated routes, the simulation runs done on
 * each route, and the RouteConditions found during each run.
 *
 * <p>Each simulation run belongs to one route, and each RouteConditions belongs to
 * one simulation run.</p>
 *
 * <p>The columns of each table match the data stored in the {@link Route},
 * {@link SimulationRun}, and {@link RouteCondition} classes. A route's roads are
 * stored as its path string, and weather conditions and RouteCondition types are
 * stored by their enum names.</p>
 *
 * @author Felix Kiama
 * @version 15 November 2026
 */
public class RouteDatabase {

    /** The connection URL of the database. */
    private final String myUrl;

    /**
     * Creates a database helper for the given database URL.
     *
     * @param theUrl the connection URL of the database
     */
    public RouteDatabase(final String theUrl) {
        myUrl = theUrl;
    }

    /**
     * Creates the routes, simulation_runs, and RouteConditions tables if they do not
     * already exist. Tables that already exist are not changed, so a database
     * file made with an older version of these tables must be deleted first.
     *
     * @throws SQLException if the tables cannot be created
     */
    public void createTables() throws SQLException {
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute(
            """
            CREATE TABLE if not exists routes (
                route_id INTEGER PRIMARY KEY AUTOINCREMENT,
                start_node TEXT NOT NULL,
                end_node TEXT NOT NULL,
                path TEXT NOT NULL,
                distance REAL NOT NULL);
            """);

            stmt.execute(
            """
            CREATE TABLE if not exists simulation_runs (
                sim_id INTEGER  PRIMARY KEY AUTOINCREMENT,
                route_id INTEGER NOT NULL,
                average_traffic REAL NOT NULL,
                weather TEXT NOT NULL,
                safety_rating INTEGER NOT NULL,
                normal_time REAL NOT NULL,
                simulated_time REAL NOT NULL,
                hazard_types TEXT NOT NULL,
                FOREIGN KEY (route_id) REFERENCES routes(route_id) ON DELETE CASCADE);
            """);

            stmt.execute(
            """
            CREATE TABLE if not exists route_conditions (
                condition_id INTEGER PRIMARY KEY AUTOINCREMENT,
                sim_id INTEGER NOT NULL,
                location_id TEXT NOT NULL,
                condition_type TEXT NOT NULL,
                penalty REAL NOT NULL,
                FOREIGN KEY (sim_id) REFERENCES simulation_runs(sim_id) ON DELETE CASCADE);
            """);
        }
    }

    /**
     * Saves a new route.
     *
     * @param theStartNode the name of the starting intersection
     * @param theEndNode the name of the ending intersection
     * @param thePath the path of the route
     * @param theDistance the total distance of the route
     * @return the ID of the saved route
     * @throws SQLException if the route cannot be saved
     */
    public int saveRoute(final String theStartNode, final String theEndNode,
                          final String thePath, final double theDistance) throws SQLException {
        final String sql = "INSERT INTO routes (start_node, end_node, path, distance) VALUES (?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                pstmt.setString(1, theStartNode);
                pstmt.setString(2, theEndNode);
                pstmt.setString(3, thePath);
                pstmt.setDouble(4, theDistance);
                pstmt.executeUpdate();
                try (final ResultSet rs = pstmt.getGeneratedKeys()) {
                    if (rs.next()) {
                        return rs.getInt(1);           // Returns the generated ID for the route if one was produced.
                    }
                }
        }
        throw new SQLException("Insert new route succeeded but no generated id was returned");  //Error sent to controller if no ID is produced.
    }

    /**
     * Saves a new simulation run for a route together with its RouteConditions,
     * in one transaction. If either insert fails, nothing is saved.
     *
     * @param theRun the unsaved simulation run to save
     * @param theRoute the saved route the run belongs to
     * @return a copy of theRun with its new ID, theRoute, and its RouteConditions
     *         with their new IDs
     * @throws NullPointerException if theRun or theRoute is null
     * @throws SQLException if the run or its RouteConditions cannot be saved
     */
    public SimulationRun saveSimulationRun(final SimulationRun theRun, final Route theRoute)
            throws SQLException {
        Objects.requireNonNull(theRun, "simulation run must not be null");
        Objects.requireNonNull(theRoute, "route must not be null");
        final String sql = "INSERT INTO simulation_runs (route_id, average_traffic, weather, safety_rating, normal_time, simulated_time, hazard_types) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                pstmt.setInt(1, theRoute.getId());
                pstmt.setDouble(2, theRun.getAverageTraffic());
                pstmt.setString(3, theRun.getWeather().name());
                pstmt.setInt(4, theRun.getSafetyRating());
                pstmt.setDouble(5, theRun.getNormalTime());
                pstmt.setDouble(6, theRun.getSimulatedTime());
                pstmt.setString(7, hazardTypesToText(theRun.getHazards()));
                pstmt.executeUpdate();
                final int simId;
                try (final ResultSet rs = pstmt.getGeneratedKeys()) {
                    if (!rs.next()) {
                        throw new SQLException("Insert of new simulated run succeeded but no generated id was returned");
                    }
                    simId = rs.getInt(1);
                }
                final List<RouteCondition> conditions =
                        replaceRouteConditions(conn, simId, theRun.getRouteConditions());
                conn.commit();
                return theRun.withSavedData(simId, theRoute, theRun.getHazards(), conditions);
            } catch (final SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    /**
     * Loads a saved route by its ID. The stored path string is turned back
     * into {@link Road} objects by looking up each road ID in the given map.
     *
     * @param theRouteId the ID of the route to load
     * @param theMap the map that holds the route's roads
     * @return the saved route
     * @throws NullPointerException if theMap is null
     * @throws SQLException if no route has that ID, or one of its roads is not
     *                      on the map
     */
    public Route loadRoute(final int theRouteId, final MapGraph theMap) throws SQLException {
        Objects.requireNonNull(theMap, "map must not be null");
        final String sql = "SELECT * FROM routes WHERE route_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, theRouteId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return new Route(theRouteId, rs.getString("start_node"),
                            rs.getString("end_node"), parsePath(rs.getString("path"), theMap));
                }
            }
        }
        throw new SQLException("No saved route has ID " + theRouteId);
    }

    /**
     * Loads a saved simulation run by its ID, together with its route, its
     * hazard types and all of its RouteCondition. Hazard counts are not saved,
     * so each saved hazard type is loaded with a count of 1, meaning only that
     * the type was present, until the run is recounted.
     *
     * @param theSimId the ID of the simulation run to load
     * @param theMap the map that holds the run's route's roads
     * @return the saved simulation run
     * @throws NullPointerException if theMap is null
     * @throws SQLException if no simulation run has that ID, or its route
     *                      cannot be loaded
     */
    public SimulationRun loadSimulationRun(final int theSimId, final MapGraph theMap)
            throws SQLException {
        final String sql = "SELECT * FROM simulation_runs WHERE sim_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, theSimId);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    final Route route = loadRoute(rs.getInt("route_id"), theMap);
                    return new SimulationRun(theSimId, route,
                            rs.getDouble("average_traffic"),
                            EnvironmentSimulator.WeatherCondition.valueOf(rs.getString("weather")),
                            parseHazardTypes(rs.getString("hazard_types")),
                            loadRouteConditionssForSimulationRun(theSimId),
                            rs.getInt("safety_rating"),
                            rs.getDouble("normal_time"),
                            rs.getDouble("simulated_time"));
                }
            }
        }
        throw new SQLException("No saved simulation run has ID " + theSimId);
    }

    /**
     * Loads the saved RouteConditions of a simulation run, in the order they
     * were saved.
     *
     * @param theSimId the ID of the simulation run
     * @return the run's RouteConditions, which is empty if it has none
     * @throws SQLException if the RouteConditions cannot be read
     */
    public List<RouteCondition> loadRouteConditionssForSimulationRun(final int theSimId) throws SQLException {
        final String sql = "SELECT * FROM route_conditions WHERE sim_id = ? ORDER BY condition_id";
        final List<RouteCondition> conditions = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, theSimId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    conditions.add(new RouteCondition(rs.getInt("condition_id"), theSimId,  rs.getString("location_id"),
                            rs.getDouble("penalty"),RouteCondition.ConditionType.valueOf(rs.getString("condition_type"))));
                }
            }
        }
        return conditions;
    }


    /**
     * Updates a saved route's start, end, path and distance.
     *
     * @param theRouteId the ID of the route to update
     * @param theStartNode the name of the starting intersection
     * @param theEndNode the name of the ending intersection
     * @param thePath the path of the route
     * @param theDistance the total distance of the route
     * @throws SQLException if no route has that ID or the route cannot be updated
     */
    public void updateRoute(final int theRouteId, final String theStartNode,
                            final String theEndNode, final String thePath,
                            final double theDistance) throws SQLException {
        final String sql = "UPDATE routes SET start_node = ?, end_node = ?, path = ?, distance = ? WHERE route_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, theStartNode);
            pstmt.setString(2, theEndNode);
            pstmt.setString(3, thePath);
            pstmt.setDouble(4, theDistance);
            pstmt.setInt(5, theRouteId);
            requireOneRowChanged(pstmt.executeUpdate(), "route", theRouteId);
        }
    }

    /**
     * Updates a saved simulation run and replaces all of its RouteConditions with
     * the run's current ones, in one transaction. If either step fails, the run
     * and its old RouteConditions are left as they were.
     *
     * @param theRun the saved simulation run with its new data
     * @param theRoute the saved route the run belongs to
     * @return a copy of theRun with theRoute and its RouteConditions with their
     *         new IDs
     * @throws NullPointerException if theRun or theRoute is null
     * @throws SQLException if no simulation run has theRun's ID, or the run or its
     *                      RouteConditions cannot be written
     */
    public SimulationRun updateSimulationRun(final SimulationRun theRun, final Route theRoute)
            throws SQLException {
        Objects.requireNonNull(theRun, "simulation run must not be null");
        Objects.requireNonNull(theRoute, "route must not be null");
        final String sql = "UPDATE simulation_runs SET route_id = ?, average_traffic = ?, weather = ?, safety_rating = ?, normal_time = ?, simulated_time = ?, hazard_types = ? WHERE sim_id = ?";
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setInt(1, theRoute.getId());
                pstmt.setDouble(2, theRun.getAverageTraffic());
                pstmt.setString(3, theRun.getWeather().name());
                pstmt.setInt(4, theRun.getSafetyRating());
                pstmt.setDouble(5, theRun.getNormalTime());
                pstmt.setDouble(6, theRun.getSimulatedTime());
                pstmt.setString(7, hazardTypesToText(theRun.getHazards()));
                pstmt.setInt(8, theRun.getId());
                requireOneRowChanged(pstmt.executeUpdate(), "simulation run", theRun.getId());
                final List<RouteCondition> conditions =
                        replaceRouteConditions(conn, theRun.getId(), theRun.getRouteConditions());
                conn.commit();
                return theRun.withSavedData(theRun.getId(), theRoute, theRun.getHazards(), conditions);
            } catch (final SQLException | RuntimeException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }


    /**
     * Returns a summary of each saved route that has at least one saved
     * simulation run, ordered by route ID.
     *
     * @return the route summaries
     * @throws SQLException if the routes cannot be read
     */
    public List<RouteSummary> getRouteSummaries() throws SQLException {
        final String sql =
        """
        SELECT r.route_id, r.start_node, r.end_node, r.distance,
               COUNT(s.sim_id) AS run_count
        FROM routes r
        JOIN simulation_runs s ON s.route_id = r.route_id
        GROUP BY r.route_id
        ORDER BY r.route_id
        """;
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            try (ResultSet rs = pstmt.executeQuery()) {
                final List<RouteSummary> summaries = new ArrayList<>();
                while (rs.next()) {
                    summaries.add(new RouteSummary(rs.getInt("route_id"), rs.getString("start_node"), rs.getString("end_node"), rs.getDouble("distance"), rs.getInt("run_count")));
                }
                return summaries;
            }
        }
    }

    /**
     * Returns a summary of each saved simulation run of a route, ordered by
     * run ID.
     *
     * @param routeId the ID of the route
     * @return the run summaries, which is empty if the route has no runs
     * @throws SQLException if the runs cannot be read
     */
    public List<RunSummary> getRunSummaries(final int routeId) throws SQLException {
        final String sql =
        """
        SELECT s.sim_id, s.route_id, s.weather, s.safety_rating,
                s.normal_time, s.simulated_time, s.hazard_types,
                COUNT(c.condition_id) AS condition_count
        FROM simulation_runs s
        LEFT JOIN route_conditions c ON c.sim_id = s.sim_id
        WHERE s.route_id = ?
        GROUP BY s.sim_id
        ORDER BY s.sim_id
        """;
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, routeId);
            try (ResultSet rs = pstmt.executeQuery()) {
                final List<RunSummary> summaries = new ArrayList<>();
                while (rs.next()) {
                    summaries.add(new RunSummary(rs.getInt("sim_id"), rs.getInt("route_id"),
                            EnvironmentSimulator.WeatherCondition.valueOf(rs.getString("weather")),
                            rs.getInt("safety_rating"), rs.getDouble("normal_time"), rs.getDouble("simulated_time"),
                            parseHazardsToDisplay(rs.getString("hazard_types")), rs.getInt("condition_count")));
                }
                return summaries;
            }
        }
    }

    /**
     * Finds a saved route that has the same start, end, path and distance.
     *
     * @param theStartNode the name of the starting intersection
     * @param theEndNode the name of the ending intersection
     * @param thePath the path of the route
     * @param theDistance the total distance of the route
     * @return the ID of the matching route, or {@link Route#UNSAVED_ID} if there is none
     * @throws SQLException if the routes cannot be read
     */
    public int findMatchingRoute(final String theStartNode, final String theEndNode,
                                 final String thePath, final double theDistance)
            throws SQLException {
        final String sql = "SELECT route_id FROM routes WHERE start_node = ? AND end_node = ?"
                + " AND path = ? AND distance = ? ORDER BY route_id LIMIT 1";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, theStartNode);
            pstmt.setString(2, theEndNode);
            pstmt.setString(3, thePath);
            pstmt.setDouble(4, theDistance);
            try (ResultSet rs = pstmt.executeQuery()) {
                return rs.next() ? rs.getInt("route_id") : Route.UNSAVED_ID;
            }
        }
    }

    /**
     * Finds the saved simulation runs of a route that have the same traffic,
     * weather, safety rating, times and hazard types as the given run. Their
     * RouteConditions are not compared here.
     *
     * @param theRun the run to look for
     * @param theRoute the saved route the run belongs to
     * @return the IDs of the matching runs, oldest first, which is empty if there are none
     * @throws NullPointerException if theRun or theRoute is null
     * @throws SQLException if the runs cannot be read
     */
    public List<Integer> findMatchingSimulationRunIds(final SimulationRun theRun,
                                                      final Route theRoute) throws SQLException {
        Objects.requireNonNull(theRun, "simulation run must not be null");
        Objects.requireNonNull(theRoute, "route must not be null");
        final String sql = "SELECT sim_id FROM simulation_runs WHERE route_id = ?"
                + " AND average_traffic = ? AND weather = ? AND safety_rating = ?"
                + " AND normal_time = ? AND simulated_time = ? AND hazard_types = ?"
                + " ORDER BY sim_id";
        final List<Integer> ids = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, theRoute.getId());
            pstmt.setDouble(2, theRun.getAverageTraffic());
            pstmt.setString(3, theRun.getWeather().name());
            pstmt.setInt(4, theRun.getSafetyRating());
            pstmt.setDouble(5, theRun.getNormalTime());
            pstmt.setDouble(6, theRun.getSimulatedTime());
            pstmt.setString(7, hazardTypesToText(theRun.getHazards()));
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    ids.add(rs.getInt("sim_id"));
                }
            }
        }
        return ids;
    }

    /**
     * Replaces all of a simulation run's RouteConditions with the given ones, using
     * the caller's connection so it is part of the caller's transaction.
     *
     * @param theConn the open connection to write with
     * @param theSimId the ID of the simulation run the RouteConditions belong to
     * @param theConditions the RouteConditions the run should have from now on
     * @return the given RouteConditions, in the same order, with their new database
     *         IDs and the simulation run's ID filled in
     * @throws NullPointerException if theConditions is null
     * @throws SQLException if the RouteConditions cannot be replaced, for example
     *                      because no simulation run has that ID
     */
    private List<RouteCondition> replaceRouteConditions(final Connection theConn, final int theSimId,
                                                        final List<RouteCondition> theConditions)
            throws SQLException {
        Objects.requireNonNull(theConditions, "Route Conditions must not be null");
        final String deleteSql = "DELETE FROM route_conditions WHERE sim_id = ?";
        final String insertSql = "INSERT INTO route_conditions (sim_id, location_id, condition_type, penalty) VALUES (?, ?, ?, ?)";
        final List<RouteCondition> saved = new ArrayList<>();
        try (PreparedStatement delete = theConn.prepareStatement(deleteSql);
             PreparedStatement insert = theConn.prepareStatement(insertSql,
                     Statement.RETURN_GENERATED_KEYS)) {
            delete.setInt(1, theSimId);
            delete.executeUpdate();
            for (final RouteCondition condition : theConditions) {
                insert.setInt(1, theSimId);
                insert.setString(2, condition.getLocationId());
                insert.setString(3, condition.getType().name());
                insert.setDouble(4, condition.getDelay());
                insert.executeUpdate();
                try (ResultSet rs = insert.getGeneratedKeys()) {
                    if (!rs.next()) {
                        throw new SQLException(
                                "Insert of RouteCondition succeeded but no generated id was returned");
                    }
                    saved.add(condition.withIds(rs.getInt(1), theSimId));
                }
            }
        }
        return saved;
    }

    /**
     * Deletes a route by its ID.
     *
     * @param theRouteId the ID of the route to delete
     * @throws SQLException if the route cannot be deleted
     */
    public void deleteRoute(final int theRouteId) throws SQLException {
        final String sql = "DELETE FROM routes WHERE route_id = ?";
        try (Connection conn = getConnection();
            PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, theRouteId);
            pstmt.execute ();
        }
    }

    /**
     * Deletes a simulation run by its ID.
     *
     * @param theSimId the ID of the simulation run to delete
     * @throws SQLException if the simulation run cannot be deleted
     */
    public void deleteSimulationRun(final int theSimId) throws SQLException {
        final String sql = "DELETE FROM simulation_runs WHERE sim_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, theSimId);
            pstmt.execute ();
        }
    }

    /**
     * Deletes a RouteCondition by its ID.
     *
     * @param theConditionId the ID of the RouteCondition to delete
     * @throws SQLException if the RouteCondition cannot be deleted
     */
    public void deleteRouteCondition(final int theConditionId) throws SQLException {
        final String sql = "DELETE FROM route_conditions WHERE condition_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, theConditionId);
            pstmt.execute ();
        }
    }



    /**
     * Turns a stored path string such as "1,2,3" back into the roads it names,
     * in travel order.
     *
     * @param thePath the stored path string
     * @param theMap the map to look the road IDs up in
     * @return the roads in travel order, which is empty for an empty path
     * @throws SQLException if the path names a road that is not on the map
     */
    private List<Road> parsePath(final String thePath, final MapGraph theMap)
            throws SQLException {
        final Map<Integer, Road> roadsById = new HashMap<>();
        for (final Road road : theMap.getRoads()) {
            roadsById.put(road.getId(), road);
        }
        final List<Road> path = new ArrayList<>();
        if (thePath.isEmpty()) {
            return path;
        }
        for (final String part : thePath.split(",")) {
            final Road road = roadsById.get(Integer.parseInt(part.trim()));
            if (road == null) {
                throw new SQLException("Saved route uses road " + part
                        + ", which is not on the map");
            }
            path.add(road);
        }
        return path;
    }

    /**
     * Turns a run's hazard counts into the text stored in the hazard_types column:
     * the hazard type names in enum order, separated by commas.
     *
     * @param theHazards the run's hazard counts
     * @return the hazard type names, such as "SHARP_TURN,HEAVY_TRAFFIC", or an
     *         empty string if there are none
     */
    private static String hazardTypesToText(final EnumMap<Hazard.HazardType, Integer> theHazards) {
        final StringJoiner joiner = new StringJoiner(",");
        for (final Hazard.HazardType type : theHazards.keySet()) {
            joiner.add(type.name());
        }
        return joiner.toString();
    }

    /**
     * Turns the text stored in the hazard_types column back into hazard counts.
     * Each saved type gets a count of 1, meaning only that it was present.
     *
     * @param theText the stored hazard type names, separated by commas
     * @return the hazard types with a count of 1 each, which is empty for an
     *         empty string
     * @throws SQLException if the text names an unknown hazard type
     */
        private static EnumMap<Hazard.HazardType, Integer> parseHazardTypes(final String theText)
            throws SQLException {
        final EnumMap<Hazard.HazardType, Integer> hazards = new EnumMap<>(Hazard.HazardType.class);
        if (theText.isEmpty()) {
            return hazards;
        }
        for (final String part : theText.split(",")) {
            try {
                hazards.put(Hazard.HazardType.valueOf(part.trim()), 1);
            } catch (final IllegalArgumentException ex) {
                throw new SQLException("Saved simulation run has unknown hazard type " + part, ex);
            }
        }
        return hazards;
    }

    /**
     * Turns a stored hazard types string such as "SHARP_TURN,HEAVY_TRAFFIC"
     * back into the hazard types it names.
     *
     * @param theText the stored hazard types string
     * @return the hazard types, which is empty for an empty string
     * @throws SQLException if the string names a hazard type that does not exist
     */
    private Set<Hazard.HazardType> parseHazardsToDisplay(final String theText)
            throws SQLException {
        final Set<Hazard.HazardType> types = EnumSet.noneOf(Hazard.HazardType.class);
        if (theText == null || theText.isBlank()) {
            return types;
        }
        for (final String part : theText.split(",")) {
            try {
                types.add(Hazard.HazardType.valueOf(part.trim()));
            } catch (final IllegalArgumentException ex) {
                throw new SQLException("Saved run uses hazard type " + part
                        + ", which does not exist", ex);
            }
        }
        return types;
    }

    /**
     * Checks that an update changed a row, which means the row existed.
     *
     * @param theRowCount the number of rows the update changed
     * @param theName what was updated, used in the error message
     * @param theId the ID that was updated, used in the error message
     * @throws SQLException if theRowCount is 0
     */
    private void requireOneRowChanged(final int theRowCount, final String theName,
                                      final int theId) throws SQLException {
        if (theRowCount == 0) {
            throw new SQLException("No saved " + theName + " has ID " + theId);
        }
    }

    /**
     * Opens a connection to the database with foreign keys turned on.
     *
     * @return an open connection to the database
     * @throws SQLException if the connection cannot be opened
     */
    private Connection getConnection() throws SQLException {
        final Connection conn = DriverManager.getConnection(myUrl);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON");
        }
        return conn;
    }

}
