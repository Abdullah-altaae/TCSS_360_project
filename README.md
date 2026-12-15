# TCSS_360_project

WHAT THE PROJECT DOES
A self-driving car route planner. A city map is stored as a graph of
intersections (nodes) connected by one-way roads (edges). The route
planner finds the quickest route between two intersections, using each
road's travel time and skipping blocked roads and intersections. The
environment simulator changes weather, traffic delay and blocked state,
and a Swing dashboard draws the map and highlights the planned route.


WHO OWNS WHICH CLASSES (from the @author tags)
- Abdullah Altaae: Road, RoutePlanner, GeoProjection,OsmMapLoader, RoadTest, RoutePlannerTest
- Allia Hussain: EnvironmentSimulator, SafetyChecker, SafetyRating
- Anjana Virani: CarPlannerApp, PlannerController, PlannerDashboard,
  SimulationPanel, PlannerControllerTest
- Felix Kiama: RouteDatabase, RouteCondition, Hazard, SimulationRun,
  Route, MapGraph, Intersection, RouteSummary, RunSummary

## How to Run and Test

### Running the application
Run the application from your IDE by starting **CarPlannerApp**. Choose a **Start** location and a **Destination** at the top of the screen, then click **Plan Route**.

### Adding simulated conditions
- **Weather:** choose a weather condition from the drop-down menu under **Weather**. Clear is the default.
- **Block or unblock an intersection:** use the **Intersection** section under Weather. Select an intersection and click **Block**. To unblock it, select the blocked intersection and click **Unblock**.
- **Add a road obstacle:** select a road from the **Road** drop-down menu, choose an obstacle type, and click **Add Obstacle**. To remove it, select the road and click **Remove Obstacle**.
- **Traffic delay:** select a road, set the traffic delay in minutes, and click **Set**. To lower the delay, set a smaller value and click **Set** again.
- **Reset:** click **Reset All Conditions** to put the simulator back to its default state.

### Testing Switch Route
Choose a destination and click **Plan Route**. The program shows up to three different routes. Click **Switch Route** to cycle to the next best route. To return to the original best route, keep clicking until "Route 1 of 3" is shown.

### Testing the safest route
In the route input, set **Start** to **10th Avenue** (first in the list) and **End** to **Western Avenue & Yesler Way** (last in the list), then click **Plan Route**. This is the default route when the program starts. The program chooses the fastest route, and in this case the fastest route is also the safest. Click **Switch Route** to see the safer route shown in green.

### Testing a route that is fastest but not safest
In the route input, set **Start** to **10th Avenue** (first in the list) and **End** to **10th Avenue South & South King Street** (tenth in the list), then click **Plan Route**.

### Testing zoom and moving the map
- **Zoom in:** scroll up with the mouse wheel.
- **Move the map:** hold the right mouse button and drag.
- **Reset the view:** scroll back down, or click **View > Reset Map View**.

### Testing export
Plan the route you want with the conditions you want, then click **File > Export Route Plan**. Choose a file name and file type, then click **Save**.

### Testing save and load
Plan the route you want with the conditions you want, then click **File > Save Route**. The **Safety Log/Report** at the bottom confirms that the route was saved. To open it again, click **File > Load Route**, open the route's folder, select the route, and click **Load**.

### Unstretching the map and hiding the car
- **Unstretch the map:** click **View** and uncheck **Stretch Map to Fill Window**.
- **Hide the animated car:** click **View** and uncheck **Drive Car Along Route**, or press **Ctrl+D**.

Allia hussain

Week 1:
1. What I worked on:
EnvironmentSimulator (model): implemented environmental conditions, including clear, rainy,
and snowy weather, with associated risk factors. Implemented weather-adjusted road speeds and
travel time calculations. Implemented traffic delay updates for individual roads.
Created a basic structure for SafetyChecker and adding necessary methods and fields.

