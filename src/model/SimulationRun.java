package model;

import java.util.EnumMap;
import java.util.List;
import java.util.Objects;

public class SimulationRun {

    public static final int UNSAVED_ID = -1;

    private final int myId;

    private final Route myRoute;

    private final double myAverageTraffic;

    private final EnvironmentSimulator.WeatherCondition myWeather;

    private final EnumMap<Hazard.HazardType, Integer> myHazards;

    private final List<RouteCondition> myRouteConditions;

    private final int mySafetyRating;

    private final double myNormalTime;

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

    public int getId() {
        return myId;
    }

    public Route getRoute() {
        return myRoute;
    }

    public double getAverageTraffic() {
        return myAverageTraffic;
    }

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

    public int getSafetyRating() {
        return mySafetyRating;
    }

    public double getNormalTime() {
        return myNormalTime;
    }

    public double getSimulatedTime() {
        return mySimulatedTime;
    }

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
