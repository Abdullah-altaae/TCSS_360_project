package model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link GeoProjection}.
 *
 * @author Abdullah Altaae
 * @version 12 December 2026
 */
public class GeoProjectionTest {

    /** Tolerance for pixel comparisons. */
    private static final double PIXEL_TOLERANCE = 1e-6;

    /** Tolerance for distance comparisons, in miles. */
    private static final double MILE_TOLERANCE = 0.01;

    /** Highest latitude Web Mercator can show (matches GeoProjection). */
    private static final double MAX_LAT = 85.05112878;

    /** A projection whose origin is the top-left corner of the whole world. */
    private GeoProjection myWorld;

    /** Creates the test class. */
    public GeoProjectionTest() {
    }

    /**
     * Creates a whole-world projection at zoom 0 before each test.
     */
    @BeforeEach
    public void setUp() {
        myWorld = new GeoProjection(MAX_LAT, -180.0, 0);
    }

    // ---------- Constructor ----------

    /** Tests that a valid constructor call stores the zoom. */
    @Test
    public void testConstructorStoresZoom() {
        assertEquals(0, myWorld.getZoom());
        assertEquals(15, new GeoProjection(47.6, -122.3, 15).getZoom());
    }

    /** Tests that the lowest and highest zoom levels are accepted. */
    @Test
    public void testConstructorZoomBounds() {
        assertEquals(0, new GeoProjection(0, 0, 0).getZoom());
        assertEquals(22, new GeoProjection(0, 0, 22).getZoom());
    }

    /** Tests that a negative zoom is rejected. */
    @Test
    public void testConstructorNegativeZoom() {
        assertThrows(IllegalArgumentException.class,
            () -> new GeoProjection(0, 0, -1));
    }

    /** Tests that a zoom above 22 is rejected. */
    @Test
    public void testConstructorZoomTooHigh() {
        assertThrows(IllegalArgumentException.class,
            () -> new GeoProjection(0, 0, 23));
    }

    /** Tests that an out-of-range north latitude is rejected. */
    @Test
    public void testConstructorBadNorth() {
        assertThrows(IllegalArgumentException.class,
            () -> new GeoProjection(86.0, 0, 5));
        assertThrows(IllegalArgumentException.class,
            () -> new GeoProjection(-86.0, 0, 5));
        assertThrows(IllegalArgumentException.class,
            () -> new GeoProjection(Double.NaN, 0, 5));
    }

    /** Tests that an out-of-range west longitude is rejected. */
    @Test
    public void testConstructorBadWest() {
        assertThrows(IllegalArgumentException.class,
            () -> new GeoProjection(0, 180.1, 5));
        assertThrows(IllegalArgumentException.class,
            () -> new GeoProjection(0, -180.1, 5));
        assertThrows(IllegalArgumentException.class,
            () -> new GeoProjection(0, Double.NaN, 5));
    }

    // ---------- toX / toY ----------

    /** Tests that the bounding box's north-west corner maps to (0, 0). */
    @Test
    public void testOriginIsZero() {
        final GeoProjection proj = new GeoProjection(47.6062, -122.3321, 12);
        assertEquals(0.0, proj.toX(-122.3321), PIXEL_TOLERANCE);
        assertEquals(0.0, proj.toY(47.6062), PIXEL_TOLERANCE);
    }

    /** Tests known x values for the whole world at zoom 0. */
    @Test
    public void testToXWorldZoom0() {
        assertEquals(0.0, myWorld.toX(-180.0), PIXEL_TOLERANCE);
        assertEquals(64.0, myWorld.toX(-90.0), PIXEL_TOLERANCE);
        assertEquals(128.0, myWorld.toX(0.0), PIXEL_TOLERANCE);
        assertEquals(256.0, myWorld.toX(180.0), PIXEL_TOLERANCE);
    }

    /** Tests known y values for the whole world at zoom 0. */
    @Test
    public void testToYWorldZoom0() {
        assertEquals(0.0, myWorld.toY(MAX_LAT), 1e-4);
        assertEquals(128.0, myWorld.toY(0.0), PIXEL_TOLERANCE);
        assertEquals(256.0, myWorld.toY(-MAX_LAT), 1e-4);
    }

    /** Tests that the equator is symmetric between north and south. */
    @Test
    public void testToYSymmetry() {
        final double north = myWorld.toY(45.0);
        final double south = myWorld.toY(-45.0);
        assertEquals(128.0 - north, south - 128.0, PIXEL_TOLERANCE);
    }

