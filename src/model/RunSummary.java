package model;

import java.util.Objects;
import java.util.Set;

/**
 * A saved simulation run as shown under its route in the Load Route list.
 *
 * @param simId the run's database ID
 * @param routeId the ID of the route the run belongs to
 * @param weather the weather during the run
 * @param safetyRating the route's safety rating during the run, from 0 to 100
 * @param normalTime the travel time with normal conditions, in hours
 * @param simulatedTime the travel time with simulated conditions, in hours
 * @param hazardTypes the hazard types found on the route
 * @param conditionCount how many route conditions were set during the run
 */
public record RunSummary(int simId, int routeId,
                         EnvironmentSimulator.WeatherCondition weather,
                         int safetyRating, double normalTime, double simulatedTime,
                         Set<Hazard.HazardType> hazardTypes, int conditionCount) {
}