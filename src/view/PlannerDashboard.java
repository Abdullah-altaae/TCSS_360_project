package view;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.sql.SQLException;
import java.util.*;

import javax.swing.*;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreeSelectionModel;

import controller.PlannerController;
import controller.PlannerController.SafetyReport;
import model.*;
/**
 * The main window of the Self-Driving Car Route Planner (the view in MVC).
 * <p>
 * The dashboard contains a menu bar (File and Help), a route input form for
 * choosing start and end intersections, a map panel that draws the city graph
 * and highlights the planned route, and a safety log area for messages.
 * </p>
 * <p>
 * User actions are passed to the {@link PlannerController}, which talks to
 * the model and calls {@link #showRoute(List)}, {@link #showSafetyReport}
 * or {@link #showError(String)} with the result. The dashboard only reads
 * the map to draw it.
 * </p>
 * <p>
 * Map colors: blue is the route, orange marks hazards, red marks blocked
 * roads and intersections, a dashed green line shows a safer
 * alternative route, and a purple ring marks the intersection last chosen
 * in Route Input or the Simulation panel. A purple outline marks the road
 * chosen in the Simulation panel while that panel has the focus.
 * </p>
 *
 * @author Anjana Virani
 * @version 11 December 2026
 */
public class PlannerDashboard extends JFrame {

    /** Default width of the window in pixels. */
    private static final int WINDOW_WIDTH = 1100;

    /** Default height of the window in pixels. */
    private static final int WINDOW_HEIGHT = 680;

    /** Color used for hazards and the MODERATE rating. */
    private static final Color HAZARD_COLOR = new Color(245, 140, 0);

    /** Color used for the safer alternative route and the SAFE rating. */
    private static final Color SAFE_COLOR = new Color(20, 150, 60);

    /** Number of minutes in one hour. */
    private static final double MINUTES_PER_HOUR = 60.0;

    /** Text of the placeholder row shown under a route until its runs are loaded. */
    private static final String LOADING = "Loading...";

    /** How many lines of text the safety log shows at first. */
    private static final int LOG_ROWS = 6;

    /** Sets how wide the Start and End drop-downs are. */
    private static final String COMBO_WIDTH_TEXT = "5th Avenue South & South Jackson St";

    /** The city map displayed by this dashboard. */
    private final MapGraph map;

    /** The controller that handles user actions. */
    private final PlannerController controller;

    /** Drop-down list of possible start intersections. */
    private JComboBox<String> startBox;

    /** Drop-down list of possible end intersections. */
    private JComboBox<String> endBox;

    /** Label that shows the current route's safety rating. */
    private JLabel mySafetyLabel;

    /** Button that switches to the next route between the same start and end. */
    private JButton mySwitchRouteButton;

    /** Label that shows which route option is shown, like "Route 1 of 3". */
    private JLabel myRouteOptionLabel;

    /** Text area that shows route details, hazards and errors. */
    private JTextArea logArea;

    /** Panel that draws the map and the highlighted route. */
    private final MapPanel mapPanel;

    /** Side panel with the weather and condition controls. */
    private final SimulationPanel simulationPanel;

    /**
     * Creates the dashboard window for the given map and controller.
     *
     * @param theMap the city map to display
     * @param theController the controller that handles user actions
     */
    public PlannerDashboard(final MapGraph theMap, final PlannerController theController) {
        super("Self-Driving Car Route Planner");
        map = theMap;
        controller = theController;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setJMenuBar(buildMenuBar());
        setLayout(new BorderLayout(8, 8));

        mapPanel = new MapPanel();
        simulationPanel = new SimulationPanel(controller);
        add(buildInputPanel(), BorderLayout.NORTH);
        add(buildMapAndLog(), BorderLayout.CENTER);
        add(simulationPanel, BorderLayout.EAST);

        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setLocationRelativeTo(null);
        // Open full screen so the map has as much room as possible.
        setExtendedState(JFrame.MAXIMIZED_BOTH);
    }

