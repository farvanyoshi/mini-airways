# Mini Airways

A Mini Metro and Mini Airways inspired game, taken to the skies.
This game was made for the final project of the CIS 1200 course at the University of the Pennsylvania.

## Game Overview
In this game, you act as the orchestrator of an airline network. You must manage airplanes and routes
to complete passenger journeys and keep airports from overflowing.

## How to Play
This is pulled directly from the actual "How to Play" description in game:

The goal is simple: deliver as many passengers for as long as possible without any airports overcrowding.
Passengers accumulate over time, and as the game goes on, new airports will also appear.
You have a limited number of planes to allocate across your routes, so use them wisely!

Here are the tools you get.
- Route building: Drag from one airport to another to create a route
- Route editing: Click a route to select it. The little end handles that appear can be used to extend it, or click the red x above a stop to remove that stop.
    - You can make loops! Planes on looping routes only fly in one direction, instead of flipping at endpoints.
- Plane managing: After selecting a route, click "+ Plane" or "- Plane" to assign or recall planes from a route.
    - Recalled planes will continue on their current route until the next stop, at which point they will return to your fleet.

## The Four Design Concepts
As part of the homework project, we were supposed to implement four core concepts covered in the class.
The four concepts I had originally chosen were 2D Arrays, Collections, File I/O, and JUnit testable components.
However, I have replaced 2D Arrays with Complex Game Logic.

1. Complex Game Logic
I used a BFS (breadth-first search) algorithm to calculate passenger itineraries through a graph representation between airport
through all currently active routes the player has. So, routes that have no planes on them are not used in building the graph,
and for loops, their direction is also accounted for. On any edits to a route or the planes on it, passengers keep their
current itinerary if it works and look for a new one if a connection disappears. This means that if a faster route has opened up, they will not take it, to ensure parity with real life, where people don't generally reschedule plane tickets on the fly
(no pun intended). Itineraries are lazily evaluated and cached to improve performance (since it is an O(n^3) operation in the
worst case, where n is the number of airports), and directly use airports instead of routes so the same leg on different routes
doesn't cause any changes to their plans.

2. Collections
Lists are used extensively to hold objects throughout the code. Every instance of List in the code is an ArrayList. These Lists
hold all Airports, Airplanes, Routes, all routes to be retired once the plane on them lands, and itineraries. Airports store
their waiting Passengers in a Queue, which is instantiated as an ArrayDeque. Passengers waiting for a transfer join at the back
of the queue. When a plane signals it is ready to leave, the Airport it is at scans the Queue in arrival order and boards
Passengers whose next stop matches the Airplane's destination, up to the Airplane's capacity. If a Passenger is waiting for a
different flight, they keep their place in the Queue and are untouched. The itinerary cache is implemented as a Map (HashMap)
from Airports to Sets of Airports (HashSet) to prevent duplicates when constructing itineraries.

3. File I/O
I designed a CSV map format that stores one airport per row, in the form of its normalized coordinates and its opening time.
I used normalized coordinates because I didn't want the game to depend on a specific size factor, so the game will auto-resize
to any window size (at least it did in my testing). The opening time allows for specifying which airports start out open, and
what airports will generate where later on. The game can use the default map provided or a custom file chosen by the player
(which uses JFilePicker to pick the file). I didn't want to include any dependencies, so I have written a small CSV parser using
BufferedReader that reports an error message if it fails to parse the document correctly. The game opens the starting airports
immediately, and the remaining airports are added at their specified times.

4. JUnit Testable Component


## Changes From Proposal

## Project layout
- `src/main` contains the Java game code.
- `src/test` contains the JUnit tests.
- `files/` contains the bundled CSV map and other assets. Maven puts the CSV files on the runtime classpath.