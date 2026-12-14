package model;

import java.util.Objects;

/**
 * A condition set on the map during a simulation run: a blocked
 * intersection, a blocked road, a traffic delay on a road, or an
 * obstacle on a road.
 * RouteConditions are saved to the database with their simulation run.
 *
 * @author Felix Kiama
 * @version 6 December 2026
 */
public class RouteCondition {

    /** The ID a RouteCondition or its simulation run has until it is saved to the database. */
    public static final int UNSAVED_ID = -1;

    /** The delay a blocked road or intersection must have. */
    private static final int NO_DELAY_VALUE = 0;

    /**
     * The kinds of route condition, each with the kind of map object it
     * applies to.
     *
     * @author Felix Kiama
     * @version 6 December 2026
     */
    public enum ConditionType {
        /** An intersection is blocked. */
        BLOCKED_INTERSECTION("Intersection"),
        /** A road is blocked. */
        BLOCKED_ROAD("Road"),
        /** A road has a traffic delay. */
        TRAFFIC_DELAY("Road"),
        /** A road has an accident on it. */
        OBSTACLE_ACCIDENT("Road", RoadObstacle.ObstacleType.ACCIDENT),
        /** A road has debris on it. */
        OBSTACLE_DEBRIS("Road", RoadObstacle.ObstacleType.DEBRIS),
        /** A road has construction on it. */
        OBSTACLE_CONSTRUCTION("Road", RoadObstacle.ObstacleType.CONSTRUCTION);

        /** The kind of map object this condition type applies to. */
        private final String myLocationType;

        /** The kind of obstacle this condition type stands for, or null if it is not an obstacle. */
        private final RoadObstacle.ObstacleType myObstacleType;

        /**
         * Creates a condition type for the given kind of map object.
         *
         * @param theLocationType "Road" or "Intersection"
         */
        ConditionType(final String theLocationType) {
            this(theLocationType, null);
        }

        /**
         * Creates a condition type for a kind of road obstacle.
         *
         * @param theLocationType "Road" or "Intersection"
         * @param theObstacleType the kind of obstacle, or null if it is not an obstacle
         */
        ConditionType(final String theLocationType, final RoadObstacle.ObstacleType theObstacleType) {
            myLocationType = theLocationType;
            myObstacleType = theObstacleType;
        }

        /**
         * Returns the kind of obstacle this condition type stands for.
         *
         * @return the obstacle type, or null if this is not an obstacle
         */
        public RoadObstacle.ObstacleType getObstacleType() {
            return myObstacleType;
        }

        /**
         * Returns the condition type for a kind of road obstacle.
         *
         * @param theObstacleType the kind of obstacle
         * @return the matching condition type
         * @throws NullPointerException if theObstacleType is null
         * @throws IllegalArgumentException if no condition type matches theObstacleType
         */
        public static ConditionType forObstacle(final RoadObstacle.ObstacleType theObstacleType) {
            Objects.requireNonNull(theObstacleType, "obstacle type must not be null");
            for (final ConditionType type : values()) {
                if (type.myObstacleType == theObstacleType) {
                    return type;
                }
            }
            throw new IllegalArgumentException("No condition type for " + theObstacleType);
        }

        /**
         * Returns the kind of map object this condition type applies to.
         *
         * @return "Road" or "Intersection"
         */
        public String getLocationKind() {
            return myLocationType;
        }
    }

    /** The ID of this RouteCondition, or UNSAVED_ID if it is not saved. */
    private final int myId;

    /** The ID of the simulation run this RouteCondition belongs to, or UNSAVED_ID. */
    private final int mySimId;

    /** The ID of the Intersection or Road the condition is on. */
    private final String myLocationId;

    /** The type of this condition. */
    private final ConditionType myConditionType;

    /** The traffic delay in minutes, or 0 for a blocked road or intersection. */
    private final double myDelay;

