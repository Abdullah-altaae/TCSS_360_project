package model;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * Loads a city map from an OpenStreetMap (OSM) XML file, such as one exported
 * from openstreetmap.org.
 *
 * <p>Only roads a car can drive on are kept. A road is split wherever it meets
 * another road, and each piece becomes one {@link Road} (two for a two-way
 * street). The meeting points become {@link Intersection}s, named after the
 * streets that meet there, for example "4th Avenue &amp; Pike Street".</p>
 *
 * <p>Only the largest group of intersections that can all reach each other is
 * kept, so a route exists between any two intersections on the loaded map.
 * Intersections are added in alphabetical order, and every road keeps its real
 * shape (see {@link Road#getShape()}) so the view can draw curves.</p>
 *
 * @author Abdullah Altaae
 * @version 29 November 2026
 */
public final class OsmMapLoader {

    /** The zoom level used to turn latitude and longitude into map coordinates. */
    public static final int DEFAULT_ZOOM = 17;

    /** Default speed limits, in mph, for each kind of road we keep. */
    private static final Map<String, Double> DEFAULT_SPEEDS = Map.ofEntries(
            Map.entry("motorway", 60.0),
            Map.entry("motorway_link", 35.0),
            Map.entry("trunk", 45.0),
            Map.entry("trunk_link", 30.0),
            Map.entry("primary", 30.0),
            Map.entry("primary_link", 25.0),
            Map.entry("secondary", 30.0),
            Map.entry("secondary_link", 25.0),
            Map.entry("tertiary", 25.0),
            Map.entry("tertiary_link", 25.0),
            Map.entry("unclassified", 25.0),
            Map.entry("residential", 25.0),
            Map.entry("living_street", 15.0));

    /** Miles per kilometer, for maxspeed tags given in km/h. */
    private static final double MILES_PER_KM = 0.621371;

    /** Placed between street names in an intersection name. */
    private static final String NAME_SEPARATOR = " & ";

    /** Prevents instantiation; use the static load methods. */
    private OsmMapLoader() {
    }

    /**
     * Loads a map from an OSM XML file at the default zoom level.
     *
     * @param theFile the OSM file
     * @return the map
     * @throws NullPointerException if theFile is null
     * @throws IOException if the file cannot be read, is not valid OSM XML,
     *                     has no {@code <bounds>} element or has no drivable roads
     */
    public static MapGraph load(final Path theFile) throws IOException {
        Objects.requireNonNull(theFile, "file must not be null");
        try (InputStream in = Files.newInputStream(theFile)) {
            return load(in, DEFAULT_ZOOM);
        }
    }

    /**
     * Loads a map from OSM XML. The stream is read but not closed.
     *
     * @param theInput the OSM XML
     * @param theZoom the zoom level used for map coordinates, from 0 to 22
     * @return the map
     * @throws NullPointerException if theInput is null
     * @throws IllegalArgumentException if theZoom is out of range
     * @throws IOException if the input is not valid OSM XML, has no
     *                     {@code <bounds>} element or has no drivable roads
     */
    public static MapGraph load(final InputStream theInput, final int theZoom)
            throws IOException {
        Objects.requireNonNull(theInput, "input must not be null");
        final OsmData data = parse(theInput);
        if (data.myBounds == null) {
            throw new IOException("the OSM file has no <bounds> element");
        }
        final MapGraph graph = build(data, theZoom);
        if (graph.getRoads().isEmpty()) {
            throw new IOException("the OSM file has no drivable roads");
        }
        return graph;
    }

    // ------------------------------------------------------------------
    // Parsing
    // ------------------------------------------------------------------

    /**
     * Reads the bounds, every node's position and every drivable way.
     *
     * @param theInput the OSM XML
     * @return the data read
     * @throws IOException if the XML cannot be read
     */
    private static OsmData parse(final InputStream theInput) throws IOException {
        final OsmData data = new OsmData();
        final XMLInputFactory factory = XMLInputFactory.newInstance();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        try {
            final XMLStreamReader reader = factory.createXMLStreamReader(theInput);
            OsmWay way = null;
            while (reader.hasNext()) {
                final int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    switch (reader.getLocalName()) {
                        case "bounds" -> data.myBounds = new double[] {
                                number(reader, "minlat"), number(reader, "minlon"),
                                number(reader, "maxlat"), number(reader, "maxlon")};
                        case "node" -> data.myNodes.put(
                                Long.parseLong(reader.getAttributeValue(null, "id")),
                                new double[] {number(reader, "lat"), number(reader, "lon")});
                        case "way" -> way = new OsmWay();
                        case "nd" -> {
                            if (way != null) {
                                way.myNodeIds.add(
                                        Long.parseLong(reader.getAttributeValue(null, "ref")));
                            }
                        }
                        case "tag" -> {
                            if (way != null) {
                                way.myTags.put(reader.getAttributeValue(null, "k"),
                                        reader.getAttributeValue(null, "v"));
                            }
                        }
                        default -> { }
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT
                        && "way".equals(reader.getLocalName())) {
                    if (way != null && isDrivable(way)) {
                        data.myWays.add(way);
                    }
                    way = null;
                }
            }
            reader.close();
        } catch (final XMLStreamException | NumberFormatException ex) {
            throw new IOException("could not read the OSM file: " + ex.getMessage(), ex);
        }
        return data;
    }

    /**
     * Reads a decimal attribute.
     *
     * @param theReader the reader positioned on an element
     * @param theName the attribute name
     * @return the attribute's value
     * @throws NumberFormatException if the attribute is missing or not a number
     */
    private static double number(final XMLStreamReader theReader, final String theName) {
        final String value = theReader.getAttributeValue(null, theName);
        if (value == null) {
            throw new NumberFormatException("missing attribute " + theName);
        }
        return Double.parseDouble(value);
    }

    /**
     * Returns whether a car can drive on a way: it is a kind of road we keep,
     * it is not private or closed, it is not a reversible lane and it has at
     * least two nodes.
     *
     * @param theWay the way
     * @return true if a car can drive on it
     */
    private static boolean isDrivable(final OsmWay theWay) {
        final String highway = theWay.myTags.get("highway");
        if (highway == null || !DEFAULT_SPEEDS.containsKey(highway)) {
            return false;
        }
        final String access = theWay.myTags.getOrDefault("access", "yes");
        final String oneway = theWay.myTags.getOrDefault("oneway", "no");
        return !"no".equals(access) && !"private".equals(access)
                && !"reversible".equals(oneway) && theWay.myNodeIds.size() >= 2;
    }

    // ------------------------------------------------------------------
    // Building the graph
    // ------------------------------------------------------------------

    /**
     * Turns the parsed ways into intersections and roads.
     *
     * @param theData the parsed OSM data
     * @param theZoom the zoom level for map coordinates
     * @return the map
     */
    private static MapGraph build(final OsmData theData, final int theZoom) {
        final double[] bounds = theData.myBounds;
        final GeoProjection projection = new GeoProjection(bounds[2], bounds[1], theZoom);

        final List<WayPiece> pieces = splitAtBounds(theData);
        final List<Stretch> stretches =
                mergePassThroughNodes(splitAtIntersections(theData, pieces));
        final Set<Long> kept = largestConnectedGroup(stretches);
        final Map<Long, String> names = nameIntersections(pieces, kept);

        final List<Map.Entry<Long, String>> sorted = new ArrayList<>(names.entrySet());
        sorted.sort(Map.Entry.comparingByValue());
        final MapGraph graph = new MapGraph();
        for (final Map.Entry<Long, String> entry : sorted) {
            final int[] point = toPoint(theData, projection, entry.getKey());
            graph.addIntersection(new Intersection(entry.getValue(), point[0], point[1], false));
        }

        int nextId = 0;
        for (final Stretch stretch : stretches) {
            if (!kept.contains(stretch.from()) || !kept.contains(stretch.to())) {
                continue;
            }
            final String from = names.get(stretch.from());
            final String to = names.get(stretch.to());
            final List<int[]> shape = new ArrayList<>();
            for (final long id : stretch.nodeIds()) {
                shape.add(toPoint(theData, projection, id));
            }
            final Road forward = new Road(nextId++, from, to, stretch.miles(), stretch.speed());
            forward.setShape(shape);
            graph.addRoad(forward);
            if (stretch.twoWay()) {
                final List<int[]> reversed = new ArrayList<>(shape);
                Collections.reverse(reversed);
                final Road backward = new Road(nextId++, to, from, stretch.miles(),
                        stretch.speed());
                backward.setShape(reversed);
                graph.addRoad(backward);
            }
        }
        return graph;
    }

    /**
     * Splits every way into pieces that stay inside the bounds box. A way that
     * leaves the box and comes back becomes two pieces.
     *
     * @param theData the parsed OSM data
     * @return the pieces with at least two nodes
     */
    private static List<WayPiece> splitAtBounds(final OsmData theData) {
        final List<WayPiece> pieces = new ArrayList<>();
        for (final OsmWay way : theData.myWays) {
            List<Long> current = new ArrayList<>();
            for (final long id : way.myNodeIds) {
                final double[] position = theData.myNodes.get(id);
                if (position != null && inside(position, theData.myBounds)) {
                    current.add(id);
                } else {
                    addPiece(pieces, way, current);
                    current = new ArrayList<>();
                }
            }
            addPiece(pieces, way, current);
        }
        return pieces;
    }

    /**
     * Splits the pieces into stretches that run from one intersection to the
     * next. A node is an intersection if it is the end of a piece or is shared
     * by more than one piece.
     *
     * @param theData the parsed OSM data
     * @param thePieces the way pieces
     * @return the stretches
     */
    private static List<Stretch> splitAtIntersections(final OsmData theData,
                                                      final List<WayPiece> thePieces) {
        final Map<Long, Integer> uses = new HashMap<>();
        for (final WayPiece piece : thePieces) {
            for (final long id : piece.nodeIds()) {
                uses.merge(id, 1, Integer::sum);
            }
            uses.merge(piece.nodeIds().get(0), 1, Integer::sum);
            uses.merge(piece.nodeIds().get(piece.nodeIds().size() - 1), 1, Integer::sum);
        }

        final List<Stretch> stretches = new ArrayList<>();
        for (final WayPiece piece : thePieces) {
            final boolean twoWay = !isOneWay(piece.way());
            final double speed = speedLimit(piece.way());
            List<Long> nodes = new ArrayList<>();
            nodes.add(piece.nodeIds().get(0));
            double miles = 0;
            for (int i = 1; i < piece.nodeIds().size(); i++) {
                final double[] a = theData.myNodes.get(piece.nodeIds().get(i - 1));
                final long id = piece.nodeIds().get(i);
                final double[] b = theData.myNodes.get(id);
                miles += GeoProjection.distanceMiles(a[0], a[1], b[0], b[1]);
                nodes.add(id);
                if (uses.get(id) > 1 && id != nodes.get(0) && miles > 0) {
                    stretches.add(new Stretch(nodes.get(0), id, nodes, twoWay, miles, speed));
                    nodes = new ArrayList<>();
                    nodes.add(id);
                    miles = 0;
                }
            }
        }
        return stretches;
    }

    /**
     * Joins stretches that meet at a node where no other road meets, for
     * example where OpenStreetMap splits one street into two ways because its
     * speed limit or name changes. Such a node is not a real intersection, so
     * the two stretches become one. One-way stretches are only joined when the
     * first leads into the second. The joined stretch keeps the same total
     * travel time at the speed limit.
     *
     * @param theStretches the stretches between nodes shared by ways
     * @return the stretches between real intersections
     */
    private static List<Stretch> mergePassThroughNodes(final List<Stretch> theStretches) {
        final Set<Stretch> remaining = new java.util.LinkedHashSet<>(theStretches);
        final Map<Long, List<Stretch>> touching = new HashMap<>();
        for (final Stretch stretch : theStretches) {
            touch(touching, stretch, true);
        }
        final List<Long> nodes = new ArrayList<>(touching.keySet());
        for (final Long node : nodes) {
            final List<Stretch> both = touching.get(node);
            if (both.size() != 2 || both.get(0) == both.get(1)) {
                continue;
            }
            final Stretch joined = join(both.get(0), both.get(1), node);
            if (joined != null) {
                for (final Stretch old : List.copyOf(both)) {
                    remaining.remove(old);
                    touch(touching, old, false);
                }
                remaining.add(joined);
                touch(touching, joined, true);
            }
        }
        return new ArrayList<>(remaining);
    }

    /**
     * Records or forgets that a stretch touches its two end nodes.
     *
     * @param theTouching the stretches touching each node
     * @param theStretch the stretch
     * @param theAdd true to record it, false to forget it
     */
    private static void touch(final Map<Long, List<Stretch>> theTouching,
                              final Stretch theStretch, final boolean theAdd) {
        for (final long node : new long[] {theStretch.from(), theStretch.to()}) {
            final List<Stretch> list = theTouching.computeIfAbsent(node, key -> new ArrayList<>());
            if (theAdd) {
                list.add(theStretch);
            } else {
                list.remove(theStretch);
            }
        }
    }

    /**
     * Joins two stretches that meet at a node into one, or returns null if
     * they cannot be joined: one is two-way and the other one-way, both
     * one-way stretches point into (or out of) the node, or the result would
     * start and end at the same node.
     *
     * @param theA one stretch
     * @param theB the other stretch
     * @param theNode the node where they meet
     * @return the joined stretch, or null
     */
    private static Stretch join(final Stretch theA, final Stretch theB, final long theNode) {
        if (theA.twoWay() != theB.twoWay()) {
            return null;
        }
        Stretch first = theA.to() == theNode ? theA : theB;
        Stretch second = first == theA ? theB : theA;
        if (first.to() != theNode && first.twoWay()) {
            first = reverse(first);
        }
        if (second.from() != theNode && second.twoWay()) {
            second = reverse(second);
        }
        if (first.to() != theNode || second.from() != theNode || first.from() == second.to()) {
            return null;
        }
        final List<Long> nodeIds = new ArrayList<>(first.nodeIds());
        nodeIds.addAll(second.nodeIds().subList(1, second.nodeIds().size()));
        final double miles = first.miles() + second.miles();
        final double hours = first.miles() / first.speed() + second.miles() / second.speed();
        return new Stretch(first.from(), second.to(), nodeIds, first.twoWay(), miles,
                miles / hours);
    }

    /**
     * Returns a two-way stretch running in the opposite direction.
     *
     * @param theStretch the stretch
     * @return the reversed stretch
     */
    private static Stretch reverse(final Stretch theStretch) {
        final List<Long> nodeIds = new ArrayList<>(theStretch.nodeIds());
        Collections.reverse(nodeIds);
        return new Stretch(theStretch.to(), theStretch.from(), nodeIds, theStretch.twoWay(),
                theStretch.miles(), theStretch.speed());
    }

    /**
     * Finds the largest group of intersections that can all reach each other,
     * following one-way streets in their direction (the largest strongly
     * connected component, found with Kosaraju's algorithm).
     *
     * @param theStretches the stretches between intersections
     * @return the OSM node IDs of the intersections in the largest group
     */
    private static Set<Long> largestConnectedGroup(final List<Stretch> theStretches) {
        final Map<Long, List<Long>> forward = new LinkedHashMap<>();
        final Map<Long, List<Long>> backward = new LinkedHashMap<>();
        for (final Stretch stretch : theStretches) {
            addEdge(forward, backward, stretch.from(), stretch.to());
            if (stretch.twoWay()) {
                addEdge(forward, backward, stretch.to(), stretch.from());
            }
        }

        final Deque<Long> finished = new ArrayDeque<>();
        final Set<Long> visited = new HashSet<>();
        for (final Long start : forward.keySet()) {
            if (visited.add(start)) {
                final Deque<Long> stack = new ArrayDeque<>();
                final Deque<Iterator<Long>> next = new ArrayDeque<>();
                stack.push(start);
                next.push(forward.get(start).iterator());
                while (!stack.isEmpty()) {
                    if (next.peek().hasNext()) {
                        final Long neighbor = next.peek().next();
                        if (visited.add(neighbor)) {
                            stack.push(neighbor);
                            next.push(forward.get(neighbor).iterator());
                        }
                    } else {
                        finished.push(stack.pop());
                        next.pop();
                    }
                }
            }
        }
        final Set<Long> assigned = new HashSet<>();
        Set<Long> largest = Set.of();
        for (final Long start : finished) {
            if (assigned.add(start)) {
                final Set<Long> group = new HashSet<>();
                final Deque<Long> stack = new ArrayDeque<>();
                stack.push(start);
                while (!stack.isEmpty()) {
                    final Long node = stack.pop();
                    group.add(node);
                    for (final Long neighbor : backward.get(node)) {
                        if (assigned.add(neighbor)) {
                            stack.push(neighbor);
                        }
                    }
                }
                if (group.size() > largest.size()) {
                    largest = group;
                }
            }
        }
        return largest;
    }

    /**
     * Adds a one-way edge to the forward graph and its reverse to the
     * backward graph, making sure both ends are in both graphs.
     *
     * @param theForward the forward graph
     * @param theBackward the reversed graph
     * @param theFrom where the edge starts
     * @param theTo where the edge ends
     */
    private static void addEdge(final Map<Long, List<Long>> theForward,
                                final Map<Long, List<Long>> theBackward,
                                final long theFrom, final long theTo) {
        theForward.computeIfAbsent(theFrom, key -> new ArrayList<>()).add(theTo);
        theForward.computeIfAbsent(theTo, key -> new ArrayList<>());
        theBackward.computeIfAbsent(theTo, key -> new ArrayList<>()).add(theFrom);
        theBackward.computeIfAbsent(theFrom, key -> new ArrayList<>());
    }

    /**
     * Names each kept intersection after the streets that meet there, such as
     * "4th Avenue &amp; Pike Street". An intersection on one street only is
     * named after that street. Names that would repeat get " (2)", " (3)" and
     * so on, because intersection names must be unique.
     *
     * @param thePieces the way pieces
     * @param theKept the OSM node IDs of the intersections to name
     * @return the name of each kept intersection, by OSM node ID
     */
    private static Map<Long, String> nameIntersections(final List<WayPiece> thePieces,
                                                       final Set<Long> theKept) {
        final Map<Long, Set<String>> streets = new LinkedHashMap<>();
        for (final WayPiece piece : thePieces) {
            final String street = streetName(piece.way());
            for (final long id : piece.nodeIds()) {
                if (theKept.contains(id)) {
                    streets.computeIfAbsent(id, key -> new TreeSet<>()).add(street);
                }
            }
        }

        final Map<Long, String> names = new LinkedHashMap<>();
        final Map<String, Integer> timesUsed = new HashMap<>();
        for (final Map.Entry<Long, Set<String>> entry : streets.entrySet()) {
            final List<String> streetNames = new ArrayList<>(entry.getValue());
            final String base = String.join(NAME_SEPARATOR,
                    streetNames.subList(0, Math.min(2, streetNames.size())));
            final int count = timesUsed.merge(base, 1, Integer::sum);
            names.put(entry.getKey(), count == 1 ? base : base + " (" + count + ")");
        }
        return names;
    }

    /**
     * Returns a readable name for a way: its name tag, else its route number
     * (ref tag, such as "I 5"), else its kind of road, such as "Motorway link".
     *
     * @param theWay the way
     * @return the street name
     */
    private static String streetName(final OsmWay theWay) {
        final String name = theWay.myTags.get("name");
        if (name != null && !name.isBlank()) {
            return name.trim();
        }
        final String ref = theWay.myTags.get("ref");
        if (ref != null && !ref.isBlank()) {
            return ref.trim();
        }
        final String kind = theWay.myTags.get("highway").replace('_', ' ');
        return Character.toUpperCase(kind.charAt(0)) + kind.substring(1);
    }

    /**
     * Returns a way's speed limit in mph: its maxspeed tag if it can be read
     * ("25 mph", or a plain number in km/h), else the default for its kind of road.
     *
     * @param theWay the way
     * @return the speed limit, in mph
     */
    private static double speedLimit(final OsmWay theWay) {
        final double fallback = DEFAULT_SPEEDS.get(theWay.myTags.get("highway"));
        final String tag = theWay.myTags.get("maxspeed");
        if (tag == null) {
            return fallback;
        }
        try {
            final String value = tag.trim().toLowerCase();
            final double speed = value.endsWith("mph")
                    ? Double.parseDouble(value.substring(0, value.length() - 3).trim())
                    : Double.parseDouble(value) * MILES_PER_KM;
            return speed > 0 ? speed : fallback;
        } catch (final NumberFormatException ex) {
            return fallback;
        }
    }

    /**
     * Returns a node's position as map coordinates.
     *
     * @param theData the parsed OSM data
     * @param theProjection the projection to use
     * @param theId the OSM node ID
     * @return {x, y}
     */
    private static int[] toPoint(final OsmData theData, final GeoProjection theProjection,
                                 final long theId) {
        final double[] position = theData.myNodes.get(theId);
        return new int[] {(int) Math.round(theProjection.toX(position[1])),
                (int) Math.round(theProjection.toY(position[0]))};
    }

    /**
     * Adds a piece of a way if it has at least two nodes.
     *
     * @param thePieces the list to add to
     * @param theWay the way the piece comes from
     * @param theNodes the piece's node IDs
     */
    private static void addPiece(final List<WayPiece> thePieces, final OsmWay theWay,
                                 final List<Long> theNodes) {
        if (theNodes.size() >= 2) {
            thePieces.add(new WayPiece(theWay, theNodes));
        }
    }

    /**
     * Returns whether a position is inside the bounds box.
     *
     * @param thePosition {latitude, longitude}
     * @param theBounds {minlat, minlon, maxlat, maxlon}
     * @return true if the position is inside
     */
    private static boolean inside(final double[] thePosition, final double[] theBounds) {
        return thePosition[0] >= theBounds[0] && thePosition[0] <= theBounds[2]
                && thePosition[1] >= theBounds[1] && thePosition[1] <= theBounds[3];
    }

    /**
     * Returns whether a way is one-way: tagged oneway=yes, or a motorway.
     *
     * @param theWay the way
     * @return true if cars may only drive it in node order
     */
    private static boolean isOneWay(final OsmWay theWay) {
        return "yes".equals(theWay.myTags.get("oneway"))
                || "motorway".equals(theWay.myTags.get("highway"));
    }

    /** Everything read from the OSM file. */
    private static final class OsmData {
        /** {minlat, minlon, maxlat, maxlon}, or null if the file had none. */
        private double[] myBounds;

        /** Each node's {latitude, longitude}, by node ID. */
        private final Map<Long, double[]> myNodes = new HashMap<>();

        /** The drivable ways. */
        private final List<OsmWay> myWays = new ArrayList<>();

        /** Creates an empty OsmData with no bounds, nodes or ways. */
        private OsmData() {
        }
    }

    /** One OSM way: its node IDs in order and its tags. */
    private static final class OsmWay {
        /** The node IDs, in order. */
        private final List<Long> myNodeIds = new ArrayList<>();

        /** The tags, such as highway, name, oneway and maxspeed. */
        private final Map<String, String> myTags = new HashMap<>();

        /** Creates a way with no nodes and no tags. */
        private OsmWay() {
        }
    }

    /**
     * A stretch of road between two intersections.
     *
     * @param from the OSM node ID where it starts
     * @param to the OSM node ID where it ends
     * @param nodeIds every OSM node along it, in order, including both ends
     * @param twoWay whether cars may drive it in both directions
     * @param miles its length, in miles
     * @param speed its speed limit, in mph
     */
    private record Stretch(long from, long to, List<Long> nodeIds, boolean twoWay,
                           double miles, double speed) { }

    /**
     * Part of a way that lies inside the bounds box.
     *
     * @param way the way it comes from
     * @param nodeIds its node IDs, in order
     */
    private record WayPiece(OsmWay way, List<Long> nodeIds) { }
}