3. Issues I had:
I initially wasn't sure which class should manage traffic conditions and which class should
store traffic delays. I worked through the responsibilities and determined that EnvironmentSimulator
manages environmental changes while Road stores the numerical traffic delay. The Road and Intersection
classes were implemented differently than I initially expected. For example, MapGraph stores road IDs rather
than Road objects, which required me to reconsider how my simulator interacts with the map. This was my first
time using YouTrack and Git in IntelliJ, so it took time to learn how to manage tickets, log hours, commit changes,
and update my project.

Week 2:
1. What I worked on:
Implemented traffic intensity tracking for individual roads using a numerical scale from 0.0 to 1.0.
Implemented the entirety of SafetyChecker class to account for weather and traffic conditions.
Implemented environmental safety penalties based on weather and traffic intensity.
Implemented sharp-turn detection using vector calculations.

No such Issues this week!

Week 3:
What I worked on:
- Added a FindHazards method to SafetyChecker that creates a list of hazards along a specific route.
  It uses hazards described in the Hazard class instead of creating hazards on its own (the way I previously had).
- Also added methods that accurately calculates the safety penalties by calling the methods from the Hazard class.
- Added a method that converts numerical safety ratings to descriptive rating for user to understand easily.
- Added tests for EnvironmentSimulator class.

Week 4:
What I worked on:
- Created a RoadObstacle class that handles obtsacles that block the road. I added a few methods that in EnvironmentSimulator class
  that also simulates these obstacles in the program.
- I editted older tests and added more unit tests to EnvironmentSimulator.
- Added tests for RoadObstacle class.

Week 5:
What I worked on:
- Created a RoadObstacle Test class that tests the functionality of RoadObstacle class. 
- Created a SafetyChecker Test class that tests the functionality of SafetyChecker class.

Week 6:
What I worked on:
- Interated road obstacle logic to PlannerController and SimulationPanel.
- Added more tests to the SafetyChecker Test class, making sure all the methods are well covered.
- Fixed the Weather and Traffic Intensity bug that wasn't deducting safety penalties in the safetyReport.

Issues I had: 
- I am not very confortable with GUI and I wasn't quite familiar with the implementaion
  in PlannerController and SimulationPanel. I spend a lot of time figuring how these classes are connecting
  with the project and where I need to make changes. I had a bit trouble with the syntax too because I rarely
  ever work on GUI.  



Felix Kiama

WHAT I WORKED ON
- Intersection (model): a map node identified by name, with equals and
  hashCode based on the name only. Holds x/y coordinates, a blocked flag
  and the connected roads. Kept getId(), getX(), getY(), isBlocked() and
  setBlocked() because RoutePlanner, EnvironmentSimulator and
  PlannerDashboard use them.
- MapGraph (model): stores intersections, roads and an adjacency map.
  addRoad records a road under both endpoints and in both endpoint
  Intersections (a self-loop is recorded once). getRoute returns the
  roads leaving an intersection.
- Input checks: Added NullPointerException and IllegalArgumentException for input saftey.
- Added full Javadoc on both classes.

ISSUES I HAD
1. Road stores its start and end as intersection names (Strings), not
   Intersection objects, so MapGraph looks endpoints up by name.
2. MapGraph used to store intersections in a Map, while RoutePlanner and EnvironmentSimulator loop over getIntersections() as a list. I changed it to a List, which fixes those two classes but means CarPlannerApp and PlannerDashboard need small updates.

Week 2/Iteration 2

WHAT I WORKED ON
- Intersection and MapGraph (model): met with the team to plan how both
  classes should change to act as true model classes. Updated the input
  exceptions and Javadoc on both. addRoad in MapGraph no longer returns a
  list, and I improved the error checking in the class.
- RouteDatabase (model): researched options and chose SQLite, then set it
  up in the IntelliJ project. Built a 3-table structure (routes,
  simulation_runs, hazards) with methods to insert, update, load and
  delete data. Each simulation run belongs to a route, and each hazard
  belongs to a simulation run.
- DataBaseSandBox: a mock driver to test the database. Used DB Browser
  to check inserting, updating, reading and deleting, and that exceptions
  are thrown and handled correctly.
- Route (model): proposed Route, SimulationRun and Hazard classes to the
  team as a better way to organize our results, and planned their fields
  and methods. Implemented Route, which stores a route's ID, start, end,
  roads in travel order, total distance and a string of its road IDs.
  Added placeholder code for pending features and connected it to the
  database to generate IDs.
