# Mini Airways

A Mini Metro and Mini Airways inspired game, taken to the skies. This game was
made for the final project of the CIS 1200 course at the University of the
Pennsylvania.

## Game Overview

In this game, you act as the orchestrator of an airline network. You must manage
airplanes and routes to complete passenger journeys and keep airports from
overflowing.

## How to Play

Here’s a summary of the in-game **How to Play** instructions.

The goal is simple: deliver as many passengers for as long as possible without
any airports overcrowding. Passengers accumulate over time, and as the game goes
on, new airports appear and passengers arrive more often. You have a limited
number of planes to allocate across your routes, so use them wisely!

Here are the tools you get.

- Route building: Drag from one airport to another to create a route
- Route editing: Click a route to select it. The little end handles that appear
  can be used to extend it, or click the red x above a stop to remove that stop.
   - You can make loops! Planes on looping routes only fly in one direction,
     instead of flipping at endpoints.
- Fleet: A new route gets a plane automatically if one is free.
   - Earn one extra plane each minute for the first four minutes.
   - Drag the plane button at the bottom onto a route to add a plane at the
     nearest stop.
   - Drag a flying plane back onto the fleet button to recall it after landing.
   - A gray fleet button has no free planes, but can still accept recalls.
- Route colors: The bottom-right dots are bright for routes in use and muted
  for available colors. You can have up to six routes at once.
- Pause: Freeze the clock while you edit routes or drag planes. Use the panel on
  the right to resume, save an `.airmap` file, or go home.
- Saved games: Resume a paused round or load an `.airmap` file from Home.
  The CSV map picker starts a new round.

## The Four Design Concepts

As part of the homework project, we were supposed to implement four core
concepts covered in the class. The four concepts I had originally chosen were 2D
Arrays, Collections, File I/O, and JUnit testable components. However, I have
replaced 2D Arrays with Complex Game Logic.

1. Complex Game Logic

   I used a BFS (breadth-first search) algorithm to calculate `Passenger`
   itineraries through a graph representation of all `Airport` objects through
   any currently active `Route` the player has. So, any `Route` that has no
   `Airplane` on it is not used in building the graph, and for loops, their
   direction is also accounted for. On any edits to a `Route` or an `Airplane`
   on it, any `Passenger` keeps their current itinerary if it works and look for
   a new one if a connection disappears. This means that if a faster `Route` has
   opened up, they will not take it, to ensure parity with real life, where
   people don't generally reschedule plane tickets on the fly (no pun intended).
   I cache itineraries by origin and destination. Each uncached search takes
   O(V + E) in the worst case, where V is the number of airports and E is the
   number of directed connections. Itineraries store airports, so changing
   which route serves a connection needn’t invalidate a passenger’s trip.

2. Collections

   The game uses `ArrayList` for collections it edits, including its airports,
   airplanes, and routes. An `Airport` stores any waiting
   `Passenger` in a `Queue`, which is instantiated as an `ArrayDeque`. A
   `Passenger` waiting for a transfer joins at the back of the queue. When an
   `Airplane` signals it is ready to leave, the `Airport` scans the `Queue` in
   arrival order and boards passengers whose next stop matches the plane’s
   destination, up to its capacity. Passengers waiting for a different flight
   keep their place in the queue.
   The routing graph maps each airport to a set of its neighbors, which removes
   duplicate connections. A separate map caches itineraries by airport pair.

3. File I/O

   CSV files define new scenarios. Each airport row gives its normalized
   coordinates and opening time in seconds. The game reads the bundled
   `files/default.csv` or a custom map selected with `JFileChooser`.

   An `.airmap` file saves a round in progress. Its first line is elapsed game
   time in seconds. The tagged, comma-separated rows that follow store open and
   scheduled airports, routes and their ordered legs, the score, the free
   fleet, and time toward the next passenger spawn. Plane records include
   flight progress, direction, ground wait, and pending recalls. Passenger
   records preserve queue and cabin order, destinations, and remaining stops.
   Loading resumes midflight, even for a leg removed after takeoff. Future
   passenger spawns remain random, and transient UI state such as a selected
   route is reset.

   The reader validates save records and their references before replacing the
   current round. The writer uses a temporary file so a write failure doesn’t
   leave a partially written save at the destination. File errors appear in a
   popup, and malformed save records report their line numbers. The game uses
   Java’s built-in text I/O without a serialization library.

4. JUnit Testable Component

   The logic of the game exists in a `GameState` that can be tested
   independently of the `Swing` interface. `GamePanel` handles the timer, mouse
   input, and drawing (I guess it would be the controller in the
   Model-Value-Controller model?). Elapsed time is passed onto the `GameState`,
   which updates the simulation. `GameStateTest` calls directly on the
   `GameState` to verify the functionality of the game, without needing to go
   through the `Swing` interface. `GamePanelTest` checks the `Swing` behavior,
   so input and drawing things. `AirwaysTest` is another implementation of
   testing on JUnit Testable Component, like `GameStateTest`. In that case, it
   is individual game objects being tested: `Route`, `Airport`, and
   `Airplane`.

## Changes From Proposal

I originally planned to use a 2D array to represent the map. I ended up storing
airports in map coordinates and scaling and centering the map in the window.
I went for Complex Game Logic, which I have
explained before as being the `Passenger` routing and replanning system that
works via BFS and updates dynamically on network changes. I also changed the
File I/O a bit. As is visible in the commit history, the original File I/O
implementation used JSON to load maps. Little did I know that JSON parsers are
not in fact that simple, so I had Google's parser, Gson, as a dependency. I then
read that code with outside dependencies wouldn't compile in Gradescope and
foolishly didn't read the part saying that I could just email about this. So, I
switched the file type to CSV, which is both simpler and more sensible here,
seeing how little info there is to save. I think it was overall more beneficial,
as I also got the experience of writing a simple parser by hand. CSV sets up
new scenarios, and the separate `.airmap` format saves and resumes whole rounds.

## Project layout

- `src/main` contains the Java game code.
- `src/test` contains the JUnit tests.
- `files/` contains the bundled CSV map and other assets. Maven puts the CSV
  files on the runtime classpath.
