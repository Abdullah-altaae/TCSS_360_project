package model;

import java.util.EnumMap;
import java.util.List;
import java.util.Objects;

/**
 * The result of simulating a route under the current conditions: the
 * weather, traffic, hazards, conditions set on the map, safety rating, and
 * the normal and simulated travel times. Runs are saved to the database with
 * their route.
 *
 * @author Felix Kiama
 * @version 6 December 2026
 */
public class SimulationRun {

    /** The ID a simulation run has until it is saved to the database. */
    public static final int UNSAVED_ID = -1;

    /** The ID of this run, or UNSAVED_ID if it is not saved. */
    private final int myId;

    /** The route that was simulated. */
    private final Route myRoute;

    /** The average traffic intensity of the route's roads. */
    private final double myAverageTraffic;

    /** The weather during the run. */
    private final EnvironmentSimulator.WeatherCondition myWeather;

    /** The number of each hazard type found on the route. */
    private final EnumMap<Hazard.HazardType, Integer> myHazards;

    /** The conditions set on the map during the run. */
    private final List<RouteCondition> myRouteConditions;

    /** The safety rating of the route, from 0 to 100. */
    private final int mySafetyRating;

    /** The travel time with normal conditions, in hours. */
    private final double myNormalTime;

    /** The travel time with simulated conditions, in hours. */
    private final double mySimulatedTime;

    /**
     * Creates a new simulation run that has not been saved to the database yet.
     * Its ID is {@link #UNSAVED_ID} until it is saved.
     *
     * @param theRoute the route that was simulated
     * @param theAverageTraffic the average traffic intensity of the route's roads
     * @param theWeather the weather during the run
     * @param theHazards the number of each hazard type found on the route
     * @param theRouteConditions the conditions set on the map during the run
     * @param theSafetyRating the safety rating of the route, from 0 to 100
     * @param theNormalTime the travel time with normal conditions, in hours
     * @param theSimulatedTime the travel time with simulated conditions, in hours
     * @throws NullPointerException if theRoute, theWeather, theHazards or
     *                              theRouteConditions is null
     * @throws IllegalArgumentException if theHazards contains SNOW, BLOCKED_ROAD
     *                                  or BLOCKED_INTERSECTION
     */
    public SimulationRun(final Route theRoute, final double theAverageTraffic,
                         final EnvironmentSimulator.WeatherCondition theWeather,
                         final EnumMap<Hazard.HazardType, Integer> theHazards, final List<RouteCondition> theRouteConditions, final int theSafetyRating,
                         final double theNormalTime, final double theSimulatedTime) {
        this(UNSAVED_ID, theRoute, theAverageTraffic, theWeather, theHazards, theRouteConditions,
                theSafetyRating, theNormalTime, theSimulatedTime);
    }

    /**
     * Creates a simulation run with the given ID. The hazards map is copied.
     *
     * @param theId the ID of this run
     * @param theRoute the route that was simulated
     * @param theAverageTraffic the average traffic intensity of the route's roads
     * @param theWeather the weather during the run
     * @param theHazards the number of each hazard type found on the route
     * @param theRouteConditions the conditions set on the map during the run
     * @param theSafetyRating the safety rating of the route, from 0 to 100
     * @param theNormalTime the travel time with normal conditions, in hours
     * @param theSimulatedTime the travel time with simulated conditions, in hours
     * @throws NullPointerException if theRoute, theWeather, theHazards or
     *                              theRouteConditions is null
     * @throws IllegalArgumentException if theId is not UNSAVED_ID or at least 1, or
     *                                  theHazards contains SNOW, BLOCKED_ROAD or
     *                                  BLOCKED_INTERSECTION
     */
    public SimulationRun(final int theId, final Route theRoute, final double theAverageTraffic,
                         final EnvironmentSimulator.WeatherCondition theWeather,
                         final EnumMap<Hazard.HazardType, Integer> theHazards, final List<RouteCondition> theRouteConditions, final int theSafetyRating,
                         final double theNormalTime, final double theSimulatedTime) {
        if (theId != UNSAVED_ID && theId < 1) {
            throw new IllegalArgumentException(
                    "simulation run ID must be UNSAVED_ID or at least 1, was " + theId);
        }
        Objects.requireNonNull(theHazards, "hazards must not be null");
        containsCorrectHazards(theHazards);
        myId = theId;
        myRoute = Objects.requireNonNull(theRoute, "route must not be null");
        myAverageTraffic = theAverageTraffic;
        myWeather = Objects.requireNonNull(theWeather, "weather must not be null");
        myHazards = new EnumMap<>(theHazards);
        myRouteConditions = List.copyOf(theRouteConditions);
        mySafetyRating = theSafetyRating;
        myNormalTime = theNormalTime;
        mySimulatedTime = theSimulatedTime;
    }

