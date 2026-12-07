# Mini Airways

A Mini Metro and Mini Airways inspired game, taken to the skies. This game was
made for the final project of the CIS 1200 course at the University of the
Pennsylvania.

## Game Overview

In this game, you act as the orchestrator of an airline network. You must manage
airplanes and routes to complete passenger journeys and keep airports from
overflowing.

## How to Play

This is pulled directly from the actual "How to Play" description in game:

The goal is simple: deliver as many passengers for as long as possible without
any airports overcrowding. Passengers accumulate over time, and as the game goes
on, new airports will also appear. You have a limited number of planes to
allocate across your routes, so use them wisely!

Here are the tools you get.

- Route building: Drag from one airport to another to create a route
- Route editing: Click a route to select it. The little end handles that appear
  can be used to extend it, or click the red x above a stop to remove that stop.
   - You can make loops! Planes on looping routes only fly in one direction,
     instead of flipping at endpoints.
- Plane managing: After selecting a route, click "+ Plane" or "- Plane" to
  assign or recall planes from a route.
   - Recalled planes will continue on their current route until the next stop, at
     which point they will return to your fleet.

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
   Itineraries are lazily evaluated and cached to improve performance (since it
   is an $O(n^3)$ operation in the worst case, where $n$ is the number of
   airports), and directly use `Airport` instead of `Route` so the same `Leg`
   on a different `Route` doesn't cause any changes to their plans.

2. Collections

   `List` is used extensively to hold objects throughout the code. Every
   instance of `List` in the code is an `ArrayList`. A `List` may hold
   `Airport`, `Airplane`, or `Route` objects. An `Airport` stores any waiting
   `Passenger` in a `Queue`, which is instantiated as an `ArrayDeque`. A
   `Passenger` waiting for a transfer joins at the back of the queue. When an
   `Airplane` signals it is ready to leave, the `Airport` it is at scans the `Queue`
   in arrival order and boards any `Passenger` whose next stop matches the
   destination of the `Airplane`, up to its capacity. If a `Passenger` is waiting
   for a different flight, they keep their place in the `Queue` and are untouched.
   The itinerary cache is implemented as a `Map` (`HashMap`) from `Airport` to
   `Set` of `Airport` (`HashSet`) to prevent duplicates when constructing itineraries.

3. File I/O

   I designed a CSV map format that stores one `Airport` per row, in the form of
   its normalized coordinates and its opening time. I used normalized
   coordinates because I didn't want the game to depend on a specific size
   factor, so the game will auto-resize to any window size (at least it did in
   my testing). The opening time allows for specifying which `Airport` start out
   open, and any `Airport` that will generate where later on. The game can use the
   default map provided or a custom file chosen by the player (which uses
   `JFilePicker` to pick the file). I didn't want to include any dependencies,
   so I have written a small CSV parser using `BufferedReader` that reports an
   error message if it fails to parse the document correctly. The game opens any
   starting `Airport` immediately, and any remaining `Airport` are added at
   their specified times.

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

I originally planned to use a 2D array to represent the map. However, I instead
opted to use the pixel coordinates provided by swing, offsetted so as to center
the map on the screen. Instead, I went for Complex Game Logic, which I have
explained before as being the `Passenger` routing and replanning system that
works via BFS and updates dynamically on network changes. I also changed the
File I/O a bit. As is visible in the commit history, the original File I/O
implementation used JSON to load maps. Little did I know that JSON parsers are
not in fact that simple, so I had Google's parser, Gson, as a dependency. I then
read that code with outside dependencies wouldn't compile in Gradescope and
foolishly didn't read the part saying that I could just email about this. So, I
switched the file type to CSV, which is both simpler and more sensible here,
seeing how little info there is to save. I think it was overall more beneficial,
as I also got the experience of writing a simple parser by hand. And speaking of
saving, instead of saving the game, I used File I/O for map loading, because of
it being easier to reason about and not needing that external dependencies.

## Project layout

- `src/main` contains the Java game code.
- `src/test` contains the JUnit tests.
- `files/` contains the bundled CSV map and other assets. Maven puts the CSV
  files on the runtime classpath.
