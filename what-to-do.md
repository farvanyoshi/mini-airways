# Mini Airways roadmap (route-based)

- Add an airport opening schedule, so `airports` grows over time.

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
