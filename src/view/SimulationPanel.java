package view;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

import controller.PlannerController;
import model.EnvironmentSimulator.WeatherCondition;
import model.Road;
import model.RoadObstacle;

/**
 * The simulation control panel shown on the side of the dashboard.
 * <p>
 * It lets the user change the weather, block or unblock intersections and
 * roads, set traffic delays and reset everything back to normal. Choosing
 * an intersection or road in a drop-down highlights it on the map. Every
 * action is passed to the {@link PlannerController}; this panel does not
 * change the model itself.
 * </p>
 *
 * @author Anjana Virani
 * @version 5 December 2026
 */
public class SimulationPanel extends JPanel {

    /** Width of the panel in pixels. */
    private static final int PANEL_WIDTH = 250;

    /** Width of the intersection, road and obstacle drop-downs, in pixels. */
    private static final int COMBO_WIDTH = PANEL_WIDTH - 40;

    /** How many entries a drop-down list shows before it scrolls. */
    private static final int VISIBLE_ROWS = 15;

    /** Extra room for the scroll bar and padding in an opened drop-down list. */
    private static final int POPUP_PADDING = 30;

    /** The largest traffic delay the user can choose, in minutes. */
    private static final int MAX_TRAFFIC_MINUTES = 120;

    /** How much the traffic spinner changes per click, in minutes. */
    private static final int TRAFFIC_STEP_MINUTES = 5;

    /** The controller that handles the user's actions. */
    private final PlannerController myController;

    /** Drop-down of weather conditions. */
    private JComboBox<WeatherCondition> myWeatherBox;

    /** Drop-down of intersection names. */
    private JComboBox<String> myIntersectionBox;

    /** Drop-down of road labels, in the same order as myRoadIds. */
    private JComboBox<String> myRoadBox;

    /** Drop-down of obstacle types that can be added to a road. */
    private JComboBox<RoadObstacle.ObstacleType> myObstacleBox;

    /** The road ID for each entry in myRoadBox. */
    private final List<Integer> myRoadIds = new ArrayList<>();

    /** Spinner for the traffic delay, in minutes. */
    private JSpinner myTrafficSpinner;

    /**
     * Creates the simulation panel.
     *
     * @param theController the controller that handles the user's actions
     */
    public SimulationPanel(final PlannerController theController) {
        super();
        myController = theController;

        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createTitledBorder("Simulation"));
        setPreferredSize(new Dimension(PANEL_WIDTH, 0));

