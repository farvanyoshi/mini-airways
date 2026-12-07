# Mini Airways roadmap (route-based)

## Done

- Create, extend, close, and delete routes. Highlight the selected route and show its edit handles.
- Assign and recall planes. Keep deleted routes visible until their last plane lands.
- Spawn passengers, plan trips with BFS, and replan when service changes or passengers land.
- Enforce plane capacity, show waiting counts at airports, and track completed journeys in the HUD.

## Remaining gameplay and assignment work

1. **Finish a playable round.** End the game when an airport's waiting count exceeds its capacity. Stop the simulation and show the total completed journeys on an end screen.
2. **Make restart reset the whole game.** Clear airports, active and retiring routes, planes, the graph, and selection and drag state. Reset the score, HUD, fleet count, spawn timer, and tick timestamp before starting again.
3. **Tune capacity and spawning together.** The current starting values are 120 seats per plane, 1,000 waiting spaces per airport, and 0–79 new passengers every four seconds. Play a round from the starting airports and see whether the queues build at a manageable pace and whether the overload rule kicks in when expected.
4. **Load a playable scenario from a file.** Store airport IDs, coordinates, and opening times in the scenario. Open the starter airports immediately, then add the others as game time reaches their opening times. This is the File I/O component.

## Tests to add

- **Replanning:** A passenger takes an alternative after a connection disappears. If no path exists, they wait and can resume when service returns.
- **Route deletion:** A recalled plane finishes its flight and returns to the fleet exactly once after landing.
- **Transfer and boarding:** BFS finds a transfer path. The passenger boards only a plane whose next stop matches, and the trip counts once at the final airport.
- **Midflight edits:** Editing a route lets an airborne plane finish its current leg.

## If time remains

- Grant new planes over time or based on score.
- Add a grace period before an overcrowded airport ends the game.
- Show onboard passenger counts.
- Improve drawing and selection where routes overlap.
- Add a transfer penalty to passenger routing.

## Minimum for the demo

Start a game, build routes, complete passenger trips, lose when an airport overfills, and restart cleanly. Load the starting map from a file for the File I/O requirement. If time is tight, keep later airport openings and the optional features for after the core round works.
