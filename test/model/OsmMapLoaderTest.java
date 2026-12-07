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

    private static final double DELTA = 0.0001;

    private static final double MIN_LAT = 47.600;
    private static final double MIN_LON = -122.340;
    private static final double MAX_LAT = 47.620;
    private static final double MAX_LON = -122.320;

    @TempDir
    Path myTempDir;

    /** Wraps elements in an osm element with the standard bounds. */
    private static String osm(final String... theElements) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<osm version=\"0.6\">\n"
                + "<bounds minlat=\"" + MIN_LAT + "\" minlon=\"" + MIN_LON
                + "\" maxlat=\"" + MAX_LAT + "\" maxlon=\"" + MAX_LON + "\"/>\n"
                + String.join("\n", theElements) + "\n</osm>";
    }

    /** A node element. */
    private static String node(final long theId, final double theLat, final double theLon) {
        return "<node id=\"" + theId + "\" lat=\"" + theLat + "\" lon=\"" + theLon + "\"/>";
    }

    /**
     * A way element.
     *
     * @param theId the way ID
     * @param theNodes the node IDs, in order
     * @param theTags key, value, key, value, ...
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

    private static long[] nodes(final long... theIds) {
        return theIds;
    }

    private static MapGraph load(final String theXml) throws IOException {
        return OsmMapLoader.load(stream(theXml), OsmMapLoader.DEFAULT_ZOOM);
    }

    private static InputStream stream(final String theXml) {
        return new ByteArrayInputStream(theXml.getBytes(StandardCharsets.UTF_8));
    }

    private static List<String> intersectionIds(final MapGraph theGraph) {
        final List<String> ids = new ArrayList<>();
        for (final Intersection intersection : theGraph.getIntersections()) {
            ids.add(intersection.getId());
        }
        return ids;
    }

    private static List<Road> roads(final MapGraph theGraph) {
        final List<Road> list = new ArrayList<>();
        for (final Road road : theGraph.getRoads()) {
            list.add(road);
        }
        return list;
    }

    private static Road roadFrom(final MapGraph theGraph, final String theStart) {
        for (final Road road : theGraph.getRoads()) {
            if (road.getStart().equals(theStart)) {
                return road;
            }
        }
        throw new AssertionError("no road starts at " + theStart);
    }

    private static double miles(final double theLat1, final double theLon1,
                                final double theLat2, final double theLon2) {
        return GeoProjection.distanceMiles(theLat1, theLon1, theLat2, theLon2);
    }

    /** One two-way residential street, Main Street, through nodes 1, 2 and 3. */
    private static String mainStreet() {
        return osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                node(3, 47.610, -122.333),
                way(100, nodes(1, 2, 3), "highway", "residential", "name", "Main Street"));
    }

    /** Main Street (1-2-3) crossed by Pike Street (4-2-5) at node 2. */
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

    @Test
    void testNullPath() {
        assertThrows(NullPointerException.class, () -> OsmMapLoader.load((Path) null));
    }

    @Test
    void testNullInput() {
        assertThrows(NullPointerException.class,
                () -> OsmMapLoader.load((InputStream) null, 17));
    }

    @Test
    void testMissingFile() {
        assertThrows(IOException.class,
                () -> OsmMapLoader.load(myTempDir.resolve("missing.osm")));
    }

    @Test
    void testNoBounds() {
        final String xml = "<osm>" + node(1, 47.61, -122.335) + node(2, 47.61, -122.334)
                + way(100, nodes(1, 2), "highway", "residential") + "</osm>";
        final IOException ex = assertThrows(IOException.class, () -> load(xml));
        assertTrue(ex.getMessage().contains("bounds"));
    }

    @Test
    void testEmptyMap() {
        final IOException ex = assertThrows(IOException.class, () -> load(osm()));
        assertTrue(ex.getMessage().contains("no drivable roads"));
    }

    @Test
    void testOnlyFootpaths() {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "footway", "name", "Trail"));
        assertThrows(IOException.class, () -> load(xml));
    }

    @Test
    void testNotXml() {
        assertThrows(IOException.class, () -> load("this is not xml"));
    }

    @Test
    void testUnclosedXml() {
        assertThrows(IOException.class, () -> load("<osm><bounds minlat=\"1\""));
    }

    @Test
    void testBadNumber() {
        final String xml = osm(
                "<node id=\"1\" lat=\"abc\" lon=\"-122.335\"/>",
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "residential"));
        assertThrows(IOException.class, () -> load(xml));
    }

    @Test
    void testMissingLatitude() {
        final String xml = osm(
                "<node id=\"1\" lon=\"-122.335\"/>",
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "residential"));
        assertThrows(IOException.class, () -> load(xml));
    }

    @Test
    void testZoomOutOfRange() {
        assertThrows(IllegalArgumentException.class,
                () -> OsmMapLoader.load(stream(mainStreet()), 23));
        assertThrows(IllegalArgumentException.class,
                () -> OsmMapLoader.load(stream(mainStreet()), -1));
    }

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

    @Test
    void testLoadFromFile() throws IOException {
        final Path file = myTempDir.resolve("map.osm");
        Files.writeString(file, mainStreet());
        final MapGraph graph = OsmMapLoader.load(file);
        assertEquals(2, intersectionIds(graph).size());
        assertEquals(2, roads(graph).size());
    }

    @Test
    void testTwoWayStreetMakesTwoRoads() throws IOException {
        final MapGraph graph = load(mainStreet());
        assertEquals(List.of("Main Street", "Main Street (2)"), intersectionIds(graph));
        final Road forward = roadFrom(graph, "Main Street");
        final Road backward = roadFrom(graph, "Main Street (2)");
        assertEquals("Main Street (2)", forward.getEnd());
        assertEquals("Main Street", backward.getEnd());
    }

    @Test
    void testMiddleNodeIsNotAnIntersection() throws IOException {
        final MapGraph graph = load(mainStreet());
        assertEquals(2, intersectionIds(graph).size());
    }

    @Test
    void testRoadDistanceFollowsTheStreet() throws IOException {
        final MapGraph graph = load(mainStreet());
        final double expected = miles(47.610, -122.335, 47.610, -122.334)
                + miles(47.610, -122.334, 47.610, -122.333);
        for (final Road road : graph.getRoads()) {
            assertEquals(expected, road.getDistance(), DELTA);
        }
    }

    @Test
    void testRoadIdsAreUniqueAndStartAtZero() throws IOException {
        final MapGraph graph = load(crossingStreets());
        final Set<Integer> ids = new HashSet<>();
        for (final Road road : graph.getRoads()) {
            assertTrue(ids.add(road.getId()), "duplicate road ID " + road.getId());
        }
        assertTrue(ids.contains(0));
    }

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

    @Test
    void testShapeUsesZoom() throws IOException {
        final Road at17 = roadFrom(OsmMapLoader.load(stream(mainStreet()), 17), "Main Street");
        final Road at18 = roadFrom(OsmMapLoader.load(stream(mainStreet()), 18), "Main Street");
        final int width17 = at17.getShape().get(2)[0] - at17.getShape().get(0)[0];
        final int width18 = at18.getShape().get(2)[0] - at18.getShape().get(0)[0];
        assertEquals(2 * width17, width18, 1);
    }

    @Test
    void testCrossingStreets() throws IOException {
        final MapGraph graph = load(crossingStreets());
        assertEquals(5, intersectionIds(graph).size());
        assertEquals(8, roads(graph).size());
        assertTrue(intersectionIds(graph).contains("Main Street & Pike Street"));
    }

    @Test
    void testIntersectionsInAlphabeticalOrder() throws IOException {
        final List<String> ids = intersectionIds(load(crossingStreets()));
        final List<String> sorted = new ArrayList<>(ids);
        sorted.sort(null);
        assertEquals(sorted, ids);
    }

    @Test
    void testIntersectionNamesAreUnique() throws IOException {
        final List<String> ids = intersectionIds(load(crossingStreets()));
        assertEquals(ids.size(), new HashSet<>(ids).size());
    }

    @Test
    void testEveryRoadConnectsKnownIntersections() throws IOException {
        final MapGraph graph = load(crossingStreets());
        final List<String> ids = intersectionIds(graph);
        for (final Road road : graph.getRoads()) {
            assertTrue(ids.contains(road.getStart()));
            assertTrue(ids.contains(road.getEnd()));
        }
    }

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

    @Test
    void testWayWithOneNodeIgnored() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "residential", "name", "Main Street"),
                way(101, nodes(2), "highway", "residential", "name", "Stub"));
        assertEquals(2, roads(load(xml)).size());
    }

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

    @Test
    void testMissingNodeSplitsWay() throws IOException {
        // Node 9 is never defined, so the way is cut there.
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2, 9), "highway", "residential", "name", "Main Street"));
        assertEquals(2, roads(load(xml)).size());
    }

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

    @Test
    void testSingleOneWayStreetHasNoRoads() {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "residential", "oneway", "yes"));
        assertThrows(IOException.class, () -> load(xml));
    }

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

    @Test
    void testMotorwayIsOneWayWithoutTag() {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.612, -122.335),
                way(100, nodes(1, 2), "highway", "motorway", "ref", "I 5"));
        assertThrows(IOException.class, () -> load(xml));
    }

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

    /** One two-node way with the given tags. */
    private static Road singleRoad(final String... theTags) throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), theTags));
        return roads(load(xml)).get(0);
    }

    @Test
    void testDefaultSpeeds() throws IOException {
        assertEquals(25.0, singleRoad("highway", "residential").getSpeedLimit(), DELTA);
        assertEquals(30.0, singleRoad("highway", "primary").getSpeedLimit(), DELTA);
        assertEquals(45.0, singleRoad("highway", "trunk").getSpeedLimit(), DELTA);
        assertEquals(15.0, singleRoad("highway", "living_street").getSpeedLimit(), DELTA);
    }

    @Test
    void testMaxspeedMph() throws IOException {
        assertEquals(35.0, singleRoad("highway", "residential", "maxspeed", "35 mph")
                .getSpeedLimit(), DELTA);
        assertEquals(35.0, singleRoad("highway", "residential", "maxspeed", " 35MPH ")
                .getSpeedLimit(), DELTA);
    }

    @Test
    void testMaxspeedKmh() throws IOException {
        assertEquals(50 * 0.621371, singleRoad("highway", "residential", "maxspeed", "50")
                .getSpeedLimit(), DELTA);
    }

    @Test
    void testBadMaxspeedUsesDefault() throws IOException {
        assertEquals(25.0, singleRoad("highway", "residential", "maxspeed", "fast")
                .getSpeedLimit(), DELTA);
        assertEquals(25.0, singleRoad("highway", "residential", "maxspeed", "0")
                .getSpeedLimit(), DELTA);
        assertEquals(25.0, singleRoad("highway", "residential", "maxspeed", "-10 mph")
                .getSpeedLimit(), DELTA);
    }

    @Test
    void testNameIsTrimmed() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "residential", "name", "  Main Street  "));
        assertEquals(List.of("Main Street", "Main Street (2)"), intersectionIds(load(xml)));
    }

    @Test
    void testRefUsedWhenNoName() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "primary", "ref", "SR 99"));
        assertEquals(List.of("SR 99", "SR 99 (2)"), intersectionIds(load(xml)));
    }

    @Test
    void testBlankNameUsesRef() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "primary", "name", "  ", "ref", "SR 99"));
        assertEquals(List.of("SR 99", "SR 99 (2)"), intersectionIds(load(xml)));
    }

    @Test
    void testKindUsedWhenNoNameOrRef() throws IOException {
        final String xml = osm(
                node(1, 47.610, -122.335),
                node(2, 47.610, -122.334),
                way(100, nodes(1, 2), "highway", "living_street"));
        assertEquals(List.of("Living street", "Living street (2)"),
                intersectionIds(load(xml)));
    }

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

    @Test
    void testIntersectionsConnectedToTheirRoads() throws IOException {
        final MapGraph graph = load(crossingStreets());
        for (final Intersection intersection : graph.getIntersections()) {
            assertFalse(intersection.getRoadsConnected().isEmpty());
            assertFalse(graph.getRoute(intersection).isEmpty());
        }
    }
}