- Added full Javadoc on the database class, the driver and Route.

ISSUES I HAD
1. I had two GitHub accounts set up on my computer, and they got mixed
   up. Git kept logging in with the account that didn't have access to
   the repo, so it wouldn't let me push my work until I fixed it.
2. I struggled to find the right place for the insert calls for routes
   and the other saved objects. The database generates the IDs, so the
   insert has to happen somewhere that can pass the generated IDs to the
   Route, SimulationRun and Hazard constructors.

Week 3/Iteration 3

WHAT I WORKED ON
- RouteDatabase (model): set up the database to store SimulationRun and
  Hazard objects, with foreign keys to the Route each one belongs to.
  Added and updated the columns in the simulation_runs and hazards
  tables to hold the new data in the model classes, then updated the
  save and load methods.
- Route and SimulationRun (model): refactored both classes so a new
  route or run can be a temporary object with an ID of -1 until the
  user chooses to save it. Added a secondary constructor, helper
  methods and ID checks, so saving takes the data from the temporary
  object and makes a new permanent object with the ID the database
  generates. Worked with the teammate who set up the environment
  simulator to improve SimulationRun.
- Hazard (model): added enums for the different types of hazards, each
  with a penalty value used to rate a route, and used them when Hazard
  objects are created.
- PlannerController and CarPlannerApp (controller): added logic to
  handle requests to save generated routes, with helper methods that
  build the data needed to create Route objects. Updated both classes
  to support saving temporary routes, and planned how to finish
  connecting SimulationRun and Route in the controller so the view can
  use them.
- Updated the Javadoc on Hazard and the whole database class.

ISSUES I HAD
1. Keeping the Route, SimulationRun and Hazard classes, the database
   class and the controller classes in sync was tricky. The data, the
   types of data and the parameters kept changing as updates were made
   throughout the week and as the team shared what they needed.

Week 4/Iteration 4

WHAT I WORKED ON
- PlannerController (controller): added storeRoute, storeSimulationRun
  and storeHazard, which save a new object or update a saved one only
  if it changed, so the same route is not saved twice. Replanning a
  saved route keeps its ID.
- Merged my changes with a teammate's new save feature. File > Save
  Route now uses my save methods, so saving the same route again only
  adds a new simulation run instead of a duplicate route.
- Updated the PlannerController tests for the merge and added a test
  for saving the same route twice.
- Cleaned up the Javadoc on the save methods.

ISSUES I HAD
1. I struggled with how to save the recommended (safer alternative)
   routes that pop up when a route is planned. I discussed it with my
   team for a while, and we did some group code tracing to find where
   that route is created. I then spent time planning the best way to
   save it. This is not finished yet.

Week 5/Iteration 5

WHAT I WORKED ON
- PlannerController and RouteDatabase (controller/model): fixed the bug
  where re-planning a saved route after changing conditions kept the old
  route ID, so saving overwrote the saved path and earlier simulation
  runs no longer matched their route. I investigated it with DB Browser
  and a test class and traced it to the saved branch of storeRoute. A
  re-planned route now keeps its ID only if its path is exactly the
  same. A different path is saved as a new route, so past runs keep the
  route they were made on.
- RouteCondition (model): created a new class for the conditions the
  user sets on the map: blocked intersections, blocked roads and traffic
  delays, each with its location and, for delays, the minutes. Route
  planning and the safety checker are deterministic, so saving these
  conditions with each run lets the original route, the safer
  alternative route and the blocked roads be recreated when a run is
  loaded, instead of saving each of them.
- Replaced Hazard with RouteCondition in storage: the hazards table
  became a route_conditions table, and I refactored RouteDatabase,
  SimulationRun and PlannerController to match, including the save,
  load, update and comparison methods, constructors, SQL and enum types.
  Hazard was kept for the SafetyChecker's safety rating, and I removed
  the old one-at-a-time hazard saving methods that were no longer used.
