package model;

import java.util.Objects;

/**
 * A hazard that the {@link SafetyChecker} found on a route, such as a sharp
 * turn or heavy traffic. Each hazard type takes a set number of points off
 * the route's safety rating.
 *
 * @author Felix Kiama
 * @version 6 December 2026
 */
public class Hazard {

    /** The ID a hazard or its simulation run has until it is saved to the database. */
    public static final int UNSAVED_ID = -1;

    /**
     * The kinds of hazard, each with the points it takes off a route's
     * safety rating.
     *
     * @author Felix Kiama
     * @version 6 December 2026
     */
    public enum HazardType {
        /** An intersection on the route is blocked. */
        BLOCKED_INTERSECTION(100),
        /** A road on the route is blocked. */
        BLOCKED_ROAD(100),
        /** The route makes a sharp turn at an intersection. */
        SHARP_TURN(15),
        /** It is raining and a road on the route has traffic. */
        RAIN_AND_TRAFFIC(15),
        /** A road on the route has heavy traffic. */
        HEAVY_TRAFFIC(10),
        /** It is snowing. */
        SNOW(20),
        /** It is raining. */
        RAIN(10);

        /** The points this hazard type takes off a route's safety rating. */
        private final int myPenalty;

        /**
         * Creates a hazard type with the given penalty.
         *
         * @param thePenalty the points it takes off a route's safety rating
         */
        HazardType(final int thePenalty) {
            myPenalty = thePenalty;
        }

        /**
         * Returns the points this hazard type takes off a route's safety rating.
         *
         * @return the penalty
         */
        public int getPenalty() {
            return myPenalty;
        }
    }

    /** The ID of this hazard, or UNSAVED_ID if it is not saved. */
    private final int myId;

    /** The ID of the simulation run this hazard belongs to, or UNSAVED_ID. */
    private final int mySimId;

    /** The type of this hazard. */
    private final HazardType myType;

    /**
     * Creates a hazard that has not been saved to the database yet.
     *
     * @param theType the type of hazard
     * @throws NullPointerException if theType is null
     */
    public Hazard(final HazardType theType) {
        this(UNSAVED_ID, UNSAVED_ID, theType);
    }

    /**
     * Creates a hazard with the given IDs and type.
     *
     * @param theId the ID of this hazard, or UNSAVED_ID
     * @param theSimId the ID of the simulation run it belongs to, or UNSAVED_ID
     * @param theType the type of hazard
     * @throws IllegalArgumentException if either ID is not UNSAVED_ID or at least 1
     * @throws NullPointerException if theType is null
     */
    public Hazard(final int theId, final int theSimId, final HazardType theType) {
        if (theId != UNSAVED_ID && theId < 1) {
            throw new IllegalArgumentException(
                    "hazard ID must be UNSAVED_ID or at least 1, was " + theId);
        }
        if (theSimId != UNSAVED_ID && theSimId < 1) {
            throw new IllegalArgumentException(
                    "simulation run ID must be UNSAVED_ID or at least 1, was " + theSimId);
        }
        myId = theId;
        mySimId = theSimId;
        myType = Objects.requireNonNull(theType, "hazard type must not be null");
    }

    /**
     * Returns the ID of this hazard.
     *
     * @return the ID, or UNSAVED_ID if it is not saved
     */
    public int getId() {
        return myId;
    }

    /**
     * Returns the ID of the simulation run this hazard belongs to.
     *
     * @return the run's ID, or UNSAVED_ID
     */
    public int getSimId() {
        return mySimId;
    }

    /**
     * Returns the type of this hazard.
     *
     * @return the hazard type
     */
    public HazardType getType() {
        return myType;
    }

    /**
     * Returns the points this hazard takes off a route's safety rating.
     *
     * @return the penalty of this hazard's type
     */
    public int getPenalty() {
        return myType.getPenalty();
    }

    /**
     * Returns whether this hazard has been saved to the database.
     *
     * @return true if this hazard has an ID
     */
    public boolean isSaved() {
        return myId != UNSAVED_ID;
    }
}
