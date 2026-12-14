package model;

import java.util.*;

/**
 * Simulates environmental conditions that may affect route planning,
 * including weather, traffic, and road obstacles. Manages environmental
 * conditions, applies weather-related speed adjustments, and calculates
 * adjusted travel times based on simulated road conditions.
 *
 * @author Allia Hussain
 * @version 28 Nov 2026
 */
public class EnvironmentSimulator {

    /**
     * Represents the weather conditions used in the environment simulation.
     * Each condition has an associated environmental risk factor.
     */
    public enum WeatherCondition {
        CLEAR(0.0),
        RAINY(0.2),
        SNOWY(0.6);

        private final double myRiskFactor;

        WeatherCondition(final double theRisk) {
            myRiskFactor = theRisk;
        }
        public double getRiskFactor() {
            return myRiskFactor;
        }
    }

    /**
     * Represents the traffic intensity categories used to describe road conditions.
     * Traffic levels are determined by each road's numerical traffic intensity.
     */
    public enum TrafficLevel {
        LIGHT,
        MODERATE,
        HEAVY
    }

    /** The current weather condition in the simulation. */
    private WeatherCondition myWeather;

    /** The map graph containing the intersections and roads in the simulation. */
    private final MapGraph myMapGraph;

    /** Stores the traffic intensity of each road. */
    private final Map<Road, Double> myTrafficIntensities;

    /** Stores the current road obstacles. */
    private final List<RoadObstacle> myRoadObstacles;

    /**
     * Constructs an EnvironmentSimulator with clear weather,
     * normal traffic, and no blocked roads.
     *
     * @param theGraph the graph containing roads and intersections.
     */
    public EnvironmentSimulator(MapGraph theGraph) {
        myMapGraph = theGraph;
        myWeather = WeatherCondition.CLEAR;
        myTrafficIntensities = new HashMap<>();
        myRoadObstacles = new ArrayList<>();
    }
    /**
     * Returns the current weather condition.
     *
     * @return the current weather condition
     */
    public WeatherCondition getWeather() {
        return myWeather;
    }

    /**
     * Changes the current weather condition.
     *
     * @param theChange the new weather condition
     */
    public void setWeather(WeatherCondition theChange) {
        myWeather = Objects.requireNonNull(theChange, "Weather cannot be null.");
    }

    /**
     * Blocks the specified road.
     *
     * @param theRoad the road to block
     */
    public void blockRoad(Road theRoad) {
        Objects.requireNonNull(theRoad, "Road cannot be null.");
        theRoad.setBlocked(true);
    }

    /**
     * Unblocks the specified road.
     *
     * @param theRoad the road to unblock
     */
    public void unBlockedRoad(Road theRoad) {
        Objects.requireNonNull(theRoad, "Road cannot be null.");
        theRoad.setBlocked(false);
    }

    /**
     * Updates the traffic delay for the specified road.
     *
     * @param theRoad the road whose traffic delay is being changed
     * @param theDelay the new traffic delay in minutes
     */
    public void changeTraffic(Road theRoad, double theDelay) {
        Objects.requireNonNull(theRoad, "Road cannot be null.");
        theRoad.setTrafficDelay(theDelay);
    }

    /**
     * Calculates the adjusted speed limit based on current weather conditions.
     *
     * @param theRoad the road whose speed limit will be adjusted
     * @return the adjusted speed limit
     */
    public double calculateAdjustedSpeed(Road theRoad) {
      double originalSpeed = theRoad.getSpeedLimit();
      if (myWeather == WeatherCondition.CLEAR) {
          return originalSpeed;
      } else if (myWeather == WeatherCondition.RAINY) {
          return originalSpeed * 0.80;
      } else if (myWeather == WeatherCondition.SNOWY) {
          return originalSpeed * 0.5;
      }
      return originalSpeed;
   }

    /**
     * Calculates the adjusted travel time based on the current weather
     * and traffic conditions.
     *
     * @param theRoad the road whose adjusted travel time is being calculated
     * @return the adjusted travel time after accounting for weather and traffic
     */
    public double calculateAdjustedTravelTime(Road theRoad) {
        double adjustedSpeed = calculateAdjustedSpeed(theRoad);
        return theRoad.getTravelTime(adjustedSpeed);
    }

    /**
     * Blocks the specified intersection.
     *
     * @param theIntersection the intersection to block
     */
    public void blockIntersection(Intersection theIntersection) {
        Objects.requireNonNull(theIntersection, "Intersection cannot be null.");
        theIntersection.setBlocked(true);
    }

    /**
     * Unblocks the specified intersection.
     *
     * @param theIntersection the intersection to unblock
     */
    public void unblockIntersection(Intersection theIntersection) {
        Objects.requireNonNull(theIntersection, "Intersection cannot be null.");
        theIntersection.setBlocked(false);
    }