    /**
     * Returns a copy of this run with the given saved ID, route, hazards and
     * conditions, for use once the run has been saved.
     *
     * @param theId the ID the database gave this run
     * @param theRoute the saved route of this run
     * @param theHazards the number of each hazard type found on the route
     * @param theRouteConditions the saved conditions of this run
     * @return a new run with the same traffic, weather, rating and times
     * @throws NullPointerException if theRoute, theHazards or theRouteConditions is null
     * @throws IllegalArgumentException if theId is not UNSAVED_ID or at least 1, or
     *                                  theHazards contains SNOW, BLOCKED_ROAD or
     *                                  BLOCKED_INTERSECTION
     */
    public SimulationRun withSavedData(final int theId, final Route theRoute,
                                       final EnumMap<Hazard.HazardType, Integer> theHazards, final List<RouteCondition> theRouteConditions) {
        return new SimulationRun(theId, theRoute, myAverageTraffic, myWeather, theHazards, theRouteConditions,
                mySafetyRating, myNormalTime, mySimulatedTime);
    }

    /**
     * Returns the ID of this run.
     *
     * @return the ID, or UNSAVED_ID if it is not saved
     */
    public int getId() {
        return myId;
    }

    /**
     * Returns the route that was simulated.
     *
     * @return the route
     */
    public Route getRoute() {
        return myRoute;
    }

    /**
     * Returns the average traffic intensity of the route's roads.
     *
     * @return the average traffic intensity
     */
    public double getAverageTraffic() {
        return myAverageTraffic;
    }

    /**
     * Returns the weather during the run.
     *
     * @return the weather condition
     */
    public EnvironmentSimulator.WeatherCondition getWeather() {
        return myWeather;
    }

    /**
     * Returns the number of each hazard type found on the route. A run loaded
     * from the database has a count of 1 for each type, meaning only that the
     * type was present, until the run is recounted.
     *
     * @return a copy of the hazard counts
     */
    public EnumMap<Hazard.HazardType, Integer> getHazards() {
        return new EnumMap<>(myHazards);
    }

    /**
     * Returns how many hazards of the given type were found on the route.
     *
     * @param theType the hazard type
     * @return the number of hazards of that type, or 0 if there are none
     */
    public int getHazardTypeCount(final Hazard.HazardType theType) {
        return myHazards.getOrDefault(theType, 0);
    }

    /**
     * Returns the conditions set on the map during this run.
     *
     * @return an unmodifiable list of the run's RouteConditions
     */
    public List<RouteCondition> getRouteConditions() {
        return myRouteConditions;
    }

    /**
     * Returns the safety rating of the route.
     *
     * @return the rating, from 0 to 100
     */
    public int getSafetyRating() {
        return mySafetyRating;
    }

    /**
     * Returns the travel time with normal conditions.
     *
     * @return the normal travel time, in hours
     */
    public double getNormalTime() {
        return myNormalTime;
    }

    /**
     * Returns the travel time with simulated conditions.
     *
     * @return the simulated travel time, in hours
     */
    public double getSimulatedTime() {
        return mySimulatedTime;
    }

    /**
     * Returns whether this run has been saved to the database.
     *
     * @return true if this run has an ID
     */
    public boolean isSaved() {
        return myId != UNSAVED_ID;
    }

    /**
     * Checks that the hazards map only holds hazard types that are saved with a run.
     *
     * @param theHazards the hazard counts to check
     * @throws IllegalArgumentException if theHazards contains SNOW, BLOCKED_ROAD
     *                                  or BLOCKED_INTERSECTION
     */
    private void containsCorrectHazards(final EnumMap<Hazard.HazardType, Integer> theHazards) {
        final boolean check = theHazards.containsKey(Hazard.HazardType.SNOW) || theHazards.containsKey(Hazard.HazardType.BLOCKED_INTERSECTION)
                || theHazards.containsKey(Hazard.HazardType.BLOCKED_ROAD);
        if (check) {
            throw new IllegalArgumentException("SimulationRun -> TheHazards EnumMap must only contain the following HazardTypes: [SHARP_TURN, HEAVY_TRAFFIC and RAIN_AND_TRAFFIC]");
        }
    }
}