- SimulationRun and RouteDatabase (model): SimulationRun now tracks how
  many sharp turn, heavy traffic and rain and traffic hazards a run has,
  and their types are saved in a new hazard_types column so they can be
  shown in the load menu. A run and its conditions are now saved in one
  transaction, so a run can't be saved without its conditions.
- Load Route menu (view): added RouteSummary and RunSummary records that
  carry only the data the menu needs, retrieval methods in RouteDatabase,
  and PlannerController methods to access them. Built a JTree dialog that
  lists each saved route with its simulation runs nested under it, and
  only loads a route's runs when it is expanded. Added Load, Delete and
  Cancel buttons. Delete asks the user to confirm, then removes the
  route or run and its conditions from the database and the tree.
  Restoring a selected run onto the map comes next.
- Tests: wrote RouteConditionTest for the new class's validation, and
  added PlannerController tests for saving and loading route conditions
  and hazard types, and for storing an unchanged run.
- Added Javadoc on the new and changed classes and methods.

ISSUES I HAD
1. I had to get familiar with JTree and its rules: how each node holds
   its data, how a node's label comes from its toString, that a node
   only shows an expand arrow if it has children, how to load child rows
   only when a route is expanded, and how to update the tree through its
   model after a delete.
2. I struggled with managing how user-set conditions change the planned
   route. Blocking a road or adding a delay can change the route between
   the same two intersections, and the routes and simulation runs that
   were already saved weren't protected from that. Saving again
   overwrote the old path, so earlier runs no longer matched their route.
3. To solve last week's problem of saving the recommended (safer
   alternative) routes, I introduced a new type of object,
   RouteCondition. Instead of saving every alternative route and blocked
   road, it saves the conditions the user set, so the alternatives can
   be recreated when a run is loaded.
4. Replacing Hazard with RouteCondition took a lot of refactoring across
   RouteDatabase, SimulationRun, PlannerController and the tests, while
   keeping Hazard working for the SafetyChecker.
5. Deciding what to add, remove and change to make the new class work
   was a big part of the week: which data belonged with the user's
   conditions and which with the safety results, which old methods to
   remove, and how to keep each class's job clear as the design changed.

Week 6/Iteration 6

WHAT I WORKED ON
- Selection highlighting (controller/view): the road and intersection
  picked in the Simulation panel's drop-downs are now shown on the map.
  A selected intersection gets a purple ring and its name, and a
  selected road gets a purple outline that keeps its normal color
  showing. The drop-downs start empty, and the selection goes from
  SimulationPanel through PlannerController, which checks it and sends
  only the name or road ID to the map, following our MVC design. Added
  "Selected" to the legend and Help, and Block and Unblock now do
  nothing when no intersection is selected.
- Tests: wrote new test classes for RouteDatabase, MapGraph,
  Intersection, Route, SimulationRun and Hazard, and added to
  RouteConditionTest (76 new tests), covering input checks, database
  saving, loading, updating and deleting, and bad or missing data. Also
  added PlannerController tests for selection, saving and loading (314
  tests passing).
- Javadoc: added missing Javadoc to every class, field, constant and
  method in my seven classes and to the RouteConditionTest tests, and
  removed a wrong @return tag from MapGraph's addRoad.
- Load Route (controller/view): re-added loading a saved run. It puts
  the run's weather, blocked intersections and roads, and traffic delays
  back on the map, then shows its route, safety report and weather.

ISSUES I HAD
1. Connecting the map display to the road and intersection selected in
   the Simulation panel. The panel only knew the controller, the map
   drawing class is private in PlannerDashboard, and the drop-downs did
   nothing until a button was clicked, so I added a path through the
   controller.
2. The logic for loading saved routes was overwritten before it was
   committed, so the Load Route menu only showed "not finished yet". I
   re-added it to fit the current code, such as road obstacles and
   resetting conditions.

Week 1
Abdullah Altaae
1 Road
- Added the road's drawn shape (list of points) so roads show in their real curved shapes on the map
- Added setters for traffic delay and blocked state so the simulator can change a road while the program runs
- Added hasDelay() to check if a road has traffic on it
- Cleaned up the constructors and the toString() output