        add(buildWeatherSection());
        add(buildIntersectionSection());
        add(buildRoadSection());
        add(Box.createVerticalStrut(8));
        add(buildResetButton());
        add(Box.createVerticalGlue());
    }

    /**
     * Shows the given weather in the weather drop-down, for example after a
     * saved run is loaded. The controller's weather is not set again.
     *
     * @param theWeather the weather to show
     */
    public void showWeather(final WeatherCondition theWeather) {
        myWeatherBox.setSelectedItem(theWeather);
    }

    /**
     * Builds the weather section with a drop-down of weather conditions.
     *
     * @return the weather section
     */
    private JPanel buildWeatherSection() {
        myWeatherBox = new JComboBox<>(WeatherCondition.values());
        myWeatherBox.setSelectedItem(myController.getWeather());
        myWeatherBox.addActionListener(theEvent -> {
            final WeatherCondition weather = (WeatherCondition) myWeatherBox.getSelectedItem();
            if (weather != myController.getWeather()) {
                myController.setWeather(weather);
            }
        });

        final JPanel section = createSection("Weather");
        section.add(row(myWeatherBox));
        return section;
    }

    /**
     * Builds the intersection section with a drop-down of intersections and
     * Block and Unblock buttons.
     *
     * @return the intersection section
     */
    private JPanel buildIntersectionSection() {
        final List<String> names = new ArrayList<>(myController.getIntersectionNames());
        names.sort(String.CASE_INSENSITIVE_ORDER);
        myIntersectionBox = new WideComboBox<>(names.toArray(new String[0]));
        fitToPanel(myIntersectionBox);
        myIntersectionBox.setSelectedIndex(-1);
        myIntersectionBox.addActionListener(theEvent -> myController.selectIntersection(
                (String) myIntersectionBox.getSelectedItem()));

        final JButton block = new JButton("Block");
        block.addActionListener(theEvent -> {
            if (hasSelectedIntersection()) {
                myController.setIntersectionBlocked(
                        (String) myIntersectionBox.getSelectedItem(), true);
            }
        });

        final JButton unblock = new JButton("Unblock");
        unblock.addActionListener(theEvent -> {
            if (hasSelectedIntersection()) {
                myController.setIntersectionBlocked(
                        (String) myIntersectionBox.getSelectedItem(), false);
            }
        });

        final JPanel section = createSection("Intersection");
        section.add(row(myIntersectionBox));
        section.add(row(block, unblock));
        return section;
    }

    /**
     * Builds the road section with a drop-down of roads, obstacle add and remove
     * buttons, and a traffic delay setting.
     *
     * @return the road section
     */
    private JPanel buildRoadSection() {
        final List<Road> roads = new ArrayList<>(myController.getRoads());
        roads.sort((theA, theB) -> String.CASE_INSENSITIVE_ORDER.compare(
                roadLabel(theA), roadLabel(theB)));
        final List<String> labels = new ArrayList<>();
        for (final Road road : roads) {
            labels.add(roadLabel(road));
            myRoadIds.add(road.getId());
        }
        myRoadBox = new WideComboBox<>(labels.toArray(new String[0]));
        fitToPanel(myRoadBox);
        myRoadBox.setSelectedIndex(-1);
        myRoadBox.addActionListener(theEvent -> myController.selectRoad(
                hasSelectedRoad() ? selectedRoadId() : null));

        myObstacleBox = new WideComboBox<>(RoadObstacle.ObstacleType.values());
        fitToPanel(myObstacleBox);

        final JButton addObstacle = new JButton("Add Obstacle");
        addObstacle.addActionListener(theEvent -> {
            if (hasSelectedRoad()) {
                myController.addRoadObstacle(selectedRoadId(),
                        (RoadObstacle.ObstacleType) myObstacleBox.getSelectedItem());
            }
        });

        final JButton removeObstacle = new JButton("Remove Obstacle");
        removeObstacle.addActionListener(theEvent -> {
            if (hasSelectedRoad()) {
                myController.removeRoadObstacle(selectedRoadId(),
                        (RoadObstacle.ObstacleType) myObstacleBox.getSelectedItem());
            }
        });

        myTrafficSpinner = new JSpinner(
                new SpinnerNumberModel(0, 0, MAX_TRAFFIC_MINUTES, TRAFFIC_STEP_MINUTES));

        final JButton setTraffic = new JButton("Set");
        setTraffic.addActionListener(theEvent -> {
            if (hasSelectedRoad()) {
                myController.setTrafficDelay(selectedRoadId(),
                        ((Number) myTrafficSpinner.getValue()).doubleValue());
            }
        });

        final JPanel section = createSection("Road");

        section.add(row(myRoadBox));
        section.add(row(new JLabel("Obstacle type:")));
        section.add(row(myObstacleBox));
        section.add(row(addObstacle));
        section.add(row(removeObstacle));

        section.add(row(new JLabel("Traffic delay (min):")));
        section.add(row(myTrafficSpinner, setTraffic));
        return section;
    }

    /**
     * Builds the button that resets all conditions.
     *
     * @return the reset button
     */
    private JButton buildResetButton() {
        final JButton reset = new JButton("Reset All Conditions");
        reset.setAlignmentX(Component.LEFT_ALIGNMENT);
        reset.addActionListener(theEvent -> {
            myController.resetConditions();
            myWeatherBox.setSelectedItem(WeatherCondition.CLEAR);
            myTrafficSpinner.setValue(0);
        });
        return reset;
    }

    /**
     * Returns the text shown for a road in the road drop-down.
     *
     * @param theRoad the road
     * @return the road's start and end, for example "A -> B"
     */
    private static String roadLabel(final Road theRoad) {
        return theRoad.getStart() + " -> " + theRoad.getEnd();
    }

    /**
     * Returns the text of a drop-down's selected entry, for its tooltip.
     *
     * @param theBox the drop-down
     * @return the selected entry's text, or null if nothing is selected
     */
    private static String selectedText(final JComboBox<?> theBox) {
        final Object selected = theBox.getSelectedItem();
        return selected == null ? null : selected.toString();
    }

    /**
     * Makes a drop-down fit inside this panel even when its entries are long
     * street names from the real map. The closed drop-down keeps a fixed
     * width with its arrow visible, its tooltip shows the full selected name,
     * each entry in the open list shows its full name as a tooltip, and the
     * open list of a {@link WideComboBox} is made wide enough to show the
     * longest entry.
     *
     * @param theBox the drop-down to adjust
     */
    private static void fitToPanel(final JComboBox<?> theBox) {
        theBox.setPreferredSize(new Dimension(COMBO_WIDTH,
                theBox.getPreferredSize().height));
        theBox.setMaximumRowCount(VISIBLE_ROWS);
        theBox.setToolTipText(selectedText(theBox));
        theBox.addActionListener(theEvent -> theBox.setToolTipText(selectedText(theBox)));

        theBox.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(final JList<?> theList,
                                                          final Object theValue, final int theIndex,
                                                          final boolean theSelected, final boolean theFocused) {
                final Component cell = super.getListCellRendererComponent(
                        theList, theValue, theIndex, theSelected, theFocused);
                if (cell instanceof JComponent component) {
                    component.setToolTipText(String.valueOf(theValue));
                }
                return cell;
            }
        });

        if (theBox instanceof WideComboBox<?> wide) {
            final FontMetrics metrics = theBox.getFontMetrics(theBox.getFont());
            int widest = COMBO_WIDTH;
            for (int i = 0; i < theBox.getItemCount(); i++) {
                widest = Math.max(widest,
                        metrics.stringWidth(String.valueOf(theBox.getItemAt(i))) + POPUP_PADDING);
            }
            wide.setPopupWidth(widest);
        }
    }


    /**
     * Creates an empty titled section that stacks rows from top to bottom.
     *
     * @param theTitle the section title
     * @return the new section
     */
    private JPanel createSection(final String theTitle) {
        final JPanel section = new JPanel() {
            @Override
            public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        section.setLayout(new BoxLayout(section, BoxLayout.Y_AXIS));
        section.setBorder(BorderFactory.createTitledBorder(theTitle));
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        return section;
    }

    /**
     * Creates one left-aligned row holding the given components.
     *
     * @param theComponents the components to place in the row
     * @return the new row
     */
    private JPanel row(final Component... theComponents) {
        final JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2)) {
            @Override
            public Dimension getMaximumSize() {
                return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
            }
        };
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (final Component component : theComponents) {
            row.add(component);
        }
        return row;
    }

    /**
     * Returns whether an intersection is selected in the intersection drop-down.
     *
     * @return true if an intersection is selected
     */
    private boolean hasSelectedIntersection() {
        return myIntersectionBox.getSelectedIndex() >= 0;
    }

    /**
     * Returns whether a road is selected in the road drop-down.
     *
     * @return true if a road is selected
     */
    private boolean hasSelectedRoad() {
        return myRoadBox.getSelectedIndex() >= 0;
    }

    /**
     * Returns the ID of the road selected in the road drop-down.
     *
     * @return the selected road's ID
     */
    private int selectedRoadId() {
        return myRoadIds.get(myRoadBox.getSelectedIndex());
    }

    /**
     * A drop-down whose open list can be wider than the drop-down itself, so
     * long street names are shown in full while the closed drop-down still
     * fits in the panel.
     * <p>
     * Swing sizes the open list from the drop-down's size. This class reports
     * the wider list width only outside its own layout, so the closed
     * drop-down keeps its normal size and only the list gets wider.
     * </p>
     *
     * @param <E> the type of the entries
     */
    private static final class WideComboBox<E> extends JComboBox<E> {

        /** The width of the open list, in pixels, or 0 to use the normal width. */
        private int myPopupWidth;

        /** True while this drop-down lays out its own parts. */
        private boolean myLayingOut;

        /**
         * Creates a drop-down with the given entries.
         *
         * @param theItems the entries
         */
        WideComboBox(final E[] theItems) {
            super(theItems);
        }

        /**
         * Sets how wide the open list should be.
         *
         * @param theWidth the width in pixels
         */
        void setPopupWidth(final int theWidth) {
            myPopupWidth = theWidth;
        }

        @Override
        public void doLayout() {
            try {
                myLayingOut = true;
                super.doLayout();
            } finally {
                myLayingOut = false;
            }
        }

        @Override
        public Dimension getSize() {
            final Dimension size = super.getSize();
            if (!myLayingOut && myPopupWidth > size.width) {
                size.width = myPopupWidth;
            }
            return size;
        }
    }
}