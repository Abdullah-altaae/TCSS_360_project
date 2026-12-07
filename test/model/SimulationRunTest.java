/*
 * TCSS 360 - Software Development and Quality Assurance Techniques
 * Group Project: Car Route Planner
 */

package model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

import model.EnvironmentSimulator.WeatherCondition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for the SimulationRun class.
 *
 * @author Felix Kiama
 * @version 6 December 2026
 */
class SimulationRunTest {

    /** The route used by each test. */
    private Route myRoute;

    /** Hazard counts with two sharp turns. */
    private EnumMap<Hazard.HazardType, Integer> myHazards;

    /** Route conditions with one traffic delay. */
    private List<RouteCondition> myConditions;

    /** Builds the route, hazards and conditions before each test. */
    @BeforeEach
    void setUp() {
        myRoute = new Route("A", "B", List.of(new Road(0, "A", "B", 1.0, 30)));
        myHazards = new EnumMap<>(Hazard.HazardType.class);
        myHazards.put(Hazard.HazardType.SHARP_TURN, 2);
        myConditions = new ArrayList<>(List.of(
                new RouteCondition("0", 10, RouteCondition.ConditionType.TRAFFIC_DELAY)));
    }

    /** A new run is unsaved and keeps the values it was given. */
    @Test
    void testNewRunIsUnsaved() {
        final SimulationRun run = run(myHazards);
        assertEquals(SimulationRun.UNSAVED_ID, run.getId());
        assertFalse(run.isSaved());
        assertEquals(myRoute, run.getRoute());
        assertEquals(0.5, run.getAverageTraffic(), 1e-9);
        assertEquals(WeatherCondition.RAINY, run.getWeather());
        assertEquals(70, run.getSafetyRating());
        assertEquals(0.1, run.getNormalTime(), 1e-9);
        assertEquals(0.2, run.getSimulatedTime(), 1e-9);
        assertEquals(myConditions, run.getRouteConditions());
    }

    /** Changing the hazard map, before or after, does not change the run. */
    @Test
    void testHazardsAreCopied() {
        final SimulationRun run = run(myHazards);
        myHazards.put(Hazard.HazardType.HEAVY_TRAFFIC, 1);
        run.getHazards().put(Hazard.HazardType.RAIN_AND_TRAFFIC, 1);
        assertEquals(1, run.getHazards().size());
        assertEquals(2, run.getHazardTypeCount(Hazard.HazardType.SHARP_TURN));
    }

    /** A hazard type that was not found has a count of 0. */
    @Test
    void testMissingHazardTypeCountIsZero() {
        assertEquals(0, run(myHazards).getHazardTypeCount(Hazard.HazardType.HEAVY_TRAFFIC));
    }

    /** The route conditions are copied and cannot be changed from outside. */
    @Test
    void testRouteConditionsCopiedAndUnmodifiable() {
        final SimulationRun run = run(myHazards);
        myConditions.clear();
        assertEquals(1, run.getRouteConditions().size());
        assertThrows(UnsupportedOperationException.class,
                () -> run.getRouteConditions().clear());
    }

    /** Snow is not saved with a run, so it is rejected in the hazard counts. */
    @Test
    void testRejectsSnowHazard() {
        myHazards.put(Hazard.HazardType.SNOW, 1);
        assertThrows(IllegalArgumentException.class, () -> run(myHazards));
    }

    /** Blocked roads and intersections are rejected in the hazard counts. */
    @Test
    void testRejectsBlockedHazards() {
        final EnumMap<Hazard.HazardType, Integer> road = new EnumMap<>(Hazard.HazardType.class);
        road.put(Hazard.HazardType.BLOCKED_ROAD, 1);
        final EnumMap<Hazard.HazardType, Integer> intersection =
                new EnumMap<>(Hazard.HazardType.class);
        intersection.put(Hazard.HazardType.BLOCKED_INTERSECTION, 1);
        assertThrows(IllegalArgumentException.class, () -> run(road));
        assertThrows(IllegalArgumentException.class, () -> run(intersection));
    }

    /** An ID that is not UNSAVED_ID or at least 1 is rejected. */
    @Test
    void testInvalidId() {
        assertThrows(IllegalArgumentException.class,
                () -> new SimulationRun(0, myRoute, 0.5, WeatherCondition.CLEAR, myHazards,
                        myConditions, 70, 0.1, 0.2));
    }

    /** A null route, weather, hazard map or condition list is rejected. */
    @Test
    void testNullArguments() {
        assertThrows(NullPointerException.class,
                () -> new SimulationRun(null, 0.5, WeatherCondition.CLEAR, myHazards,
                        myConditions, 70, 0.1, 0.2));
        assertThrows(NullPointerException.class,
                () -> new SimulationRun(myRoute, 0.5, null, myHazards,
                        myConditions, 70, 0.1, 0.2));
        assertThrows(NullPointerException.class,
                () -> new SimulationRun(myRoute, 0.5, WeatherCondition.CLEAR, null,
                        myConditions, 70, 0.1, 0.2));
        assertThrows(NullPointerException.class,
                () -> new SimulationRun(myRoute, 0.5, WeatherCondition.CLEAR, myHazards,
                        null, 70, 0.1, 0.2));
    }

    /** withSavedData sets the saved data and keeps the traffic, weather, rating and times. */
    @Test
    void testWithSavedData() {
        final SimulationRun run = run(myHazards);
        final Route savedRoute = myRoute.withId(4);
        final List<RouteCondition> savedConditions =
                List.of(myConditions.get(0).withIds(2, 3));
        final SimulationRun saved = run.withSavedData(3, savedRoute, myHazards, savedConditions);
        assertEquals(3, saved.getId());
        assertTrue(saved.isSaved());
        assertEquals(4, saved.getRoute().getId());
        assertEquals(savedConditions, saved.getRouteConditions());
        assertEquals(0.5, saved.getAverageTraffic(), 1e-9);
        assertEquals(WeatherCondition.RAINY, saved.getWeather());
        assertEquals(70, saved.getSafetyRating());
        assertEquals(0.1, saved.getNormalTime(), 1e-9);
        assertEquals(0.2, saved.getSimulatedTime(), 1e-9);
        assertFalse(run.isSaved());
    }

    /**
     * Creates an unsaved run on the test route with the given hazards.
     *
     * @param theHazards the hazard counts
     * @return the new run
     */
    private SimulationRun run(final EnumMap<Hazard.HazardType, Integer> theHazards) {
        return new SimulationRun(myRoute, 0.5, WeatherCondition.RAINY, theHazards,
                myConditions, 70, 0.1, 0.2);
    }
}
