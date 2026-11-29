package model;

/**
 * A saved route as shown in the Load Route list.
 *
 * @param routeId the route's database ID
 * @param start the starting intersection
 * @param end the ending intersection
 * @param distance the route's total distance
 * @param runCount how many simulation runs are saved for this route
 */
public record RouteSummary(int routeId, String start, String end,
                           double distance, int runCount) {
}