2 RoutePlanner
- Connected RoutePlanner to EnvironmentSimulator so travel times use the current weather and traffic
- Alternative routes: leaves out one road of the best route at a time and lists the routes fastest first
- getNormalTime() and getSimulatedTime() to compare a route's travel time with and without conditions
- Added checks so an empty or invalid route throws an error instead of crashing
- 
Issues I Had
1. i found it difficult to see what direction that i needed to go.
   worked on the unit code or not, i did what i needed to fullfil 10 hours of work.
2. there was some changes that needed to be done as we worked compared to the UML
   if changes were not made, it wouldn't have run

Week 2
what i worked on 
1 road 
- One-way road between two intersections with distance (miles), speed limit (mph), traffic delay (hours) and a blocked flag
- Input validation for IDs, endpoints, distance, speed and traffic delay
- Travel time at the speed limit or at a given (weather-adjusted) speed, including traffic delay
- `equals()` / `hashCode()` based on road ID, so roads work correctly as map keys and in lists
2 RoutePlanner
- Finds the quickest route between two intersections using Dijkstra's algorithm, weighted by travel time
- Skips blocked roads and blocked intersections
- Reads roads from the map on every call, so newly added roads, traffic and blockages are always used
- added Weather-aware routing
- added Alternative routes
- Route comparison
3 GeoProjection
- Converts latitude/longitude to x/y map coordinates using Web Mercator, the projection OpenStreetMap tiles use
- set (0, 0) is the top left corner of the map area
- `distanceMiles()` computes the distance between two coordinates (haversine formula)
4 OpenStreetMap research
- Researched the OSM data format (nodes, ways, tags), the Overpass API and tile usage rules
- Exported a downtown Seattle map (`.osm`) to use as the real-world map

ISSUES I HAD
i had trouble getting the API working i did most of the time looking at the API and trying to understand how it works
i worked on GeoProject but didnt create any test, will still need to be worked on next week to finish.

week 3
what i worked on

1. road
i changed some of the code in road so it can bends between start and end intersection, so the map can draw the curved
area instead of just straight line.

2. Loads a real city map from an OpenStreetMap file so that the planner can work. it uses real streets
i added good amount of the code however i didnt really add javaDoc. i want able to finish the implementation
but it should be able to be ran.
what is included in the OsmMapLoader
- parse to read the file one tag at a time instead of loading the whole 14 MB file as a tree
- Filtering it keeps a way only if its a highway type and avoiding sidewalks
- Building the graph. doing so by clip each way where it leaves the bounds box, so nothing draws off-screen
- cut into roads walk each way, adding up distance with GeoProjection distance miles.
- create objects by converting lat/lon to x/y.

ISSUES I HAD
i was mostly looking into how this should be done, i spent a good amount of time, reading and
watching how this is going to work. i have an understanding of where thing should be in the future. but i
still need time to do the work required.

week 4
what i worked on
1 road
- One-way road between two intersections with distance (miles), speed limit (mph), traffic delay (hours) and a blocked flag
- Input validation for IDs, endpoints, distance, speed and traffic delay
- Travel time at the speed limit or at a given (weather-adjusted) speed, including traffic delay
- `equals()` / `hashCode()` based on road ID, so roads work correctly as map keys and in lists
  2 RoutePlanner
- Finds the quickest route between two intersections using Dijkstra's algorithm, weighted by travel time
- Skips blocked roads and blocked intersections
- Reads roads from the map on every call, so newly added roads, traffic and blockages are always used
- added Weather-aware routing
- added Alternative routes
- Route comparison
  3 GeoProjection
- Converts latitude/longitude to x/y map coordinates using Web Mercator, the projection OpenStreetMap tiles use
- set (0, 0) is the top left corner of the map area
- `distanceMiles()` computes the distance between two coordinates (haversine formula)
  4 OpenStreetMap research
- Researched the OSM data format (nodes, ways, tags), the Overpass API and tile usage rules
- Exported a downtown Seattle map (`.osm`) to use as the real-world map

ISSUES I HAD
i had trouble getting the API working i did most of the time looking at the API and trying to understand how it works
i worked on GeoProject but didnt create any test, will still need to be worked on next week to finish.