    /**
     * Creates a new RouteCondition that has not been saved to the database yet.
     * Its ID and simulation run ID are {@link #UNSAVED_ID} until it is saved.
     *
     * @param theLocationId the ID of the Intersection or Road the condition is on
     * @param theDelay the traffic delay in minutes, or 0 for a blocked road or intersection
     * @param theType the type of condition
     * @throws NullPointerException if theLocationId or theType is null
     * @throws IllegalArgumentException if theLocationId is blank or theDelay is not
     *                                  valid for theType
     */
    public RouteCondition(final String theLocationId, final double theDelay, final ConditionType theType) {
        this(UNSAVED_ID, UNSAVED_ID, theLocationId, theDelay, theType);
    }

    /**
     * Creates a RouteCondition with the given IDs, location, delay and type.
     *
     * @param theID the ID of this RouteCondition
     * @param theSimId the ID of the simulation run this RouteCondition belongs to
     * @param theLocationId the ID of the Intersection or Road the condition is on
     * @param theDelay the traffic delay in minutes, or 0 for a blocked road or intersection
     * @param theType the type of condition
     * @throws NullPointerException if theType or theLocationId is null
     * @throws IllegalArgumentException if either ID is not UNSAVED_ID or at least 1,
     *                                  theLocationId is blank, a TRAFFIC_DELAY's delay
     *                                  is not a finite number of at least 1, or a
     *                                  blocked road or intersection's delay is not 0
     */
    public RouteCondition(final int theID, final int theSimId, final String theLocationId, final double theDelay, final ConditionType theType) {
        Objects.requireNonNull(theType, "RouteCondition's ConditionType must not be null");
        if (theID != UNSAVED_ID && theID < 1) {
            throw new IllegalArgumentException(
                    "RouteCondition ID must be UNSAVED_ID or at least 1, was " + theID);
        }
        if (theSimId != UNSAVED_ID && theSimId < 1) {
            throw new IllegalArgumentException(
                    "simulation run ID must be UNSAVED_ID or at least 1, was " + theSimId);
        }
        Objects.requireNonNull(theLocationId, "RouteCondition's Location ID must not be null");
        if (theLocationId.isBlank()) {
            throw new IllegalArgumentException(
                    "Location ID must be a valid ID for Intersection or Road Object the ID was: " + theLocationId);
        }
        if (theType == ConditionType.TRAFFIC_DELAY) {
            if (!Double.isFinite(theDelay) || theDelay < 1) {
                throw new IllegalArgumentException(
                        "Delay for TRAFFIC_DELAY must be a finite number of at least 1 minute it was: " + theDelay);
            }
        } else if (theDelay != NO_DELAY_VALUE) {
            throw new IllegalArgumentException("Delay for " + theType + " must be 0 it was: " + theDelay);
        }
        myId = theID;
        mySimId = theSimId;
        myLocationId = theLocationId;
        myDelay = theDelay;
        myConditionType = theType;
    }

    /**
     * Returns a copy of this RouteCondition with the given IDs, for use once it
     * has been saved.
     *
     * @param theId the ID of the RouteCondition
     * @param theSimId the ID of the simulation run it belongs to
     * @return a new RouteCondition with the same location, delay and type
     * @throws IllegalArgumentException if either ID is not UNSAVED_ID or at least 1
     */
    public RouteCondition withIds(final int theId, final int theSimId) {
        return new RouteCondition(theId, theSimId, myLocationId, myDelay, myConditionType);
    }

    /**
     * Returns the ID of this RouteCondition.
     *
     * @return the ID, or UNSAVED_ID if it is not saved
     */
    public int getId() {
        return myId;
    }

    /**
     * Returns the ID of the simulation run this RouteCondition belongs to.
     *
     * @return the run's ID, or UNSAVED_ID
     */
    public int getSimId() {
        return mySimId;
    }

    /**
     * Returns the ID of the Intersection or Road the condition is on.
     *
     * @return the location's ID
     */
    public String getLocationId() {
        return myLocationId;
    }

    /**
     * Returns the type of this condition.
     *
     * @return the condition type
     */
    public ConditionType getType() {
        return myConditionType;
    }

    /**
     * Returns the traffic delay of this condition.
     *
     * @return the delay in minutes, or 0 for a blocked road or intersection
     */
    public double getDelay() {
        return myDelay;
    }

    /**
     * Returns whether this RouteCondition has been saved to the database.
     *
     * @return true if this RouteCondition has an ID
     */
    public boolean isSaved() {
        return myId != UNSAVED_ID;
    }
}