    /**
     * Handles File &gt; Export Route Plan: asks the user where to save the
     * CSV file and passes the choice to the controller. The suggested file
     * name uses the route's start and end, for example "route_A_to_G.csv".
     */
    private void onExportRoute() {
        if (controller.getLastRoute() == null) {
            showError("Plan or load a route before exporting it.");
            return;
        }
        final JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export Route Plan");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files (*.csv)", "csv"));
        chooser.setSelectedFile(new File("route_" + controller.getLastRoute().getStart()
                + "_to_" + controller.getLastRoute().getEnd() + ".csv"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            if (!file.getName().toLowerCase().endsWith(".csv")) {
                file = new File(file.getParentFile(), file.getName() + ".csv");
            }
            controller.handleExportRoute(file.toPath());
        }
    }

    /**
     * Builds the menu bar with File (Save Route, Load Route, Export Route
     * Plan, Exit) and
     * Help (About, Instructions) menus.
     *
     * @return the completed menu bar
     */
    private JMenuBar buildMenuBar() {
        final JMenuBar menuBar = new JMenuBar();

        final JMenu fileMenu = new JMenu("File");
        fileMenu.setMnemonic(KeyEvent.VK_F);

        final JMenuItem saveItem = new JMenuItem("Save Route");
        saveItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S,
                InputEvent.CTRL_DOWN_MASK));
        saveItem.addActionListener(theEvent -> controller.handleSaveRoute());

        final JMenuItem loadItem = new JMenuItem("Load Route...");
        loadItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O,
                InputEvent.CTRL_DOWN_MASK));
        loadItem.addActionListener(theEvent -> {
            try {
                showSavedRoutesDialog();
            } catch (final SQLException ex) {
                showError("Could not open saved routes: " + ex.getMessage());
            }
        });

        final JMenuItem exportItem = new JMenuItem("Export Route Plan (CSV)...");
        exportItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_E,
                InputEvent.CTRL_DOWN_MASK));
        exportItem.addActionListener(theEvent -> onExportRoute());

        final JMenuItem exitItem = new JMenuItem("Exit");
        exitItem.addActionListener(theEvent -> {
            dispose();
            System.exit(0);
        });

        fileMenu.add(saveItem);
        fileMenu.add(loadItem);
        fileMenu.add(exportItem);
        fileMenu.addSeparator();
        fileMenu.add(exitItem);

        final JMenu viewMenu = new JMenu("View");
        viewMenu.setMnemonic(KeyEvent.VK_V);
        final JCheckBoxMenuItem carItem = new JCheckBoxMenuItem("Drive Car Along Route", true);
        carItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_D,
                InputEvent.CTRL_DOWN_MASK));
        carItem.addActionListener(theEvent -> mapPanel.setCarShown(carItem.isSelected()));
        viewMenu.add(carItem);

        final JMenuItem resetViewItem = new JMenuItem("Reset Map View");
        resetViewItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_0,
                InputEvent.CTRL_DOWN_MASK));
        resetViewItem.addActionListener(theEvent -> mapPanel.resetView());
        viewMenu.add(resetViewItem);

        final JCheckBoxMenuItem stretchItem =
                new JCheckBoxMenuItem("Stretch Map to Fill Window", true);
        stretchItem.setToolTipText("Turn off to show the map with its real proportions");
        stretchItem.addActionListener(theEvent -> mapPanel.setStretch(stretchItem.isSelected()));
        viewMenu.add(stretchItem);

        final JMenu helpMenu = new JMenu("Help");
        helpMenu.setMnemonic(KeyEvent.VK_H);

        final JMenuItem aboutItem = new JMenuItem("About");
        aboutItem.addActionListener(theEvent -> JOptionPane.showMessageDialog(this,
                "Self-Driving Car Route Planner and Safety Checker\n"
                        + "Team: Abdullah, Felix, Allia, Anjana\n"
                        + "Version: Iteration 6",
                "About", JOptionPane.INFORMATION_MESSAGE));

        final JMenuItem instructionsItem = new JMenuItem("Instructions");
        instructionsItem.addActionListener(theEvent -> JOptionPane.showMessageDialog(this,
                "1. Choose a start intersection.\n"
                        + "2. Choose an end intersection.\n"
                        + "3. Click \"Plan Route\".\n"
                        + "The route is highlighted in blue on the map and its\n"
                        + "details appear in the safety log at the bottom.\n\n"
                        + "Use the Simulation panel on the right to change the\n"
                        + "weather, block intersections or roads, and add traffic.\n"
                        + "The route is planned again after every change.\n\n"
                        + "Every route gets a safety check. Its rating appears\n"
                        + "next to the Plan Route button and hazards are listed\n"
                        + "in the safety log.\n\n"
                        + "Map colors:\n"
                        + "  Blue = your route\n"
                        + "  Orange = hazard (sharp turn, traffic)\n"
                        + "  Red = blocked\n"
                        + "  Dashed green = safer alternative route\n"
                        + "  Purple = intersection last chosen in Route Input\n"
                        + "           or the Simulation panel, and the road\n"
                        + "           chosen in the Simulation panel\n\n"
                        + "File > Save Route (Ctrl+S) saves the current route with\n"
                        + "its conditions, travel times and hazards.\n"
                        + "File > Load Route (Ctrl+O) shows saved routes and loads one.\n"
                        + "File > Export Route Plan (Ctrl+E) saves the route and its\n"
                        + "hazard analysis as a CSV file for Excel or Google Sheets.\n\n"
                        + "A small red car drives along the planned route. It slows\n"
                        + "down on slower roads and roads with traffic.\n"
                        + "View > Drive Car Along Route (Ctrl+D) turns it on or off.\n\n"
                        + "Scroll on the map to zoom in, then drag it to move around.\n"
                        + "The map stops at its edges so it never leaves the screen.\n"
                        + "Click \"Reset View\" on the map, double-click the map, or use\n"
                        + "View > Reset Map View (Ctrl+0) to see the whole map again.\n"
                        + "Drag the bar between the map and the safety log to resize them.\n"
                        + "The map is stretched to fill the window. Turn off\n"
                        + "View > Stretch Map to Fill Window to see its real proportions.",
                "Instructions", JOptionPane.INFORMATION_MESSAGE));

        helpMenu.add(aboutItem);
        helpMenu.add(instructionsItem);

        menuBar.add(fileMenu);
        menuBar.add(viewMenu);
        menuBar.add(helpMenu);
        return menuBar;
    }

    // ------------------------------------------------------------------
    // Load/Delete Menu Creation and EventHandling
    // ------------------------------------------------------------------

    /**
     * Opens the Load Routes window (File &gt; Load Route), which lists every
     * saved route and, under each one, its simulation runs.
     *
     * @throws SQLException if the saved routes cannot be read
     */
    private void showSavedRoutesDialog() throws SQLException {
        final JDialog loadMenu = new JDialog(this, "Load Routes", true);
        final JTree tree = buildTreeModel();
        final JScrollPane scroll = new JScrollPane(tree);
        scroll.setPreferredSize(new Dimension(600, 320));
        loadMenu.add(scroll, BorderLayout.CENTER);
        loadMenu.add(buildSavedRoutesButtons(loadMenu, tree), BorderLayout.SOUTH);
        loadMenu.pack();
        loadMenu.setLocationRelativeTo(this);
        loadMenu.setVisible(true);
    }

    /**
     * Builds the tree of saved routes for the Load Routes window. Each route
     * is a branch; its simulation runs are read from the database only when
     * the branch is opened, so the window opens quickly.
     *
     * @return the tree of saved routes
     * @throws SQLException if the saved routes cannot be read
     */
    private JTree buildTreeModel() throws SQLException {
        final List<RouteSummary> summaries = controller.getRouteSummaries();
        final DefaultMutableTreeNode invisibleRoot = new DefaultMutableTreeNode("HiddenRoot");
        for (RouteSummary route : summaries) {
            DefaultMutableTreeNode branch = new DefaultMutableTreeNode(new RouteItem(route));
            if (route.runCount() > 0) {
                branch.add(new DefaultMutableTreeNode(LOADING));
            }
            invisibleRoot.add(branch);
        }
        final JTree tree = new JTree(invisibleRoot);
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.addTreeWillExpandListener(new TreeWillExpandListener() {
            @Override
            public void treeWillExpand(final TreeExpansionEvent theEvent) {
                final DefaultMutableTreeNode node = (DefaultMutableTreeNode) theEvent.getPath().getLastPathComponent();
                if (node.getUserObject() instanceof RouteItem item && hasPlaceholder(node)) {
                    node.removeAllChildren();
                    try {
                        for (final RunSummary run : controller.getRunSummaries(item.summary().routeId())) {
                            node.add(new DefaultMutableTreeNode(new RunItem(run), false));
                        }
                    } catch (SQLException e) {
                        throw new RuntimeException("Issue Generating RunSummaries: " + e);
                    }
                    ((DefaultTreeModel) tree.getModel()).nodeStructureChanged(node);
                }
            }

            @Override
            public void treeWillCollapse(final TreeExpansionEvent theEvent) {
                // Will do nothing when a route is collapsed.
            }
        });
        return tree;
    }

    /**
     * Returns whether a route node still has only its loading placeholder.
     *
     * @param theNode the route node to check
     * @return true if the node's runs have not been loaded yet
     */
    private static boolean hasPlaceholder(final DefaultMutableTreeNode theNode) {
        return theNode.getChildCount() == 1
                && LOADING.equals(((DefaultMutableTreeNode) theNode.getFirstChild()).getUserObject());
    }

    /**
     * Builds the Load, Delete and Cancel buttons for the saved routes dialog.
     * Load only works on a run; Delete works on a route or a run.
     *
     * @param theDialog the dialog the buttons belong to
     * @param theTree the saved routes tree
     * @return the button panel
     */
    private JPanel buildSavedRoutesButtons(final JDialog theDialog, final JTree theTree) {
        final JButton loadButton = new JButton("Load");
        loadButton.setEnabled(false);
        loadButton.addActionListener(theEvent -> onLoadSelected(theDialog, theTree));

        final JButton deleteButton = new JButton("Delete");
        deleteButton.setEnabled(false);
        deleteButton.addActionListener(theEvent -> onDeleteSelected(theDialog, theTree));

        final JButton cancelButton = new JButton("Cancel");
        cancelButton.addActionListener(theEvent -> theDialog.dispose());

        theTree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
        theTree.addTreeSelectionListener(theEvent -> {
            final Object selected = selectedItem(theTree);
            loadButton.setEnabled(selected instanceof RunItem);
            deleteButton.setEnabled(selected instanceof RouteItem || selected instanceof RunItem);
        });

        final JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        left.add(deleteButton);
        final JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        right.add(cancelButton);
        right.add(loadButton);

        final JPanel panel = new JPanel(new BorderLayout());
        panel.add(left, BorderLayout.WEST);
        panel.add(right, BorderLayout.EAST);
        theDialog.getRootPane().setDefaultButton(loadButton);
        return panel;
    }

    /**
     * Handles the Load button by sending the selected run to the controller
     * and closing the dialog.
     *
     * @param theDialog the saved routes dialog
     * @param theTree the saved routes tree
     */
    private void onLoadSelected(final JDialog theDialog, final JTree theTree) {
        if (selectedItem(theTree) instanceof RunItem run) {
            controller.handleLoadRun(run.summary().simId());
            theDialog.dispose();
        }
    }

    /**
     * Handles the Delete button. Asks the user to confirm, then deletes the
     * selected route or run and removes it from the tree.
     *
     * @param theDialog the saved routes dialog
     * @param theTree the saved routes tree
     */
    private void onDeleteSelected(final JDialog theDialog, final JTree theTree) {
        final DefaultMutableTreeNode node =
                (DefaultMutableTreeNode) theTree.getLastSelectedPathComponent();
        if (node == null) {
            return;
        }
        final String what = node.getUserObject() instanceof RouteItem
                ? "this route and all of its saved runs" : "this saved run";
        final int choice = JOptionPane.showConfirmDialog(theDialog,
                "Delete " + what + "?\n" + node + "\n\nThis cannot be undone.",
                "Confirm Delete", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        final DefaultTreeModel model = (DefaultTreeModel) theTree.getModel();
        if (node.getUserObject() instanceof RouteItem route) {
            if (controller.handleDeleteRoute(route.summary().routeId())) {
                model.removeNodeFromParent(node);
            }
        } else if (node.getUserObject() instanceof RunItem run) {
            final DefaultMutableTreeNode routeNode = (DefaultMutableTreeNode) node.getParent();
            if (controller.handleDeleteRun(run.summary().simId(), run.summary().routeId())) {
                model.removeNodeFromParent(node);
                if (routeNode.getChildCount() == 0) {
                    model.removeNodeFromParent(routeNode);
                } else {
                    final RouteSummary old = ((RouteItem) routeNode.getUserObject()).summary();
                    routeNode.setUserObject(new RouteItem(new RouteSummary(old.routeId(),
                            old.start(), old.end(), old.distance(), old.runCount() - 1)));
                    model.nodeChanged(routeNode);
                }
            }
        }
    }

    /**
     * Returns the item in the selected tree row, or null if no row is selected.
     *
     * @param theTree the saved routes tree
     * @return the selected row's item, or null
     */
    private static Object selectedItem(final JTree theTree) {
        final DefaultMutableTreeNode node =
                (DefaultMutableTreeNode) theTree.getLastSelectedPathComponent();
        return node == null ? null : node.getUserObject();
    }

    /**
     * A route row in the saved routes tree. Keeps the route's summary so its
     * runs can be looked up, and shows a readable label.
     *
     * @param summary the saved route this row shows
     */
    private record RouteItem(RouteSummary summary) {

        @Override
        public String toString() {
            final int runs = summary.runCount();
            return String.format("Route #%d: %s -> %s  (%.1f mi, %d %s)",
                    summary.routeId(), summary.start(), summary.end(),
                    summary.distance(), runs, runs == 1 ? "run" : "runs");
        }
    }

    /**
     * A run row in the saved routes tree. Keeps the run's summary so it can be
     * loaded, and shows a readable label.
     *
     * @param summary the saved run this row shows
     */
    private record RunItem(RunSummary summary) {

        @Override
        public String toString() {
            final int conditions = summary.conditionCount();
            return String.format("Run #%d: %s, rating %d, %.0f -> %.0f min, %d %s, %s",
                    summary.simId(), summary.weather(), summary.safetyRating(),
                    summary.normalTime() * MINUTES_PER_HOUR,
                    summary.simulatedTime() * MINUTES_PER_HOUR,
                    conditions, conditions == 1 ? "condition" : "conditions",
                    formatHazards(summary.hazardTypes()));
        }
    }

    /**
     * Lists hazard types in a fixed order as readable text, for example
     * "hazards: sharp turn, heavy traffic".
     *
     * @param theTypes the hazard types to list
     * @return the readable list, or "no hazards" if there are none
     */
    private static String formatHazards(final Set<Hazard.HazardType> theTypes) {
        if (theTypes.isEmpty()) {
            return "no hazards";
        }
        final StringJoiner joiner = new StringJoiner(", ", "hazards: ", "");
        for (final Hazard.HazardType type : Hazard.HazardType.values()) {
            if (theTypes.contains(type)) {
                joiner.add(type.name().toLowerCase().replace('_', ' '));
            }
        }
        return joiner.toString();
    }

    /**
     * Builds the route input form with start and end drop-downs and a
     * "Plan Route" button.
     *
     * @return the input panel
     */
    private JPanel buildInputPanel() {
        final String[] idArray = controller.getIntersectionNames().toArray(new String[0]);

        startBox = new JComboBox<>(idArray);
        endBox = new JComboBox<>(idArray);
        // Long street names would make the boxes too wide for the row.
        startBox.setPrototypeDisplayValue(COMBO_WIDTH_TEXT);
        endBox.setPrototypeDisplayValue(COMBO_WIDTH_TEXT);
        if (idArray.length > 1) {
            endBox.setSelectedIndex(idArray.length - 1);
        }
        startBox.addActionListener(theEvent -> controller.selectPlannerIntersection(
                (String) startBox.getSelectedItem()));
        endBox.addActionListener(theEvent -> controller.selectPlannerIntersection(
                (String) endBox.getSelectedItem()));

        final JButton planButton = new JButton("Plan Route");
        planButton.addActionListener(theEvent -> onPlanRoute());

        final JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        panel.setBorder(BorderFactory.createTitledBorder("Route Input"));
        panel.add(new JLabel("Start:"));
        panel.add(startBox);
        panel.add(new JLabel("End:"));
        panel.add(endBox);
        panel.add(planButton);

        mySwitchRouteButton = new JButton("Switch Route");
        mySwitchRouteButton.setToolTipText("Show another route between the same start and end");
        mySwitchRouteButton.setEnabled(false);
        mySwitchRouteButton.addActionListener(theEvent -> controller.switchRoute());
        panel.add(mySwitchRouteButton);
        myRouteOptionLabel = new JLabel(" ");
        panel.add(myRouteOptionLabel);

        mySafetyLabel = new JLabel(" ");
        mySafetyLabel.setFont(mySafetyLabel.getFont().deriveFont(Font.BOLD, 14f));
        panel.add(Box.createHorizontalStrut(20));
        panel.add(mySafetyLabel);
        return panel;
    }

    /**
     * Puts the map above the safety log with a divider between them. The map
     * gets all extra space when the window grows, and the user can drag the
     * divider (or click its small arrows) to make the log bigger or hide it.
     *
     * @return the split pane holding the map and the log
     */
    private JSplitPane buildMapAndLog() {
        final JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                mapPanel, buildLogPanel());
        split.setResizeWeight(1.0);
        split.setOneTouchExpandable(true);
        split.setContinuousLayout(true);
        split.setBorder(null);
        return split;
    }

    /**
     * Builds the scrollable safety log / report area.
     *
     * @return the log panel
     */
    private JScrollPane buildLogPanel() {
        logArea = new JTextArea(LOG_ROWS, 60);
        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        logArea.setText("Welcome! Choose a start and end intersection, then click Plan Route.\n");

        final JScrollPane scroll = new JScrollPane(logArea);
        scroll.setBorder(BorderFactory.createTitledBorder("Safety Log / Report"));
        return scroll;
    }

    /**
     * Handles the "Plan Route" button by passing the selected intersections
     * to the controller. The controller checks the input, computes the route
     * and calls back {@link #showRoute(List)} or {@link #showError(String)}.
     */
    private void onPlanRoute() {
        controller.planRoute((String) startBox.getSelectedItem(),
                (String) endBox.getSelectedItem());
    }

    /**
     * Highlights the given route on the map and writes its details
     * (each road, total distance and estimated time) to the log.
     * Travel time is adjusted for the current weather and includes any
     * traffic delay on each road.
     *
     * @param theRoute the ordered list of roads in the route
     */
    public void showRoute(final List<Road> theRoute) {
        mapPanel.setRoute(theRoute);

        double totalDistance = 0;
        final StringBuilder sb = new StringBuilder();
        sb.append("\nRoute from ").append(theRoute.get(0).getStart())
                .append(" to ").append(theRoute.get(theRoute.size() - 1).getEnd())
                .append(" (weather: ").append(controller.getWeather()).append("):\n");

        for (final Road road : theRoute) {
            totalDistance += road.getDistance();
            sb.append(String.format("  %s -> %s  %.2f mi @ %.0f mph%s%s%n",
                    road.getStart(), road.getEnd(), road.getDistance(),
                    road.getSpeedLimit(),
                    road.getTrafficDelay() > 0
                            ? String.format("  +%.0f min traffic",
                            road.getTrafficDelay())
                            : "",
                    road.isBlocked() ? "  (BLOCKED)" : ""));
        }
        sb.append(String.format("Total: %.2f mi%n", totalDistance));
        final double normal = controller.getNormalTime(theRoute) * MINUTES_PER_HOUR;
        final double simulated = controller.getSimulatedTime(theRoute) * MINUTES_PER_HOUR;
        sb.append(String.format("Normal conditions: %.1f min | current conditions: "
                + "%.1f min (%+.1f min)%n", normal, simulated, simulated - normal));

        logArea.append(sb.toString());
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    /**
     * Shows an error message in a dialog and records it in the log.
     *
     * @param theMessage the error message to show
     */
    public void showError(final String theMessage) {
        logArea.append("\nERROR: " + theMessage + "\n");
        JOptionPane.showMessageDialog(this, theMessage, "Error", JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Shows the result of a route's safety check: the rating next to the
     * Plan Route button, the hazards in the safety log and on the map, and
     * a safer alternative route if there is one.
     *
     * @param theReport the safety report from the controller
     */
    public void showSafetyReport(final SafetyReport theReport) {
        mySafetyLabel.setText("Safety: " + theReport.getRating()
                + " (" + theReport.getScore() + "/100)");
        mySafetyLabel.setForeground(ratingColor(theReport.getRating()));

        final StringBuilder sb = new StringBuilder();
        sb.append(String.format("Safety check: %d/100 (%s)%n",
                theReport.getScore(), theReport.getRating()));
        if (theReport.hasHazards()) {
            for (final String warning : theReport.getWarnings()) {
                sb.append("  ! ").append(warning).append('\n');
            }
        } else {
            sb.append("  No hazards found on this route.\n");
        }
        if (theReport.hasAlternative()) {
            final List<Road> alt = theReport.getAlternative();
            sb.append(String.format("  Safer alternative (%d/100): %s",
                    theReport.getAlternativeScore(), alt.get(0).getStart()));
            for (final Road road : alt) {
                sb.append(" -> ").append(road.getEnd());
            }
            sb.append("  (dashed green on the map)\n");
        }
        logArea.append(sb.toString());
        logArea.setCaretPosition(logArea.getDocument().getLength());

        mapPanel.setSafety(theReport.getHazardIntersections(),
                theReport.getHazardRoadIds(), theReport.getAlternative());
    }

    /**
     * Returns the color used to show a safety rating.
     *
     * @param theRating the rating
     * @return green for SAFE, orange for MODERATE, red for UNSAFE
     */
    private static Color ratingColor(final SafetyRating theRating) {
        if (theRating == SafetyRating.SAFE) {
            return SAFE_COLOR;
        } else if (theRating == SafetyRating.MODERATE) {
            return HAZARD_COLOR;
        }
        return Color.RED;
    }

    /**
     * Records an error in the safety log without a pop-up. Used for errors
     * from automatic re-planning, so the user is not interrupted.
     *
     * @param theMessage the error message to record
     */
    public void logError(final String theMessage) {
        logArea.append("\nERROR: " + theMessage + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    /**
     * Records an information message in the safety log.
     *
     * @param theMessage the message to record
     */
    public void showMessage(final String theMessage) {
        logArea.append("\n" + theMessage + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    /**
     * Redraws the map, for example after a road or intersection is blocked.
     */
    public void refreshMap() {
        mapPanel.repaint();
    }

    /**
     * Removes the highlighted route, hazard markers and safety rating.
     */
    public void clearRoute() {
        mapPanel.setRoute(new ArrayList<>());
        mapPanel.setSafety(Set.of(), Set.of(), List.of());
        mySafetyLabel.setText(" ");
    }

    /**
     * Shows which route option is on the map and turns the "Switch Route"
     * button on only when there is another route to switch to.
     *
     * @param theIndex the index of the shown route, starting at 0
     * @param theCount how many routes there are, or 0 if none is planned
     */
    public void showRouteOptions(final int theIndex, final int theCount) {
        mySwitchRouteButton.setEnabled(theCount > 1);
        if (theCount > 1) {
            myRouteOptionLabel.setText("Route " + (theIndex + 1) + " of " + theCount);
        } else if (theCount == 1) {
            myRouteOptionLabel.setText("Only route");
        } else {
            myRouteOptionLabel.setText(" ");
        }
    }

    /**
     * Highlights the selected intersection on the map, or removes the
     * highlight if theId is null.
     *
     * @param theId the name of the selected intersection, or null for none
     */
    public void showSelectedIntersection(final String theId) {
        mapPanel.setSelectedIntersection(theId);
    }

    /**
     * Highlights the selected road on the map, or removes the highlight if
     * theId is null.
     *
     * @param theId the ID of the selected road, or null for none
     */
    public void showSelectedRoad(final Integer theId) {
        mapPanel.setSelectedRoad(theId);
    }

    /**
     * Shows the given weather in the Simulation panel, for example after a
     * saved run is loaded.
     *
     * @param theWeather the weather to show
     */
    public void showWeather(final EnvironmentSimulator.WeatherCondition theWeather) {
        simulationPanel.showWeather(theWeather);
    }

    /**
     * Panel that draws intersections and roads, scaled to fit, and
     * highlights the current route. Blocked intersections and roads are
     * drawn in red, and the selected road and intersection are marked in
     * purple.
     */
    private final class MapPanel extends JPanel {

        /** Margin around the drawing in pixels. */
        private static final int PAD = 20;

        /** Distance of the legend and zoom hint from the panel's left and right edges. */
        private static final int TEXT_MARGIN = 20;

        /** Distance of the legend and zoom hint's text baseline from the panel's bottom. */
        private static final int TEXT_BASELINE = 13;

        /** Diameter of an intersection circle in pixels. */
        private static final int NODE_SIZE = 16;

        /** Diameter of the orange ring around a hazard intersection, in pixels. */
        private static final int RING_SIZE = 30;

        /** Height of the white strip behind the legend, in pixels. */
        private static final int LEGEND_STRIP_HEIGHT = 20;

        /** How much one click of the mouse wheel zooms. */
        private static final double ZOOM_STEP = 1.2;

        /** The smallest zoom: the whole map. */
        private static final double MIN_ZOOM = 1.0;

        /** The largest zoom. */
        private static final double MAX_ZOOM = 20.0;

        /** Maps with more intersections than this only label the route's ends. */
        private static final int LABEL_ALL_LIMIT = 30;

        /** Diameter of an intersection dot on a big map, in pixels. */
        private static final int SMALL_NODE_SIZE = 5;

        /** Diameter of a hazard ring on a big map, in pixels. */
        private static final int SMALL_RING_SIZE = 14;

        /** Diameter of the purple ring around the selected intersection, in pixels. */
        private static final int SELECTED_RING_SIZE = 40;

        /** Diameter of the purple ring around the selected intersection on a big map. */
        private static final int SMALL_SELECTED_RING_SIZE = 26;

        /** How much wider the selected road's purple outline is than the route line. */
        private static final float SELECTED_OUTLINE_EXTRA = 8f;

        /** Pixels per map coordinate across, worked out each time the map is drawn. */
        private double myScaleX = 1.0;

        /** Pixels per map coordinate up and down, worked out each time the map is drawn. */
        private double myScaleY = 1.0;

        /**
         * Whether the map is stretched to fill the panel. When false, the map
         * keeps its real proportions and may leave empty space at the sides.
         */
        private boolean myStretch = true;

        /** Pixel position of map x = 0, so the map is centered. */
        private int myOffsetX = PAD;

        /** Pixel position of map y = 0, so the map is centered. */
        private int myOffsetY = PAD;

        /** How far the user has zoomed in; 1 shows the whole map. */
        private double myZoom = 1.0;

        /** How far the user has dragged the map sideways, in pixels. */
        private double myPanX;

        /** How far the user has dragged the map up or down, in pixels. */
        private double myPanY;

        /** The across scale that fits the whole map in the panel, from the last drawing. */
        private double myFitScaleX = 1.0;

        /** The up-and-down scale that fits the whole map in the panel, from the last drawing. */
        private double myFitScaleY = 1.0;

        /** The smallest x map coordinate of anything drawn, from the last drawing. */
        private int myMinX;

        /** The smallest y map coordinate of anything drawn, from the last drawing. */
        private int myMinY;

        /** How wide the drawn map is in map coordinates, from the last drawing. */
        private int mySpanX = 1;

        /** How tall the drawn map is in map coordinates, from the last drawing. */
        private int mySpanY = 1;

        /** Button in the top-right corner that shows the whole map again. */
        private final JButton myResetButton = new JButton("Reset View");

        /** Where the mouse was during a drag, or null when not dragging. */
        private Point myDragStart;

        /** Color used for the highlighted route. */
        private static final Color ROUTE_COLOR = new Color(30, 110, 230);

        /** Color used for the selected road and intersection. */
        private static final Color SELECTED_COLOR = new Color(150, 60, 200);

        /** The route currently highlighted, or an empty list. */
        private List<Road> myRoute = new ArrayList<>();

        /** Names of intersections marked as hazards. */
        private Set<String> myHazardIntersections = new HashSet<>();

        /** IDs of roads marked as hazards. */
        private Set<Integer> myHazardRoadIds = new HashSet<>();

        /** A safer alternative route drawn dashed, or an empty list. */
        private List<Road> myAlternative = new ArrayList<>();

        /** Name of the selected intersection, or null if none is selected. */
        private String mySelectedIntersectionId;

        /** How long the car takes to drive the whole route, in milliseconds. */
        private static final int CAR_TRIP_MS = 10_000;

        /** How long the car waits at the end before starting again, in milliseconds. */
        private static final int CAR_PAUSE_MS = 1_500;

        /** Time between car animation frames, in milliseconds (about 30 frames a second). */
        private static final int CAR_FRAME_MS = 33;

        /** Length of the car in pixels. */
        private static final int CAR_LENGTH = 22;

        /** Width of the car in pixels. */
        private static final int CAR_WIDTH = 12;

        /** Color of the car's body. */
        private static final Color CAR_COLOR = new Color(220, 30, 40);

        /** Color of the car's windows. */
        private static final Color WINDOW_COLOR = new Color(170, 215, 255);

        /** Timer that moves the car, running only while there is a route to drive. */
        private final javax.swing.Timer myCarTimer = new javax.swing.Timer(CAR_FRAME_MS, theEvent -> repaint());

        /** The x map coordinates of the points the car drives through, in order. */
        private double[] myCarX = new double[0];

        /** The y map coordinates of the points the car drives through, in order. */
        private double[] myCarY = new double[0];

        /** When (milliseconds into the trip) the car reaches each point. */
        private double[] myCarTime = new double[0];

        /** When the car's current trip started (System.currentTimeMillis). */
        private long myCarStart;

        /** Whether the user wants to see the car (View menu). */
        private boolean myCarShown = true;

        /** ID of the selected road, or null if none is selected. */
        private Integer mySelectedRoadId;

        /** Creates the map panel with a white background. */
        MapPanel() {
            super();
            setBackground(Color.WHITE);
            // Small on purpose: the map gets all the room left over after the
            // safety log, so it grows to fill the window.
            setPreferredSize(new Dimension(800, 300));
            setMinimumSize(new Dimension(200, 150));
            setBorder(BorderFactory.createTitledBorder("Map"));
            setLayout(new FlowLayout(FlowLayout.RIGHT, 6, 2));
            myResetButton.setToolTipText("Show the whole map (Ctrl+0)");
            myResetButton.setFocusable(false);
            myResetButton.setEnabled(false);
            myResetButton.addActionListener(theEvent -> resetView());
            add(myResetButton);
            addZoomAndPan();
        }

        /**
         * Zooms back out and centers the map so the whole map fits the panel.
         */
        void resetView() {
            myZoom = 1.0;
            myPanX = 0;
            myPanY = 0;
            myResetButton.setEnabled(false);
            repaint();
        }

        /**
         * Turns stretching on or off and shows the whole map again.
         *
         * @param theStretch true to stretch the map to fill the panel, false
         *                   to keep its real proportions
         */
        void setStretch(final boolean theStretch) {
            myStretch = theStretch;
            resetView();
        }

        /**
         * Sets the current scale from the fitted scale and the user's zoom.
         */
        private void updateScale() {
            myScaleX = myFitScaleX * myZoom;
            myScaleY = myFitScaleY * myZoom;
        }

        /**
         * Limits how far the map can be dragged so it never leaves the panel.
         * When the map is bigger than the panel (zoomed in), its edges can
         * reach the panel's edges but not go past them, so no empty space
         * shows. When it fits inside the panel (zoomed out), it stays
         * centered and cannot be dragged at all.
         */
        private void keepMapOnScreen() {
            myPanX = clamp(myPanX, (mySpanX * myScaleX - availableWidth()) / 2);
            myPanY = clamp(myPanY, (mySpanY * myScaleY - availableHeight()) / 2);
        }

        /**
         * Keeps a pan distance between -theLimit and theLimit, or at 0 if
         * theLimit is negative (the map is smaller than the panel).
         *
         * @param thePan the pan distance, in pixels
         * @param theLimit how far the map may move each way from the center
         * @return the limited pan distance
         */
        private static double clamp(final double thePan, final double theLimit) {
            if (theLimit <= 0) {
                return 0;
            }
            return Math.max(-theLimit, Math.min(theLimit, thePan));
        }

        /**
         * Turns the Reset View button on once the user has zoomed or moved
         * the map, so it is clear there is something to reset.
         */
        private void viewChanged() {
            keepMapOnScreen();
            myResetButton.setEnabled(myZoom != 1.0 || myPanX != 0 || myPanY != 0);
            repaint();
        }

        /**
         * Sets the route to highlight and redraws the map.
         *
         * @param theRoute the route to highlight
         */
        void setRoute(final List<Road> theRoute) {
            myRoute = new ArrayList<>(theRoute);
            buildCarPath();
            repaint();
        }

        /**
         * Turns the car animation on or off and redraws.
         *
         * @param theShown true to show the car driving along the route
         */
        void setCarShown(final boolean theShown) {
            myCarShown = theShown;
            buildCarPath();
            repaint();
        }

        /**
         * Works out the points the car drives through and when it reaches
         * each one, then starts the car from the beginning of the route.
         * Each road gets a share of the trip time based on how long it takes
         * to drive (distance / speed limit, plus traffic delay), so the car
         * slows down on slow or busy roads. Within a road the car moves at
         * an even speed along the road's shape.
         */
        private void buildCarPath() {
            final List<double[]> points = new ArrayList<>();
            final List<Double> roadHours = new ArrayList<>();
            final List<Integer> roadFirstPoint = new ArrayList<>();
            double totalHours = 0;
            for (final Road road : myRoute) {
                final List<double[]> roadPoints = roadPoints(road);
                if (roadPoints.size() < 2) {
                    continue;
                }
                roadFirstPoint.add(points.size());
                points.addAll(roadPoints);
                final double hours = road.getDistance() / Math.max(1.0, road.getSpeedLimit())
                        + road.getTrafficDelay() / MINUTES_PER_HOUR;
                // Every road gets at least a little time so very short roads still show.
                final double share = Math.max(hours, 1e-4);
                roadHours.add(share);
                totalHours += share;
            }
            final int count = points.size();
            myCarX = new double[count];
            myCarY = new double[count];
            myCarTime = new double[count];
            double roadStartMs = 0;
            for (int r = 0; r < roadHours.size(); r++) {
                final int first = roadFirstPoint.get(r);
                final int last = r + 1 < roadFirstPoint.size()
                        ? roadFirstPoint.get(r + 1) - 1 : count - 1;
                final double roadMs = CAR_TRIP_MS * roadHours.get(r) / totalHours;
                double length = 0;
                for (int i = first + 1; i <= last; i++) {
                    length += distance(points.get(i - 1), points.get(i));
                }
                double along = 0;
                for (int i = first; i <= last; i++) {
                    if (i > first) {
                        along += distance(points.get(i - 1), points.get(i));
                    }
                    myCarX[i] = points.get(i)[0];
                    myCarY[i] = points.get(i)[1];
                    myCarTime[i] = roadStartMs
                            + (length > 0 ? roadMs * along / length : roadMs * (i - first)
                            / Math.max(1, last - first));
                }
                roadStartMs += roadMs;
            }
            myCarStart = System.currentTimeMillis();
            if (myCarShown && count >= 2) {
                myCarTimer.start();
            } else {
                myCarTimer.stop();
            }
        }

        /**
         * Returns the points along a road from its start to its end, in map
         * coordinates: the road's shape if it has one, otherwise its two
         * intersections. Returns an empty list if they can't be found.
         *
         * @param theRoad the road
         * @return the road's points in driving order
         */
        private List<double[]> roadPoints(final Road theRoad) {
            final List<double[]> result = new ArrayList<>();
            final List<int[]> shape = theRoad.getShape();
            if (shape.size() >= 2) {
                for (final int[] point : shape) {
                    result.add(new double[] {point[0], point[1]});
                }
                return result;
            }
            final Intersection start = controller.findIntersection(theRoad.getStart());
            final Intersection end = controller.findIntersection(theRoad.getEnd());
            if (start != null && end != null) {
                result.add(new double[] {start.getX(), start.getY()});
                result.add(new double[] {end.getX(), end.getY()});
            }
            return result;
        }

        /**
         * Returns the straight-line distance between two points.
         *
         * @param theA the first point {x, y}
         * @param theB the second point {x, y}
         * @return the distance between them
         */
        private static double distance(final double[] theA, final double[] theB) {
            return Math.hypot(theB[0] - theA[0], theB[1] - theA[1]);
        }

        /**
         * Draws the car where it is right now on its trip, pointing the way
         * it is driving. After the end of the route it waits a moment and
         * starts again from the beginning.
         *
         * @param theG2 the graphics context
         */
        private void drawCar(final Graphics2D theG2) {
            final int count = myCarTime.length;
            if (!myCarShown || count < 2) {
                return;
            }
            long elapsed = System.currentTimeMillis() - myCarStart;
            if (elapsed > CAR_TRIP_MS + CAR_PAUSE_MS) {
                myCarStart = System.currentTimeMillis();
                elapsed = 0;
            }
            // Find the piece of the route the car is on now.
            int i = 1;
            while (i < count - 1 && myCarTime[i] < elapsed) {
                i++;
            }
            final double span = myCarTime[i] - myCarTime[i - 1];
            final double fraction = span > 0
                    ? Math.min(1.0, Math.max(0.0, (elapsed - myCarTime[i - 1]) / span)) : 1.0;
            final double x = myCarX[i - 1] + (myCarX[i] - myCarX[i - 1]) * fraction;
            final double y = myCarY[i - 1] + (myCarY[i] - myCarY[i - 1]) * fraction;
            // Point the car the way it moves on screen, which differs from the
            // map direction when the map is stretched.
            final double angle = Math.atan2((myCarY[i] - myCarY[i - 1]) * myScaleY,
                    (myCarX[i] - myCarX[i - 1]) * myScaleX);

            final Graphics2D g = (Graphics2D) theG2.create();
            g.translate(myOffsetX + x * myScaleX, myOffsetY + y * myScaleY);
            g.rotate(angle);
            final double halfL = CAR_LENGTH / 2.0;
            final double halfW = CAR_WIDTH / 2.0;
            // Wheels.
            g.setColor(Color.BLACK);
            final int wheelL = CAR_LENGTH / 4;
            final int wheelW = 3;
            for (final double wx : new double[] {-halfL + 2, halfL - 2 - wheelL}) {
                g.fill(new RoundRectangle2D.Double(wx, -halfW - 1, wheelL, wheelW, 2, 2));
                g.fill(new RoundRectangle2D.Double(wx, halfW - wheelW + 1, wheelL, wheelW, 2, 2));
            }
            // Body.
            final RoundRectangle2D body = new RoundRectangle2D.Double(-halfL, -halfW,
                    CAR_LENGTH, CAR_WIDTH, 7, 7);
            g.setColor(CAR_COLOR);
            g.fill(body);
            g.setColor(Color.BLACK);
            g.setStroke(new BasicStroke(1.2f));
            g.draw(body);
            // Windshield at the front, rear window at the back.
            g.setColor(WINDOW_COLOR);
            g.fill(new RoundRectangle2D.Double(halfL - 9, -halfW + 2, 4, CAR_WIDTH - 4, 2, 2));
            g.fill(new RoundRectangle2D.Double(-halfL + 3, -halfW + 2.5, 3, CAR_WIDTH - 5, 2, 2));
            // Headlights.
            g.setColor(Color.YELLOW);
            g.fillOval((int) halfL - 3, (int) -halfW + 1, 3, 3);
            g.fillOval((int) halfL - 3, (int) halfW - 4, 3, 3);
            g.dispose();
        }

        /**
         * Sets the hazards and the alternative route to show, and redraws.
         *
         * @param theIntersections names of intersections with hazards
         * @param theRoadIds IDs of roads with hazards
         * @param theAlternative a safer route to draw dashed, or an empty list
         */
        void setSafety(final Set<String> theIntersections, final Set<Integer> theRoadIds,
                       final List<Road> theAlternative) {
            myHazardIntersections = new HashSet<>(theIntersections);
            myHazardRoadIds = new HashSet<>(theRoadIds);
            myAlternative = new ArrayList<>(theAlternative);
            repaint();
        }

        /**
         * Sets the intersection to mark as selected and redraws.
         *
         * @param theId the intersection's name, or null for none
         */
        void setSelectedIntersection(final String theId) {
            mySelectedIntersectionId = theId;
            repaint();
        }

        /**
         * Sets the road to mark as selected and redraws.
         *
         * @param theId the road's ID, or null for none
         */
        void setSelectedRoad(final Integer theId) {
            mySelectedRoadId = theId;
            repaint();
        }

        @Override
        protected void paintComponent(final Graphics theGraphics) {
            super.paintComponent(theGraphics);
            final Graphics2D g2 = (Graphics2D) theGraphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            // Keep a zoomed-in map inside the panel's border.
            final Insets insets = getInsets();
            g2.clipRect(insets.left, insets.top, getWidth() - insets.left - insets.right,
                    getHeight() - insets.top - insets.bottom);

            measureMap();
            myFitScaleX = availableWidth() / mySpanX;
            myFitScaleY = availableHeight() / mySpanY;
            if (!myStretch) {
                // Same scale both ways, so the map keeps its real shape.
                myFitScaleX = Math.min(myFitScaleX, myFitScaleY);
                myFitScaleY = myFitScaleX;
            }
            updateScale();
            // The panel may have changed size since the last drag.
            keepMapOnScreen();
            // Center the map in the panel, then move it by the user's drag.
            myOffsetX = (int) Math.round(centerOffsetX() + myPanX);
            myOffsetY = (int) Math.round(centerOffsetY() + myPanY);

            final boolean big = map.getIntersections().size() > LABEL_ALL_LIMIT;
            final float roadWidth = big ? 1.5f : 3f;
            final float routeWidth = big ? 4f : 6f;
            final int nodeSize = big ? SMALL_NODE_SIZE : NODE_SIZE;
            final int ringSize = big ? SMALL_RING_SIZE : RING_SIZE;
            final int selectedRingSize = big ? SMALL_SELECTED_RING_SIZE : SELECTED_RING_SIZE;

            drawSelectedRoad(g2, routeWidth);

            // All roads in thin gray (red if blocked), then the route in thick
            // blue on top so two-way roads don't cover the highlight.
            g2.setStroke(new BasicStroke(roadWidth, BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND));
            for (final Road road : map.getRoads()) {
                g2.setColor(road.isBlocked() ? Color.RED : Color.LIGHT_GRAY);
                drawRoad(g2, road);
            }
            // Safer alternative route: dashed green, under the main route.
            g2.setColor(SAFE_COLOR);
            g2.setStroke(new BasicStroke(routeWidth - 2, BasicStroke.CAP_BUTT,
                    BasicStroke.JOIN_ROUND, 10f, new float[] {12f, 8f}, 0f));
            for (final Road road : myAlternative) {
                drawRoad(g2, road);
            }

            g2.setColor(ROUTE_COLOR);
            g2.setStroke(new BasicStroke(routeWidth, BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND));
            for (final Road road : myRoute) {
                drawRoad(g2, road);
            }

            // Hazard roads: orange on top of the route.
            g2.setColor(HAZARD_COLOR);
            for (final Road road : myRoute) {
                if (myHazardRoadIds.contains(road.getId())) {
                    drawRoad(g2, road);
                }
            }

            // The route's start and end, which are always labeled.
            final Set<String> routeEnds = new HashSet<>();
            if (!myRoute.isEmpty()) {
                routeEnds.add(myRoute.get(0).getStart());
                routeEnds.add(myRoute.get(myRoute.size() - 1).getEnd());
            }

            // Intersections: dark circles, red if blocked. Hazard intersections
            // get an orange ring.
            g2.setFont(getFont().deriveFont(Font.BOLD, 13f));
            for (final Intersection i : map.getIntersections()) {
                final int px = toPxX(i.getX());
                final int py = toPxY(i.getY());
                final boolean selected = i.getId().equals(mySelectedIntersectionId);
                final boolean emphasized = selected || routeEnds.contains(i.getId());
                if (selected) {
                    g2.setColor(SELECTED_COLOR);
                    g2.setStroke(new BasicStroke(big ? 3 : 4));
                    g2.drawOval(px - selectedRingSize / 2, py - selectedRingSize / 2,
                            selectedRingSize, selectedRingSize);
                }
                if (myHazardIntersections.contains(i.getId())) {
                    g2.setColor(HAZARD_COLOR);
                    g2.setStroke(new BasicStroke(big ? 2 : 4));
                    g2.drawOval(px - ringSize / 2, py - ringSize / 2, ringSize, ringSize);
                }
                final int size = emphasized ? NODE_SIZE : nodeSize;
                g2.setStroke(new BasicStroke(1));
                g2.setColor(i.isBlocked() ? Color.RED : Color.DARK_GRAY);
                g2.fillOval(px - size / 2, py - size / 2, size, size);
                if (!big || emphasized) {
                    final int labelOffset = selected ? selectedRingSize / 2 : size / 2;
                    final int labelWidth = g2.getFontMetrics().stringWidth(i.getId());
                    int labelX = px + labelOffset + 2;
                    if (labelX + labelWidth > getWidth() - getInsets().right) {
                        // Too close to the right edge: put the name on the left.
                        labelX = px - labelOffset - 2 - labelWidth;
                    }
                    g2.setColor(Color.BLACK);
                    g2.drawString(i.getId(), labelX, py - labelOffset);
                }
            }

            drawCar(g2);
            drawLegend(g2);
            drawZoomHint(g2);
            g2.dispose();
        }

        /**
         * Lets the user zoom with the mouse wheel (toward the mouse pointer),
         * move the map by dragging it, and double-click to see the whole map.
         */
        private void addZoomAndPan() {
            addMouseWheelListener(theEvent -> {
                final double factor = Math.pow(ZOOM_STEP, -theEvent.getPreciseWheelRotation());
                final double newZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, myZoom * factor));
                // Keep the map point under the mouse in the same place.
                final double ratio = newZoom / myZoom;
                // Work out where the map is now from the zoom and pan, not from
                // the last drawing: several wheel clicks can arrive before the
                // panel is redrawn.
                updateScale();
                final double oldOffsetX = centerOffsetX() + myPanX;
                final double oldOffsetY = centerOffsetY() + myPanY;
                final double newOffsetX = theEvent.getX() - (theEvent.getX() - oldOffsetX) * ratio;
                final double newOffsetY = theEvent.getY() - (theEvent.getY() - oldOffsetY) * ratio;
                myZoom = newZoom;
                updateScale();
                myPanX = newOffsetX - centerOffsetX();
                myPanY = newOffsetY - centerOffsetY();
                if (myZoom == MIN_ZOOM) {
                    // Fully zoomed out: snap back to the centered whole map.
                    myPanX = 0;
                    myPanY = 0;
                }
                viewChanged();
            });
            final MouseAdapter drag = new MouseAdapter() {
                @Override
                public void mousePressed(final MouseEvent theEvent) {
                    myDragStart = theEvent.getPoint();
                    if (myZoom > MIN_ZOOM) {
                        // The whole map is already showing when zoomed out,
                        // so only show the move cursor when it can move.
                        setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                    }
                }

                @Override
                public void mouseDragged(final MouseEvent theEvent) {
                    if (myDragStart != null) {
                        myPanX += theEvent.getX() - myDragStart.x;
                        myPanY += theEvent.getY() - myDragStart.y;
                        myDragStart = theEvent.getPoint();
                        viewChanged();
                    }
                }

                @Override
                public void mouseReleased(final MouseEvent theEvent) {
                    myDragStart = null;
                    setCursor(Cursor.getDefaultCursor());
                }

                @Override
                public void mouseClicked(final MouseEvent theEvent) {
                    if (theEvent.getClickCount() == 2) {
                        resetView();
                    }
                }
            };
            addMouseListener(drag);
            addMouseMotionListener(drag);
        }

        /**
         * Finds the smallest box that holds every intersection and every
         * point of every road's shape, so the drawing can fill the panel.
         * The map's own coordinates may not start at 0: an OpenStreetMap
         * export covers more area than the roads that are kept.
         */
        private void measureMap() {
            int minX = Integer.MAX_VALUE;
            int minY = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int maxY = Integer.MIN_VALUE;
            for (final Intersection i : map.getIntersections()) {
                minX = Math.min(minX, i.getX());
                minY = Math.min(minY, i.getY());
                maxX = Math.max(maxX, i.getX());
                maxY = Math.max(maxY, i.getY());
            }
            for (final Road road : map.getRoads()) {
                for (final int[] point : road.getShape()) {
                    minX = Math.min(minX, point[0]);
                    minY = Math.min(minY, point[1]);
                    maxX = Math.max(maxX, point[0]);
                    maxY = Math.max(maxY, point[1]);
                }
            }
            if (minX > maxX) {
                // Nothing to draw.
                minX = 0;
                minY = 0;
                maxX = 1;
                maxY = 1;
            }
            myMinX = minX;
            myMinY = minY;
            // At least 1 so a map that is a single point or line still works.
            mySpanX = Math.max(1, maxX - minX);
            mySpanY = Math.max(1, maxY - minY);
        }

        /**
         * Returns the width the map can be drawn in: the panel inside its
         * border, less a margin on each side.
         *
         * @return the usable width, in pixels (at least 1)
         */
        private double availableWidth() {
            final Insets insets = getInsets();
            return Math.max(1.0, getWidth() - insets.left - insets.right - 2.0 * PAD);
        }

        /**
         * Returns the height the map can be drawn in: the panel inside its
         * border, less room for the Reset View button at the top, the legend
         * at the bottom and a margin.
         *
         * @return the usable height, in pixels (at least 1)
         */
        private double availableHeight() {
            final Insets insets = getInsets();
            return Math.max(1.0, getHeight() - insets.top - insets.bottom
                    - myResetButton.getPreferredSize().height - LEGEND_STRIP_HEIGHT - PAD);
        }

        /**
         * Returns the pixel position of map x = 0 that centers the map
         * across the panel at the current scale.
         *
         * @return the centering offset, in pixels
         */
        private double centerOffsetX() {
            final Insets insets = getInsets();
            return insets.left + PAD + (availableWidth() - mySpanX * myScaleX) / 2
                    - myMinX * myScaleX;
        }

        /**
         * Returns the pixel position of map y = 0 that centers the map
         * up and down the panel at the current scale.
         *
         * @return the centering offset, in pixels
         */
        private double centerOffsetY() {
            final Insets insets = getInsets();
            final double top = insets.top + myResetButton.getPreferredSize().height + PAD / 2.0;
            return top + (availableHeight() - mySpanY * myScaleY) / 2 - myMinY * myScaleY;
        }

        /**
         * Draws a short reminder of the zoom controls in the bottom-right corner.
         *
         * @param theG2 the graphics context
         */
        private void drawZoomHint(final Graphics2D theG2) {
            final String hint = "Scroll to zoom, drag to move, double-click or "
                    + "Reset View to see it all";
            theG2.setFont(getFont().deriveFont(Font.PLAIN, 12f));
            theG2.setColor(Color.GRAY);
            theG2.drawString(hint, getWidth() - theG2.getFontMetrics().stringWidth(hint) - TEXT_MARGIN,
                    getHeight() - TEXT_BASELINE);
        }

        /**
         * Draws a small color legend in the bottom-left corner of the map.
         *
         * @param theG2 the graphics context
         */
        private void drawLegend(final Graphics2D theG2) {
            final String[] labels = {"Route", "Hazard", "Blocked", "Safer route", "Selected"};
            final Color[] colors = {ROUTE_COLOR, HAZARD_COLOR, Color.RED, SAFE_COLOR,
                    SELECTED_COLOR};
            theG2.setFont(getFont().deriveFont(Font.PLAIN, 12f));
            int x = TEXT_MARGIN;
            final int y = getHeight() - TEXT_BASELINE;
            // A white strip so a zoomed-in map does not run under the text.
            final Insets insets = getInsets();
            theG2.setColor(Color.WHITE);
            theG2.fillRect(insets.left, y - LEGEND_STRIP_HEIGHT + 4,
                    getWidth() - insets.left - insets.right, LEGEND_STRIP_HEIGHT);
            for (int i = 0; i < labels.length; i++) {
                theG2.setColor(colors[i]);
                theG2.fillRect(x, y - 9, 14, 8);
                theG2.setColor(Color.DARK_GRAY);
                theG2.drawString(labels[i], x + 18, y);
                x += 18 + theG2.getFontMetrics().stringWidth(labels[i]) + 16;
            }
        }

        /**
         * Draws a wide purple line along the selected road, if there is one.
         * It is drawn before the other roads so the road's own color stays
         * visible in the middle, leaving a purple outline around it.
         *
         * @param theG2 the graphics context
         * @param theRouteWidth the width of the route line, in pixels
         */
        private void drawSelectedRoad(final Graphics2D theG2, final float theRouteWidth) {
            if (mySelectedRoadId == null) {
                return;
            }
            final Road road = controller.findRoad(mySelectedRoadId);
            if (road != null) {
                theG2.setColor(SELECTED_COLOR);
                theG2.setStroke(new BasicStroke(theRouteWidth + SELECTED_OUTLINE_EXTRA,
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                drawRoad(theG2, road);
            }
        }

        /**
         * Draws one road using the current color and stroke. A road with a
         * shape (from an OpenStreetMap file) is drawn along its real curve;
         * any other road is a straight line between its intersections. Roads
         * whose intersections can't be found are skipped.
         *
         * @param theG2 the graphics context
         * @param theRoad the road to draw
         */
        private void drawRoad(final Graphics2D theG2, final Road theRoad) {
            final List<int[]> shape = theRoad.getShape();
            if (shape.size() >= 2) {
                final Path2D.Double line = new Path2D.Double();
                line.moveTo(toPxX(shape.get(0)[0]), toPxY(shape.get(0)[1]));
                for (int i = 1; i < shape.size(); i++) {
                    line.lineTo(toPxX(shape.get(i)[0]), toPxY(shape.get(i)[1]));
                }
                theG2.draw(line);
                return;
            }
            final Intersection start = controller.findIntersection(theRoad.getStart());
            final Intersection end = controller.findIntersection(theRoad.getEnd());
            if (start != null && end != null) {
                theG2.drawLine(toPxX(start.getX()), toPxY(start.getY()),
                        toPxX(end.getX()), toPxY(end.getY()));
            }
        }

        /**
         * Converts a horizontal map coordinate to a pixel position on this panel.
         *
         * @param theCoord the map coordinate
         * @return the pixel position
         */
        private int toPxX(final int theCoord) {
            return myOffsetX + (int) Math.round(theCoord * myScaleX);
        }

        /**
         * Converts a vertical map coordinate to a pixel position on this panel.
         *
         * @param theCoord the map coordinate
         * @return the pixel position
         */
        private int toPxY(final int theCoord) {
            return myOffsetY + (int) Math.round(theCoord * myScaleY);
        }
    }
}