package model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests for the OsmMapLoader class. Each test builds a small OSM XML file in
 * memory, loads it and checks the intersections and roads that come out.
 *
 * <p>Most maps sit in a box around downtown Seattle. Nodes are 0.001 degrees
 * apart, which is a few hundred feet.</p>
 *
 * @author Abdullah Altaae
 * @version 4 December 2026
 */
class OsmMapLoaderTest {

    /** Tolerance for comparing doubles. */
    private static final double DELTA = 0.0001;

    /** South edge of the test map bounds. */
    private static final double MIN_LAT = 47.600;
    /** West edge of the test map bounds. */
    private static final double MIN_LON = -122.340;
    /** North edge of the test map bounds. */
    private static final double MAX_LAT = 47.620;
    /** East edge of the test map bounds. */
    private static final double MAX_LON = -122.320;

    /** A temporary folder for map files, made fresh for each test. */
    @TempDir
    Path myTempDir;

    /** Creates the test class. */
    OsmMapLoaderTest() {
    }

    /**
     * Wraps elements in an osm element with the standard bounds.
     *
     * @param theElements the node and way elements
     * @return the whole OSM XML document
     */
    private static String osm(final String... theElements) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<osm version=\"0.6\">\n"
                + "<bounds minlat=\"" + MIN_LAT + "\" minlon=\"" + MIN_LON
                + "\" maxlat=\"" + MAX_LAT + "\" maxlon=\"" + MAX_LON + "\"/>\n"
                + String.join("\n", theElements) + "\n</osm>";
    }

    /**
     * A node element.
     *
     * @param theId the node ID
     * @param theLat the node's latitude
     * @param theLon the node's longitude
     * @return the node element as XML
     */
    private static String node(final long theId, final double theLat, final double theLon) {
        return "<node id=\"" + theId + "\" lat=\"" + theLat + "\" lon=\"" + theLon + "\"/>";
    }

    /**
     * A way element.
     *
     * @param theId the way ID
     * @param theNodes the node IDs, in order
     * @param theTags key, value, key, value, ...
     * @return the way element as XML
     */
    private static String way(final long theId, final long[] theNodes, final String... theTags) {
        final StringBuilder sb = new StringBuilder("<way id=\"" + theId + "\">");
        for (final long id : theNodes) {
            sb.append("<nd ref=\"").append(id).append("\"/>");
        }
        for (int i = 0; i < theTags.length; i += 2) {
            sb.append("<tag k=\"").append(theTags[i]).append("\" v=\"")
                    .append(theTags[i + 1]).append("\"/>");
        }
        return sb.append("</way>").toString();
    }

    /**
     * Collects node IDs into an array, for passing to way.
     *
     * @param theIds the node IDs
     * @return the node IDs as an array
     */
    private static long[] nodes(final long... theIds) {
        return theIds;
    }

    /**
     * Loads a map from XML text at the default zoom.
     *
     * @param theXml the OSM XML
     * @return the loaded map
     * @throws IOException if the XML is not a usable map
     */
    private static MapGraph load(final String theXml) throws IOException {
        return OsmMapLoader.load(stream(theXml), OsmMapLoader.DEFAULT_ZOOM);
    }

    /**
     * Turns XML text into a stream.
     *
     * @param theXml the OSM XML
     * @return a stream of the text in UTF-8
     */
    private static InputStream stream(final String theXml) {
        return new ByteArrayInputStream(theXml.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Returns the IDs of a map's intersections, in map order.
     *
     * @param theGraph the map
     * @return the intersection IDs
     */
    private static List<String> intersectionIds(final MapGraph theGraph) {
        final List<String> ids = new ArrayList<>();
        for (final Intersection intersection : theGraph.getIntersections()) {
            ids.add(intersection.getId());
        }
        return ids;
    }

    /**
     * Returns a map's roads as a list.
     *
     * @param theGraph the map
     * @return the roads
     */
    private static List<Road> roads(final MapGraph theGraph) {
        final List<Road> list = new ArrayList<>();
        for (final Road road : theGraph.getRoads()) {
            list.add(road);
        }
        return list;
    }

    /**
     * Returns the first road that starts at an intersection.
     *
     * @param theGraph the map
     * @param theStart the start intersection ID
     * @return the first road starting at theStart
     * @throws AssertionError if no road starts there
     */
    private static Road roadFrom(final MapGraph theGraph, final String theStart) {
        for (final Road road : theGraph.getRoads()) {
            if (road.getStart().equals(theStart)) {
                return road;
            }
        }
        throw new AssertionError("no road starts at " + theStart);
    }

    /**
     * Returns the distance between two points, in miles.
     *
     * @param theLat1 the first point's latitude
     * @param theLon1 the first point's longitude
     * @param theLat2 the second point's latitude
     * @param theLon2 the second point's longitude
     * @return the distance in miles
     */
    private static double miles(final double theLat1, final double theLon1,
                                final double theLat2, final double theLon2) {
        return GeoProjection.distanceMiles(theLat1, theLon1, theLat2, theLon2);
    }

    /**
     * One two-way residential street, Main Street, through nodes 1, 2 and 3.
     *
     * @return the map as OSM XML
     */
    private static String mainStreet() {
        return osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                node(3, 47.610, -122.333),
                way(100, nodes(1, 2, 3), "highway", "residential", "name", "Main Street"));
    }

    /**
     * Main Street (1-2-3) crossed by Pike Street (4-2-5) at node 2.
     *
     * @return the map as OSM XML
     */
    private static String crossingStreets() {
        return osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                node(3, 47.610, -122.333),
                node(4, 47.611, -122.334),
                node(5, 47.609, -122.334),
                way(100, nodes(1, 2, 3), "highway", "residential", "name", "Main Street"),
                way(101, nodes(4, 2, 5), "highway", "residential", "name", "Pike Street"));
    }

    /** Tests that loading from a null path is rejected. */
    @Test
    void testNullPath() {
        assertThrows(NullPointerException.class, () -> OsmMapLoader.load((Path) null));
    }

    /** Tests that loading from a null stream is rejected. */
    @Test
    void testNullInput() {
        assertThrows(NullPointerException.class,
                () -> OsmMapLoader.load((InputStream) null, 17));
    }

    /** Tests that loading a file that does not exist throws an IOException. */
    @Test
    void testMissingFile() {
        assertThrows(IOException.class,
                () -> OsmMapLoader.load(myTempDir.resolve("missing.osm")));
    }

    /** Tests that a file with no bounds element is rejected. */
    @Test
    void testNoBounds() {
        final String xml = "<osm>" + node(1, 47.61, -122.335) + node(2, 47.61, -122.334)
                + way(100, nodes(1, 2), "highway", "residential") + "</osm>";
        final IOException ex = assertThrows(IOException.class, () -> load(xml));
        assertTrue(ex.getMessage().contains("bounds"));
    }

    /** Tests that a map with no roads is rejected. */
    @Test
    void testEmptyMap() {
        final IOException ex = assertThrows(IOException.class, () -> load(osm()));
        assertTrue(ex.getMessage().contains("no drivable roads"));
    }

    /** Tests that a map with only footpaths is rejected. */
    @Test
    void testOnlyFootpaths() {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "footway", "name", "Trail"));
        assertThrows(IOException.class, () -> load(xml));
    }

    /** Tests that input that is not XML is rejected. */
    @Test
    void testNotXml() {
        assertThrows(IOException.class, () -> load("this is not xml"));
    }

    /** Tests that XML that is cut off is rejected. */
    @Test
    void testUnclosedXml() {
        assertThrows(IOException.class, () -> load("<osm><bounds minlat=\"1\""));
    }

    /** Tests that a latitude that is not a number is rejected. */
    @Test
    void testBadNumber() {
        final String xml = osm(
                "<node id=\"1\" lat=\"abc\" lon=\"-122.335\"/>",
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "residential"));
        assertThrows(IOException.class, () -> load(xml));
    }

    /** Tests that a node with no latitude is rejected. */
    @Test
    void testMissingLatitude() {
        final String xml = osm(
                "<node id=\"1\" lon=\"-122.335\"/>",
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "residential"));
        assertThrows(IOException.class, () -> load(xml));
    }

    /** Tests that a zoom below 0 or above 22 is rejected. */
    @Test
    void testZoomOutOfRange() {
        assertThrows(IllegalArgumentException.class,
                () -> OsmMapLoader.load(stream(mainStreet()), 23));
        assertThrows(IllegalArgumentException.class,
                () -> OsmMapLoader.load(stream(mainStreet()), -1));
    }

    /**
     * Tests that load does not close the stream it was given.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testStreamIsNotClosed() throws IOException {
        final boolean[] closed = {false};
        final InputStream in = new ByteArrayInputStream(
                mainStreet().getBytes(StandardCharsets.UTF_8)) {
            @Override
            public void close() throws IOException {
                closed[0] = true;
                super.close();
            }
        };
        OsmMapLoader.load(in, 17);
        assertFalse(closed[0]);
    }

    /**
     * Tests loading a map from a file.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testLoadFromFile() throws IOException {
        final Path file = myTempDir.resolve("map.osm");
        Files.writeString(file, mainStreet());
        final MapGraph graph = OsmMapLoader.load(file);
        assertEquals(2, intersectionIds(graph).size());
        assertEquals(2, roads(graph).size());
    }

    /**
     * Tests that a two-way street becomes one road in each direction.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testTwoWayStreetMakesTwoRoads() throws IOException {
        final MapGraph graph = load(mainStreet());
        assertEquals(List.of("Main Street", "Main Street (2)"), intersectionIds(graph));
        final Road forward = roadFrom(graph, "Main Street");
        final Road backward = roadFrom(graph, "Main Street (2)");
        assertEquals("Main Street (2)", forward.getEnd());
        assertEquals("Main Street", backward.getEnd());
    }

    /**
     * Tests that a node in the middle of a street is not made an intersection.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testMiddleNodeIsNotAnIntersection() throws IOException {
        final MapGraph graph = load(mainStreet());
        assertEquals(2, intersectionIds(graph).size());
    }

    /**
     * Tests that a road's distance follows every node along the street.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testRoadDistanceFollowsTheStreet() throws IOException {
        final MapGraph graph = load(mainStreet());
        final double expected = miles(47.610, -122.335, 47.610, -122.334)
                + miles(47.610, -122.334, 47.610, -122.333);
        for (final Road road : graph.getRoads()) {
            assertEquals(expected, road.getDistance(), DELTA);
        }
    }

    /**
     * Tests that road IDs are unique and start at zero.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testRoadIdsAreUniqueAndStartAtZero() throws IOException {
        final MapGraph graph = load(crossingStreets());
        final Set<Integer> ids = new HashSet<>();
        for (final Road road : graph.getRoads()) {
            assertTrue(ids.add(road.getId()), "duplicate road ID " + road.getId());
        }
        assertTrue(ids.contains(0));
    }

    /**
     * Tests that loaded roads and intersections start unblocked with no traffic.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testRoadsAreNotBlocked() throws IOException {
        final MapGraph graph = load(crossingStreets());
        for (final Road road : graph.getRoads()) {
            assertFalse(road.isBlocked());
            assertEquals(0.0, road.getTrafficDelay(), DELTA);
        }
        for (final Intersection intersection : graph.getIntersections()) {
            assertFalse(intersection.isBlocked());
        }
    }

    /**
     * Tests that a road's shape has a projected point for every node.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testShapeHasEveryNode() throws IOException {
        final MapGraph graph = load(mainStreet());
        final GeoProjection projection =
                new GeoProjection(MAX_LAT, MIN_LON, OsmMapLoader.DEFAULT_ZOOM);
        final Road forward = roadFrom(graph, "Main Street");
        final List<int[]> shape = forward.getShape();
        assertEquals(3, shape.size());
        final double[] lons = {-122.335, -122.334, -122.333};
        for (int i = 0; i < lons.length; i++) {
            assertArrayEquals(new int[] {(int) Math.round(projection.toX(lons[i])),
                (int) Math.round(projection.toY(47.610))}, shape.get(i));
        }
    }

    /**
     * Tests that the backward road's shape is the forward shape reversed.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testBackwardShapeIsReversed() throws IOException {
        final MapGraph graph = load(mainStreet());
        final List<int[]> forward = roadFrom(graph, "Main Street").getShape();
        final List<int[]> backward = roadFrom(graph, "Main Street (2)").getShape();
        assertEquals(forward.size(), backward.size());
        for (int i = 0; i < forward.size(); i++) {
            assertArrayEquals(forward.get(i), backward.get(backward.size() - 1 - i));
        }
    }

    /**
     * Tests that one zoom level higher doubles the shape's size.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testShapeUsesZoom() throws IOException {
        final Road at17 = roadFrom(OsmMapLoader.load(stream(mainStreet()), 17), "Main Street");
        final Road at18 = roadFrom(OsmMapLoader.load(stream(mainStreet()), 18), "Main Street");
        final int width17 = at17.getShape().get(2)[0] - at17.getShape().get(0)[0];
        final int width18 = at18.getShape().get(2)[0] - at18.getShape().get(0)[0];
        assertEquals(2 * width17, width18, 1);
    }

    /**
     * Tests that two crossing streets make five intersections and eight roads.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testCrossingStreets() throws IOException {
        final MapGraph graph = load(crossingStreets());
        assertEquals(5, intersectionIds(graph).size());
        assertEquals(8, roads(graph).size());
        assertTrue(intersectionIds(graph).contains("Main Street & Pike Street"));
    }

    /**
     * Tests that intersections come out in alphabetical order.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testIntersectionsInAlphabeticalOrder() throws IOException {
        final List<String> ids = intersectionIds(load(crossingStreets()));
        final List<String> sorted = new ArrayList<>(ids);
        sorted.sort(null);
        assertEquals(sorted, ids);
    }

    /**
     * Tests that no two intersections share a name.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testIntersectionNamesAreUnique() throws IOException {
        final List<String> ids = intersectionIds(load(crossingStreets()));
        assertEquals(ids.size(), new HashSet<>(ids).size());
    }

    /**
     * Tests that every road starts and ends at an intersection on the map.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testEveryRoadConnectsKnownIntersections() throws IOException {
        final MapGraph graph = load(crossingStreets());
        final List<String> ids = intersectionIds(graph);
        for (final Road road : graph.getRoads()) {
            assertTrue(ids.contains(road.getStart()));
            assertTrue(ids.contains(road.getEnd()));
        }
    }

    /**
     * Tests that there is a route between every pair of intersections.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testRouteExistsBetweenEveryPair() throws IOException {
        final MapGraph graph = load(crossingStreets());
        final RoutePlanner planner = new RoutePlanner(graph);
        for (final Intersection from : graph.getIntersections()) {
            for (final Intersection to : graph.getIntersections()) {
                if (from != to) {
                    assertFalse(planner.findRoute(from, to).isEmpty(),
                            "no route from " + from.getId() + " to " + to.getId());
                }
            }
        }
    }

    /**
     * Tests that an intersection is named after its first two streets alphabetically.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testOnlyFirstTwoStreetNamesUsed() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                node(3, 47.610, -122.333),
                node(4, 47.611, -122.334),
                node(5, 47.609, -122.334),
                node(6, 47.611, -122.335),
                way(100, nodes(1, 2, 3), "highway", "residential", "name", "Cedar Street"),
                way(101, nodes(4, 2, 5), "highway", "residential", "name", "Ash Street"),
                way(102, nodes(2, 6), "highway", "residential", "name", "Birch Street"));
        assertTrue(intersectionIds(load(xml)).contains("Ash Street & Birch Street"));
    }

    /**
     * Tests that footways are left out.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testFootwayIgnored() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                node(3, 47.611, -122.334),
                way(100, nodes(1, 2), "highway", "residential", "name", "Main Street"),
                way(101, nodes(2, 3), "highway", "footway", "name", "Trail"));
        final MapGraph graph = load(xml);
        assertEquals(2, roads(graph).size());
        assertFalse(intersectionIds(graph).toString().contains("Trail"));
    }

    /**
     * Tests that ways with no highway tag are left out.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testWayWithoutHighwayTagIgnored() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                node(3, 47.611, -122.334),
                way(100, nodes(1, 2), "highway", "residential", "name", "Main Street"),
                way(101, nodes(2, 3), "building", "yes", "name", "Library"));
        assertEquals(2, roads(load(xml)).size());
    }

    /**
     * Tests that private and closed roads are left out.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testPrivateAndClosedRoadsIgnored() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                node(3, 47.611, -122.334),
                node(4, 47.609, -122.334),
                way(100, nodes(1, 2), "highway", "residential", "name", "Main Street"),
                way(101, nodes(2, 3), "highway", "residential", "access", "private"),
                way(102, nodes(2, 4), "highway", "residential", "access", "no"));
        final MapGraph graph = load(xml);
        assertEquals(2, roads(graph).size());
        assertEquals(2, intersectionIds(graph).size());
    }

    /**
     * Tests that reversible lanes are left out.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testReversibleLaneIgnored() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                node(3, 47.611, -122.334),
                way(100, nodes(1, 2), "highway", "residential", "name", "Main Street"),
                way(101, nodes(2, 3), "highway", "primary", "oneway", "reversible"));
        assertEquals(2, roads(load(xml)).size());
    }

    /**
     * Tests that a way with only one node is left out.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testWayWithOneNodeIgnored() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "residential", "name", "Main Street"),
                way(101, nodes(2), "highway", "residential", "name", "Stub"));
        assertEquals(2, roads(load(xml)).size());
    }

    /**
     * Tests that tags on nodes do not change the roads.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testTagsOnNodesIgnored() throws IOException {
        final String xml = osm(
                "<node id=\"1\" lat=\"47.61\" lon=\"-122.335\">"
                        + "<tag k=\"highway\" v=\"traffic_signals\"/></node>",
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "residential", "name", "Main Street"));
        final MapGraph graph = load(xml);
        assertEquals(2, roads(graph).size());
        assertEquals(25.0, roads(graph).get(0).getSpeedLimit(), DELTA);
    }

    /**
     * Tests that nodes outside the bounds are dropped from the road.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testNodesOutsideBoundsDropped() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                node(3, 47.610, -122.300), // east of the box
                way(100, nodes(1, 2, 3), "highway", "residential", "name", "Main Street"));
        final MapGraph graph = load(xml);
        assertEquals(2, roads(graph).size());
        final double expected = miles(47.610, -122.335, 47.610, -122.334);
        assertEquals(expected, roads(graph).get(0).getDistance(), DELTA);
        assertEquals(2, roads(graph).get(0).getShape().size());
    }

    /**
     * Tests that a way is cut where it refers to a node that is not defined.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testMissingNodeSplitsWay() throws IOException {
        // Node 9 is never defined, so the way is cut there.
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2, 9), "highway", "residential", "name", "Main Street"));
        assertEquals(2, roads(load(xml)).size());
    }

    /**
     * Tests that a one-way street with no way back is dropped.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testOneWayDeadEndDropped() throws IOException {
        // A one-way spur from node 2 to node 9 can never get back, so it is dropped.
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                node(3, 47.610, -122.333),
                node(9, 47.611, -122.334),
                way(100, nodes(1, 2, 3), "highway", "residential", "name", "Main Street"),
                way(101, nodes(2, 9), "highway", "residential", "name", "Spur Road",
                        "oneway", "yes"));
        final MapGraph graph = load(xml);
        assertEquals(List.of("Main Street", "Main Street & Spur Road", "Main Street (2)"),
                intersectionIds(graph));
        assertEquals(4, roads(graph).size());
        for (final Road road : graph.getRoads()) {
            assertFalse(road.getEnd().equals("Spur Road"));
        }
    }

    /** Tests that a map with a single one-way street has no usable roads. */
    @Test
    void testSingleOneWayStreetHasNoRoads() {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "residential", "oneway", "yes"));
        assertThrows(IOException.class, () -> load(xml));
    }

    /**
     * Tests that a pair of opposite one-way roads keeps each road's direction.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testOneWayPairKeepsDirection() throws IOException {
        // Two one-way motorways in opposite directions, named by their ref tag.
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.612, -122.335),
                way(100, nodes(1, 2), "highway", "motorway", "ref", "I 5"),
                way(101, nodes(2, 1), "highway", "motorway", "ref", "I 5"));
        final MapGraph graph = load(xml);
        assertEquals(List.of("I 5", "I 5 (2)"), intersectionIds(graph));
        assertEquals(2, roads(graph).size());
        final Road north = roadFrom(graph, "I 5");
        final Road south = roadFrom(graph, "I 5 (2)");
        assertEquals("I 5 (2)", north.getEnd());
        assertEquals("I 5", south.getEnd());
        assertEquals(60.0, north.getSpeedLimit(), DELTA);
    }

    /** Tests that a motorway is one-way even with no oneway tag. */
    @Test
    void testMotorwayIsOneWayWithoutTag() {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.612, -122.335),
                way(100, nodes(1, 2), "highway", "motorway", "ref", "I 5"));
        assertThrows(IOException.class, () -> load(xml));
    }

    /**
     * Tests that a loop of one-way streets keeps its full length.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testOneWayLoop() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.333),
                node(3, 47.612, -122.334),
                way(100, nodes(1, 2), "highway", "residential", "name", "A Street",
                        "oneway", "yes"),
                way(101, nodes(2, 3), "highway", "residential", "name", "B Street",
                        "oneway", "yes"),
                way(102, nodes(3, 1), "highway", "residential", "name", "C Street",
                        "oneway", "yes"));
        final MapGraph graph = load(xml);
        assertEquals(2, intersectionIds(graph).size());
        assertEquals(2, roads(graph).size());
        final double loop = miles(47.610, -122.335, 47.610, -122.333)
                + miles(47.610, -122.333, 47.612, -122.334)
                + miles(47.612, -122.334, 47.610, -122.335);
        double total = 0;
        for (final Road road : graph.getRoads()) {
            total += road.getDistance();
        }
        assertEquals(loop, total, DELTA);
    }

    /**
     * Tests that only the largest connected group of roads is kept.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testLargestGroupKept() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                node(3, 47.610, -122.333),
                node(4, 47.611, -122.334),
                node(7, 47.615, -122.335),
                node(8, 47.615, -122.334),
                way(100, nodes(1, 2, 3), "highway", "residential", "name", "Main Street"),
                way(101, nodes(2, 4), "highway", "residential", "name", "Pike Street"),
                way(102, nodes(7, 8), "highway", "residential", "name", "Side Street"));
        final MapGraph graph = load(xml);
        assertEquals(4, intersectionIds(graph).size());
        assertEquals(6, roads(graph).size());
        for (final String id : intersectionIds(graph)) {
            assertFalse(id.contains("Side Street"));
        }
    }

    /**
     * Tests that two ways meeting at a node with no other street join into one road.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testPassThroughNodeJoinsWays() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                node(3, 47.610, -122.333),
                way(100, nodes(1, 2), "highway", "residential", "name", "Main Street",
                        "maxspeed", "30 mph"),
                way(101, nodes(2, 3), "highway", "residential", "name", "Main Street",
                        "maxspeed", "60 mph"));
        final MapGraph graph = load(xml);
        assertEquals(2, intersectionIds(graph).size());
        assertEquals(2, roads(graph).size());
        final Road road = roads(graph).get(0);
        assertEquals(40.0, road.getSpeedLimit(), 0.01);
        assertEquals(3, road.getShape().size());
        final double expected = miles(47.610, -122.335, 47.610, -122.334)
                + miles(47.610, -122.334, 47.610, -122.333);
        assertEquals(expected, road.getDistance(), DELTA);
    }

    /**
     * Tests that a two-way way and a one-way way are not joined.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testTwoWayAndOneWayNotJoined() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                node(3, 47.610, -122.333),
                way(100, nodes(1, 2), "highway", "residential", "name", "Main Street"),
                way(101, nodes(2, 3), "highway", "residential", "name", "Main Street",
                        "oneway", "yes"));
        final MapGraph graph = load(xml);
        assertEquals(2, intersectionIds(graph).size());
        assertEquals(2, roads(graph).size());
        assertEquals(miles(47.610, -122.335, 47.610, -122.334),
                roads(graph).get(0).getDistance(), DELTA);
    }

    /**
     * Loads a map of one two-node way with the given tags and returns its
     * first road.
     *
     * @param theTags key, value, key, value, ...
     * @return the first road of the loaded map
     * @throws IOException if the map cannot be loaded
     */
    private static Road singleRoad(final String... theTags) throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), theTags));
        return roads(load(xml)).get(0);
    }

    /**
     * Tests the default speed limit for each kind of road.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testDefaultSpeeds() throws IOException {
        assertEquals(25.0, singleRoad("highway", "residential").getSpeedLimit(), DELTA);
        assertEquals(30.0, singleRoad("highway", "primary").getSpeedLimit(), DELTA);
        assertEquals(45.0, singleRoad("highway", "trunk").getSpeedLimit(), DELTA);
        assertEquals(15.0, singleRoad("highway", "living_street").getSpeedLimit(), DELTA);
    }

    /**
     * Tests that a maxspeed in mph is read, ignoring spaces and case.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testMaxspeedMph() throws IOException {
        assertEquals(35.0, singleRoad("highway", "residential", "maxspeed", "35 mph")
                .getSpeedLimit(), DELTA);
        assertEquals(35.0, singleRoad("highway", "residential", "maxspeed", " 35MPH ")
                .getSpeedLimit(), DELTA);
    }

    /**
     * Tests that a maxspeed with no unit is read as km/h.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testMaxspeedKmh() throws IOException {
        assertEquals(50 * 0.621371, singleRoad("highway", "residential", "maxspeed", "50")
                .getSpeedLimit(), DELTA);
    }

    /**
     * Tests that a bad maxspeed uses the default speed limit.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testBadMaxspeedUsesDefault() throws IOException {
        assertEquals(25.0, singleRoad("highway", "residential", "maxspeed", "fast")
                .getSpeedLimit(), DELTA);
        assertEquals(25.0, singleRoad("highway", "residential", "maxspeed", "0")
                .getSpeedLimit(), DELTA);
        assertEquals(25.0, singleRoad("highway", "residential", "maxspeed", "-10 mph")
                .getSpeedLimit(), DELTA);
    }

    /**
     * Tests that spaces around a street name are removed.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testNameIsTrimmed() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "residential", "name", "  Main Street  "));
        assertEquals(List.of("Main Street", "Main Street (2)"), intersectionIds(load(xml)));
    }

    /**
     * Tests that the ref tag names a road that has no name.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testRefUsedWhenNoName() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "primary", "ref", "SR 99"));
        assertEquals(List.of("SR 99", "SR 99 (2)"), intersectionIds(load(xml)));
    }

    /**
     * Tests that the ref tag is used when the name is blank.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testBlankNameUsesRef() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "primary", "name", "  ", "ref", "SR 99"));
        assertEquals(List.of("SR 99", "SR 99 (2)"), intersectionIds(load(xml)));
    }

    /**
     * Tests that the road kind names a road with no name or ref.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testKindUsedWhenNoNameOrRef() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "living_street"));
        assertEquals(List.of("Living street", "Living street (2)"),
                intersectionIds(load(xml)));
    }

    /**
     * Tests that intersection positions come from the projection.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testIntersectionPositionsUseProjection() throws IOException {
        final MapGraph graph = load(mainStreet());
        final GeoProjection projection =
                new GeoProjection(MAX_LAT, MIN_LON, OsmMapLoader.DEFAULT_ZOOM);
        final Intersection first = graph.getIntersections().get(0);
        assertEquals("Main Street", first.getId());
        assertEquals(Math.round(projection.toX(-122.335)), first.getX());
        assertEquals(Math.round(projection.toY(47.610)), first.getY());
    }

    /**
     * Tests that every intersection is connected to its roads.
     *
     * @throws IOException if the test map cannot be loaded
     */
    @Test
    void testIntersectionsConnectedToTheirRoads() throws IOException {
        final MapGraph graph = load(crossingStreets());
        for (final Intersection intersection : graph.getIntersections()) {
            assertFalse(intersection.getRoadsConnected().isEmpty());
            assertFalse(graph.getRoute(intersection).isEmpty());
        }
    }
}
