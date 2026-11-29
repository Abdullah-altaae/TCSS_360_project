package model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class SafetyCheckerTest {
    private MapGraph myMapGraph;
    private EnvironmentSimulator mySimulator;
    private SafetyChecker mySafetyChecker;
    private Road myRoad;

    @BeforeEach
    void setUp() {
        myMapGraph = new MapGraph(new ArrayList<>(), new ArrayList<>());
        myRoad = new Road(1, "A", "B", 10.0, 60.0);
        mySimulator = new EnvironmentSimulator(myMapGraph);
        mySafetyChecker = new SafetyChecker(mySimulator, myMapGraph);
    }

    /**
     * Tests that findBlockedRoads returns roads that are blocked.
     */
    @Test void testFindBlockedRoads() {
        myRoad.setBlocked(true);
        List<Road> roads = new ArrayList<>();
        roads.add(myRoad);

        List<Road> blockedRoads = mySafetyChecker.findBlockedRoads(roads);

        assertEquals(1, blockedRoads.size());
        assertEquals(myRoad, blockedRoads.get(0));
    }

    /**
     * Tests that findBlockedRoads excludes roads that are not blocked.
     */
    @Test void testFindBlockedRoadsUnblocked() {
        List<Road> roads = new ArrayList<>();
        roads.add(myRoad);

        List<Road> blockedRoads = mySafetyChecker.findBlockedRoads(roads);
        assertEquals(0, blockedRoads.size());
    }

}