    /** Tests that x grows east and y grows south. */
    @Test
    public void testDirections() {
        final GeoProjection proj = new GeoProjection(48.0, -123.0, 10);
        assertTrue(proj.toX(-122.0) > proj.toX(-122.5));
        assertTrue(proj.toY(47.0) > proj.toY(47.5));
    }

    /** Tests that points east of west / south of north give positive values. */
    @Test
    public void testInsideBoxIsPositive() {
        final GeoProjection proj = new GeoProjection(48.0, -123.0, 10);
        assertTrue(proj.toX(-122.0) > 0);
        assertTrue(proj.toY(47.0) > 0);
    }

    /** Tests that points west of west / north of north give negative values. */
    @Test
    public void testOutsideBoxIsNegative() {
        final GeoProjection proj = new GeoProjection(48.0, -123.0, 10);
        assertTrue(proj.toX(-124.0) < 0);
        assertTrue(proj.toY(49.0) < 0);
    }

    /** Tests that each zoom level doubles the pixel distances. */
    @Test
    public void testZoomDoublesScale() {
        final GeoProjection z10 = new GeoProjection(48.0, -123.0, 10);
        final GeoProjection z11 = new GeoProjection(48.0, -123.0, 11);
        assertEquals(2 * z10.toX(-122.0), z11.toX(-122.0), PIXEL_TOLERANCE);
        assertEquals(2 * z10.toY(47.0), z11.toY(47.0), PIXEL_TOLERANCE);
    }

    /** Tests that the full world width is TILE_SIZE * 2^zoom. */
    @Test
    public void testWorldWidthAtZoom() {
        final GeoProjection proj = new GeoProjection(0, -180.0, 5);
        assertEquals(GeoProjection.TILE_SIZE * 32.0, proj.toX(180.0), PIXEL_TOLERANCE);
    }

    /** Tests that the highest zoom does not overflow. */
    @Test
    public void testMaxZoomNoOverflow() {
        final GeoProjection proj = new GeoProjection(0, -180.0, 22);
        final double expected = GeoProjection.TILE_SIZE * (double) (1L << 22);
        assertEquals(expected, proj.toX(180.0), 1e-3);
    }

    /** Tests that toX rejects bad longitudes. */
    @Test
    public void testToXBadLongitude() {
        assertThrows(IllegalArgumentException.class, () -> myWorld.toX(180.0001));
        assertThrows(IllegalArgumentException.class, () -> myWorld.toX(-180.0001));
        assertThrows(IllegalArgumentException.class, () -> myWorld.toX(Double.NaN));
        assertThrows(IllegalArgumentException.class,
            () -> myWorld.toX(Double.POSITIVE_INFINITY));
    }

    /** Tests that toY rejects bad latitudes. */
    @Test
    public void testToYBadLatitude() {
        assertThrows(IllegalArgumentException.class, () -> myWorld.toY(85.06));
        assertThrows(IllegalArgumentException.class, () -> myWorld.toY(-85.06));
        assertThrows(IllegalArgumentException.class, () -> myWorld.toY(90.0));
        assertThrows(IllegalArgumentException.class, () -> myWorld.toY(Double.NaN));
    }

    // ---------- distanceMiles ----------

    /** Tests that the distance from a point to itself is zero. */
    @Test
    public void testDistanceSamePoint() {
        assertEquals(0.0,
            GeoProjection.distanceMiles(47.6, -122.3, 47.6, -122.3), MILE_TOLERANCE);
    }

    /** Tests that distance is the same in both directions. */
    @Test
    public void testDistanceSymmetric() {
        final double ab = GeoProjection.distanceMiles(47.6, -122.3, 45.5, -122.7);
        final double ba = GeoProjection.distanceMiles(45.5, -122.7, 47.6, -122.3);
        assertEquals(ab, ba, 1e-9);
    }

    /** Tests that one degree of latitude is about 69.09 miles. */
    @Test
    public void testDistanceOneDegreeLatitude() {
        final double expected = 2 * Math.PI * 3958.8 / 360.0;
        assertEquals(expected,
            GeoProjection.distanceMiles(0, 0, 1, 0), MILE_TOLERANCE);
    }

    /** Tests that pole to pole is half the earth's circumference. */
    @Test
    public void testDistancePoleToPole() {
        assertEquals(Math.PI * 3958.8,
            GeoProjection.distanceMiles(90, 0, -90, 0), MILE_TOLERANCE);
    }

    /** Tests a known real-world distance: Seattle to Portland, about 145 miles. */
    @Test
    public void testDistanceSeattleToPortland() {
        final double miles = GeoProjection.distanceMiles(
            47.6062, -122.3321, 45.5152, -122.6784);
        assertEquals(145.0, miles, 2.0);
    }
}
