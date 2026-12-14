package model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the RoadObstacle class.
 *
 * @author Allia Hussain
 * @version 4 December 2026
 */
public class RoadObstacleTest {
    private Road myRoad;
    private RoadObstacle myObstacle;

    @BeforeEach
    void setUp() {
        myRoad = new Road(1, "A", "B", 10.0, 60.0);
        myObstacle = new RoadObstacle(myRoad, RoadObstacle.ObstacleType.ACCIDENT);
    }

    /**
     * Tests that the obstacle stores the correct road and obstacle type.
     */
    @Test
    void testConstructor() {
        assertEquals(myRoad, myObstacle.getRoad());
        assertEquals(RoadObstacle.ObstacleType.ACCIDENT,
                myObstacle.getObstacleType());
    }

    /**
     * Tests that a newly created road obstacle is active by default.
     */
    @Test void testObstacleActiveByDefault() {
        assertTrue(myObstacle.isActive());
    }

    /**
     * Tests that setActive correctly changes the obstacle's active status.
     */
    @Test void testObstacleSetActive() {
        myObstacle.setActive(false);
        assertFalse(myObstacle.isActive());

        myObstacle.setActive(true);
        assertTrue(myObstacle.isActive());
    }

    /**
     * Tests that a null road throws an exception.
     */
    @Test
    void testConstructorNullRoad() {
        assertThrows(NullPointerException.class, () -> {
            new RoadObstacle(null, RoadObstacle.ObstacleType.ACCIDENT);
        });
    }

    /**
     * Tests that constructing a road obstacle with a null type throws an exception.
     */
    @Test
    void testConstructorNullType() {
        assertThrows(NullPointerException.class, () -> {
            new RoadObstacle(myRoad, null);
        });
    }


}
