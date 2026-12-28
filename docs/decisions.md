# EuclaseDLS design decisions

[README](../README.md) | [Technical specification](technical-specification.md)

These notes summarize the choices behind the current implementation. Each entry records the problem, the approach taken and a consequence for future changes.

## 1. Keep simulation independent of rendering

A gate should behave the same in a unit test and on the canvas. Nodes, links, gates and circuits live in the simulation packages. Swing and Graphics2D handle interaction and presentation. FlatLaf changes the controls without changing the signal model.

**Consequence.** New visual devices need an explicit mapping to simulation nodes. Keep coordinates, mouse events and paint colors in the editor.

## 2. Compose circuits from reusable definitions

Building a working 4-bit adder made reuse a practical requirement. A circuit exposes ordered terminals through the gate interface. An immutable definition describes its parts and wiring. Each placement instantiates its own graph.

**Consequence.** Two adders can receive different operands safely. Each copy costs memory and simulation work. Pin order is part of the external interface, so changing a label is safer than reordering pins.

## 3. Separate reusable logic from editable projects

Reusing an adder requires its interface and behavior. Resuming an editing session also requires positions, rotation, notes and a viewport. Component JSON and project snapshots serve these different purposes. Both embed the definitions they need.

**Consequence.** Projects remain portable when a library file moves or disappears. Editing a library definition does not update existing placements. Embedded definitions can increase file size.

## 4. Use a file-based component library

A directory of JSON files keeps custom components easy to inspect, share and back up. Startup and Refresh scan one directory level. Deleting a library component moves it into a recoverable subdirectory. Removing an external palette entry leaves the source file alone.

**Consequence.** Files can be restored with ordinary file operations. Canvas Undo is separate from library recovery. A broken JSON file should leave the rest of the palette usable.

## 5. Keep canvas and history operations simple

The editor maps world coordinates into a movable viewport so circuits can grow beyond the initial window. Undo and Redo reuse project snapshots, including the wiring required to reconstruct a selection after deletion.

**Consequence.** Snapshot history is straightforward to verify but grows with circuit size. The editor bounds the number of stored undo entries. Revisit incremental history if measurements show a problem on large designs.

## 6. Represent buses as ordered groups of bits

The original scalar gates and connections already work. Grouping consecutive nodes into ports lets a bus connect to existing logic through a splitter or combiner. Bit 0 comes first. The example adders place all A bits before B bits, followed by carry-in.

**Consequence.** A single visible wire can trigger several scalar updates. Batched writes let gates observe a complete input word. Persistence must distinguish a port index from a bit index.

## 7. Preserve combinational settling with a FIFO queue

Recursive callbacks consumed stack space along deep paths and could overflow on feedback. Phase 11A introduced a queue scoped to the outermost tick. Callers can still set an input and read the settled outputs synchronously.

**Consequence.** Propagation depth no longer determines callback stack depth. Event order still matters during transients. The queue alone cannot terminate an oscillating loop.

## 8. Limit oscillation locally

Phase 11B allows feedback that settles, including an SR latch. A global event budget could stop unrelated outputs midway through an update. The engine instead suspends an individual node when it tries to exceed 64 changes in one tick. The editor flags instability and a later drive can retry.

**Consequence.** The limit bounds repeated switching without a graph analysis pass. It cannot prove a cycle exists or identify the entire loop. A retained binary value on an unstable path is unsuitable as a verified result.

## 9. Defer truth-table optimization

Direct simulation preserves internal structure and supports feedback. Precomputing every input combination grows exponentially with the number of input bits. A latch also depends on prior state, so current inputs alone cannot describe its behavior.

**Status.** Deferred. If profiling identifies a bottleneck, consider an opt-in path for small, demonstrably combinational definitions and compare it against the existing simulator.

## 10. Ship editable help and reproducible build inputs

Markdown keeps guides, shortcuts and author information editable outside Java source. CommonMark handles rendering. Bundled pages provide defaults and per-user files preserve edits across upgrades.

Windows builds derive filenames from the Maven version and icons from the same PNG used by Swing. A clean build previously lost WiX when the build output directory disappeared. The build now caches a checksum-verified WiX download under `.tools/`.

**Consequence.** Local Help overrides can hide updated defaults. Offline packaging requires a populated Maven cache and available WiX tools. The JAR-only build remains available without WiX.

## 11. Separate elapsed time from signal settling

Phase 12A moved oscillator and delay scheduling into `SimulationClock`. The editor owns the Swing timer and limits elapsed wall time after a stall. Headless tests advance simulated time directly. Each edge still uses the existing queue to settle signal changes.

**Consequence.** Changing display refresh behavior leaves device timing rules in one place. The editor must refresh the clock's device list when the circuit changes.

## 12. Share placement snapshots across editing operations

Phases 12B and 12C replaced duplicate clipboard and project capture logic with typed component settings and a shared graph snapshot. A selection uses a different coordinate origin and excludes external wires. The project codec keeps existing version 1 field names.

**Consequence.** A new device setting needs a typed representation and a file mapping. Clipboard, Undo and Redo all use the same restore path. Pending transitions remain runtime state.

## 13. Register components explicitly and keep device actions local

Phases 12D through 12F put built-in palette entries, primitive factories and symbols in `ComponentRegistry`. The editor can now select a factory independently of its enum name. Device actions live in `DeviceInteraction`, while control geometry is shared by painters and hit tests.

**Consequence.** Adding a primitive has one registration point. A device with a new interaction or persistent setting still needs explicit behavior and file mapping. No reflection or plugin discovery is required.

## 14. Keep edit history separate from viewport state

Phases 12G and 12H moved the bounded Undo and Redo stacks into `EditorHistory`. Only circuit snapshots enter these stacks. Swing dialogs and canvas geometry have their own packages. Editor classes that share package-private placement data stay together.

**Consequence.** Undo leaves the current pan and zoom intact. Project files still store the viewport. The history model can be tested without constructing a Swing canvas.