Week 5/Iteration 5
Abdullah Altaae

what i worked on
1. OsmMapLoader
   finished it and integrated it with the app, so it loads the real Seattle
   map from data/map.osm. added javadoc.
- intersections are named after their streets ("2nd Avenue & Columbia Street")
- merged fake intersections where a street is just split (767 down to 328)
- kept only the connected part of the map so routes almost always work
- roads keep their real curved shape
- reads speed limits from the file
2. road
- added javadoc to getShape and setShape.
3. CarPlannerApp
- loads data/map.osm at startup, falls back to the sample map if it fails.
4. PlannerDashboard
- draws curved roads, centers the map, added zoom and drag.

ISSUES I HAD
- the map path was wrong at first, the file was in the data folder
-  most routes show UNSAFE because SafetyChecker counts every turn, needs fixing in SafetyChecker

week 6/iteration 6

1. OsmMapLoader
- fixed a bug where load(InputStream) closed the stream even though the
  javadoc says it doesn't. java's XML reader closes it at the end of the
  file, so now it reads through a wrapper that ignores close().
- added OsmMapLoaderTest (53 tests). each test builds a small OSM file in
  memory and checks what comes out:
    - bad files (no bounds, broken xml, no drivable roads) throw IOException
    - intersections are named after their streets, repeats get "(2)", and it
      falls back to the ref tag ("I 5") or the road type when there's no name
    - two-way streets become two roads, one-way streets stay one way
    - private, closed and reversible roads and footpaths are left out
    - nodes outside the bounds box are cut off
    - ways split at a speed change are merged into one road
    - speed limits in mph and km/h, and the defaults when there's no tag
    - roads keep their curved shape, reversed for the way back
2. Road
- added 17 tests to RoadTest: getShape/setShape (copies, bad points),
  hasDelay, equals/hashCode, and more bad-input checks.
3. RoutePlanner
- added 26 tests to RoutePlannerTest: findAlternativeRoutes, normal vs
  simulated time, getTravelTime, and weather with EnvironmentSimulator
  (snow can change which route is fastest because traffic delays don't
  slow down with the weather).
4. PlannerDashboard
- Reset View button on the map, View > Reset Map View (Ctrl+0), and
  double-click still resets.
- the map fits the actual roads instead of starting at (0, 0), so there's
  no empty corner.
- the map now fills the window: it's stretched to fit, and View > Stretch
  Map to Fill Window turns that off to see the real shape.
- the safety log is under the map with a bar you can drag to resize or
  hide it.
- you can't drag the map off the screen anymore: it stops at its edges,
  and doesn't move at all when zoomed out.
- intersection names near the right edge go on the left so they aren't
  cut off.

ISSUES I HAD
- the map didn't fill the screen because the Seattle map is tall and
  narrow and the panel is wide. fixed it by stretching it with an option
  to turn that off.
- scrolling fast to zoom made the map disappear, because the zoom used the
  position from the last time the map was drawn. now it works it out
  every time you scroll.
- the stream closing bug only showed up because of the new test.

Week 1/Iteration 1
Anjana Virani

WHAT I WORKED ON
- CarPlannerApp (controller): program entry point that builds a sample
  city map and opens the dashboard.
- PlannerDashboard (view): main GUI with File/Help menus, start/end
  route input, map drawing with route highlighting, and a safety log.
- Javadoc for both classes, YouTrack tickets and time logging, and
  committing my code to GitHub.

ISSUES I HAD
1. My classes were in a different package from my teammates' classes.
   I moved them into the controller and view packages and fixed the
   imports.
2. My code used the UML method names, but MapGraph and Road were
   written differently (for example, Road stores intersection IDs
   instead of Intersection objects). I updated my code to match.

3. This was my first time using YouTrack and Git in IntelliJ, so it
   took time to learn them.

Week 2/ Iteration 2
   Anjana Virani
WHAT I WORKED ON
- PlannerController (controller): new class that connects the GUI to the
  model so the program follows MVC. It checks the route input, asks the
  RoutePlanner for a route, and tells the dashboard what to show. It also
  passes simulation changes (weather, traffic, blocked roads and
  intersections) to the EnvironmentSimulator and re-plans the route.