    /**
     * Retrieves all currently blocked intersections in the map graph.
     *
     * @return a list of intersections that are currently blocked
     */
    public List<Intersection> getBlockedIntersections() {
        List<Intersection> list = new ArrayList<>();
        for (Intersection intersection : myMapGraph.getIntersections()) {
            if(intersection.isBlocked()) {
                list.add(intersection);
            }
        }
        return list;
    }

    /**
     * Gets all blocked roads in the map graph.
     *
     * @return a list of roads that are currently blocked
     */
    public List<Road> getBlockedRoads() {
        List<Road> list = new ArrayList<>();
        for (Road road : myMapGraph.getRoads()) {
            if(road.isBlocked()) {
                list.add(road);
            }
        }
        return list;
    }

    /**
     * Gets the traffic category for a specific road.
     *
     * @param theRoad the road being checked
     * @return the traffic category based on its intensity
     */
    public TrafficLevel getTrafficLevel(Road theRoad) {
        double intensity = getTrafficIntensity(theRoad);

        if (intensity >= 0.7) {
            return TrafficLevel.HEAVY;
        } else if (intensity >= 0.3) {
            return TrafficLevel.MODERATE;
        } else {
            return TrafficLevel.LIGHT;
        }
    }

    /**
     * Sets the traffic intensity for a specific road.
     *
     * @param theRoad the road receiving the traffic intensity
     * @param theIntensity the traffic intensity, from 0.0 to 1.0
     */
    public void setTrafficIntensity(Road theRoad, double theIntensity) {
        if (theIntensity < 0.0 || theIntensity > 1.0) {
            throw new IllegalArgumentException("Traffic intensity must be between 0.0 and 1.0.");
        }
        if (theRoad == null) {
            throw new IllegalArgumentException("Road cannot be null.");
        }
        myTrafficIntensities.put(theRoad, theIntensity);
    }

    /**
     * Returns the average traffic intensity of the roads in the given route.
     * Every road counts equally, regardless of its length, and a road with no
     * intensity set counts as 0.0.
     *
     * @param theRoute the route whose roads are averaged
     * @return the average traffic intensity, from 0.0 to 1.0, or 0.0 if the
     *         route has no roads
     * @throws NullPointerException if theRoute is null
     */
    public double averageTrafficIntensity(final Route theRoute) {
        Objects.requireNonNull(theRoute, "route must not be null");
        if (theRoute.getPath().isEmpty()) {
            return 0.0;
        }
        double totalIntensity = 0;
        for (Road road : theRoute.getPath()) {
            totalIntensity += getTrafficIntensity(road);
        }
        return totalIntensity / theRoute.getPath().size();
    }

    /**
     * Gets the traffic intensity assigned to a specific road.
     *
     * @param theRoad the specific road
     * @return the traffic intensity, or 0.0 if none has been assigned
     */
    public double getTrafficIntensity(Road theRoad) {
        return myTrafficIntensities.getOrDefault(theRoad, 0.0);
    }

    /**
     * Adds a road obstacle to the environment simulation.
     * If the obstacle is active, its associated road is blocked.
     *
     * @param theObstacle the road obstacle to add
     * @throws NullPointerException if the obstacle is null
     */
    public void addRoadObstacle(RoadObstacle theObstacle) {
        Objects.requireNonNull(theObstacle, "obstacle must not be null");
        myRoadObstacles.add(theObstacle);

        if(theObstacle.isActive()) {
            blockRoad(theObstacle.getRoad());
        }
    }

    /**
     * Deactivates a road obstacle in the environment simulation.
     * The associated road is unblocked only if no other active
     * obstacles remain on that road.
     *
     * @param theObstacle the road obstacle to deactivate
     * @throws NullPointerException if the obstacle is null
     * @throws IllegalArgumentException if obstacle is not in the simulation.
     */
    public void removeRoadObstacle(RoadObstacle theObstacle) {
        Objects.requireNonNull(theObstacle, "obstacle must not be null");
        if (!myRoadObstacles.contains(theObstacle)) {
            throw new IllegalArgumentException("Obstacle is not in the simulation.");
        }

        theObstacle.setActive(false);
        boolean anotherActiveObstacle = false;

        for (RoadObstacle obstacle : myRoadObstacles) {
            if (obstacle != theObstacle
                    && obstacle.isActive()
                    && obstacle.getRoad().equals(theObstacle.getRoad())) {
                anotherActiveObstacle = true;
            }
        }
        if (!anotherActiveObstacle) {
            unBlockedRoad(theObstacle.getRoad());
        }
    }

    /**
     * Returns a copy of all road obstacles registered in the simulation.
     *
     * @return a list of registered road obstacles
     */
    public List<RoadObstacle> getRoadObstacles() {
        return new ArrayList<>(myRoadObstacles);
    }
}