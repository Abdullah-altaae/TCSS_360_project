package model;

import java.util.Objects;

public class RouteCondition {

    /** The ID a RouteCondition or its simulation run has until it is saved to the database. */
    public static final int UNSAVED_ID = -1;

    private static final int NO_DELAY_VALUE = 0;

    public enum ConditionType {
        BLOCKED_INTERSECTION("Intersection"),
        BLOCKED_ROAD("Road"),
        TRAFFIC_DELAY("Road");

        private final String myLocationType;

        ConditionType(final String theLocationType) {
            myLocationType = theLocationType;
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

    private final int myId;

    private final int mySimId;

    private final String myLocationId;

    private final ConditionType myConditionType;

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

    public RouteCondition withIds(final int theId, final int theSimId) {
        return new RouteCondition(theId, theSimId, myLocationId, myDelay, myConditionType);
    }

    public int getId() {
        return myId;
    }

    public int getSimId() {
        return mySimId;
    }

    public String getLocationId() {
        return myLocationId;
    }

    public ConditionType getType() {
        return myConditionType;
    }

    public double getDelay() {
        return myDelay;
    }

    public boolean isSaved() {
        return myId != UNSAVED_ID;
    }
}