- SimulationPanel (view): new control panel on the dashboard for choosing
  the weather, blocking/unblocking intersections and roads, setting
  traffic delays, and resetting all conditions.

ISSUES I HAD
1. Teammates changed the MapGraph, Intersection and RoutePlanner
   constructors, so my code stopped compiling. I updated my code to
   match the new versions.
2. When I opened a pull request to merge my branch into main, there was
   a merge conflict in CarPlannerApp. I tried to resolve it and updated the file.
3. Re-routing around blocked roads depends on RoutePlanner skipping
   blocked roads and intersections, which needs to be confirmed with
   the team.


Week 3/Iteration 3

Anjana Virani

WHAT I WORKED ON
- Hazard display: safety rating next to Plan Route, hazards listed in the
  safety log and marked in orange on the map.
- Safer alternative route shown as a dashed green line.
- Updated CarPlannerApp and PlannerController for the new RoutePlanner
  and SafetyChecker.
- JUnit tests for the safety features

ISSUES I HAD
1. Hazard does not store its location, so I used SafetyChecker's helper
   methods to find where hazards are.
2. Merge conflicts and out-of-date files when merging my branch into main.
3. RoutePlannerTest still used the old RoutePlanner constructor, which
   stopped all tests from compiling. I excluded it locally to run my
   tests and told the author.
Week 4/Iteration 4

Anjana Virani
What i worked on
- File > Save Route (Ctrl+S): saves the current route to the SQLite database with a simulation run 
  (weather, traffic, safety score, normal and simulated travel times) and the hazards found.
- Normal vs simulated travel time shown in the safety log for every route.
- Fixes: traffic hazards now appear on the map, no pop-up on automatic re-plans, and a clear message when
  the start or end is blocked.
- JUnit tests for saving and the fixes (58 tests passing in PlannerControllerTest).

ISSUES I HAD
1. My branch was out of date with main, and IntelliJ settings files (.iml) blocked switching branches and pulling.
2. SQLite driver was not set up on my computer, so saving failed until I added libraries.
3. The database file in the repo used an old table layout, so I deleted it and let the program create a new one.

Week /Iteration 5

Anjana Virani
What I worked on
- File > Export Route Plan (CSV) (Ctrl+E): saves the current route and its hazard analysis as a CSV file that opens in Excel or Google Sheets. 
- The file has a summary (start, end, weather, distance, normal and simulated time, safety score and rating), one row per road, and the list of 
  hazards with a safer alternative route if there is one. This is one of the extra credit items in the project description.
- Added buildRoutPlanCsv, exportRoutePlan and handleExportRoute to PlannerController, and the menu item and Save window to PlannerDashboard.
- Updated Help > Instructions with Load Route and Export Route Plan.
- 11 new JUnit tests for the export (73 tests passing in PlannerControllerTest).

Issues I had

1. Road now stores the traffic delay in minutes instead of hours, so I matched that in the export.
2. My branch was behind main, and IntelliJ settings files (.iml, .idea) and my local database file blocked pulling and merging until 
   I rolled them back or deleted them.
3. The SQLite library setting was lost when I rolled back the .iml file, so the database tests failed until I added the library again.
4. A connection reset error stopped one pull from GitHub, so I had to try again.

Week 6/ Iteration 6

Anjana Virani (13 hours)

What I worked on
- Fixed the Simulation panel drop-downs so long Seattle street names fit
  (fixed width, wider list sorted A-Z, full name as a tooltip).
- Completed the Javadoc in the controller and view classes.
- Merged my work with my teammates' changes and tested the app with the
  real map. All 101 PlannerControllerTest tests pass.
- Extra credit: a small car drives along the planned route and slows down
  on slow roads and traffic (View > Drive Car Along Route, Ctrl+D).

Issues I had
1. Merge conflicts in PlannerController, PlannerDashboard and SimulationPanel
   because teammates changed the same files. I combined both versions.
2. The SQLite library got disconnected after rolling back IntelliJ settings,
   so saving failed until I added it again.