# Mini Airways roadmap (route-based)

Decision: routes are ordered stops that planes ping-pong along. Legs belong to routes. Passengers keep a planned itinerary and replan only when the network changes. See `CODEX_IDEA.md` for the interaction details.

Do these in order. Each step should leave the game runnable.

## 1. Mutable `Route` and arrival-based planes
- Turn `Rotation` into a mutable `Route`: stops, color, and methods to append, trim, and delete stops. Rebuild the cached legs on edit.
- `Airplane` tracks `(stopIndex, direction)` instead of a leg index. On arrival at a stop, it picks its next leg from the route.
- Add an arrival hook in `Airplane.advance()` that reports the current airport and next stop.
- Apply edits only at arrival. Planes on a deleted route land first, then return to the fleet.
- Keep `setupDemoGame()` working as a smoke test.

## 2. Fleet and input
- Add a fleet counter in `GamePanel` with free and assigned planes.
- Implement `mousePressed`: click airport A, then airport B, to create a route and auto-assign one free plane.
- Click a route end, then a new airport, to extend it.
- Add a separate action to assign or recall a plane.
- Add point-to-segment hit-testing on `Leg` so routes can be selected. A route list in the UI can cover overlapping routes.
- Stagger a new plane's start position so planes on one route don't bunch.

## 3. Airports and passengers
- Add an airport opening schedule, so `airports` grows over time.
- `Airport` is a record, so keep passenger queues in a `Map<Airport, Queue<Passenger>>`.
- Add `Passenger` with a destination, a planned itinerary, a `planIndex`, and a `networkVersion`.
- Spawn passengers at open airports on a timer. Choose destinations from the other open airports.

## 4. Routing and boarding
- Build an airport graph from consecutive stops of routes that have at least one plane. Rebuild it when `networkVersion` changes.
- Plan with BFS. Store the itinerary on the passenger.
- At each plane's arrival: passengers whose plan says to get off do so, then waiting passengers board if the plane's next stop matches their plan, up to capacity.
- Replan a passenger when its stored version is stale, at an airport or on landing. If there's no path, it waits and retries.

## 5. Game rules
- Add capacity per plane.
- Add a wait timer per airport or passenger, and a lose condition such as an overcrowded airport.
- Add a score, for example passengers delivered.
- Grant new planes over time or on score.

## 6. Polish (only if time remains)
- Highlight the selected route.
- Draw a shared corridor once. Parallel lanes are optional.
- Show passenger counts at airports and on planes.
- Dijkstra with a transfer penalty instead of BFS.
- Curved legs: canonicalize endpoint order and scale the offset. Skip them for Monday.

## Tests to write as you go
- `Route` edits keep the plane's position valid.
- A deleted route returns its planes to the fleet.
- BFS finds a transfer path, and a version bump triggers a replan.
- A passenger only boards a plane whose next stop matches its plan.

## Monday cut line
Keep steps 1 to 4 plus a basic score and lose condition. Cut step 6 first, then plane capacity detail.
