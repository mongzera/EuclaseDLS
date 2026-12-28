# EuclaseDLS technical specification

[README](../README.md) | [Decision record](decisions.md) | [Java source](../src/main/java/com/mongzera/euclasedls/)

This document describes the current desktop implementation. The Maven project targets Java 21. Project files and component files each carry their own format version, currently 1.

## Runtime boundaries

| Package | Responsibility | Principal types |
| --- | --- | --- |
| `sim.nodes`, `sim.gates` | Binary state, listeners, primitive operations | `Node`, `Gate`, `PrimitiveGate` |
| `sim` | Event delivery and signal resolution | `SimulationEngine`, `SimulationClock`, `NodeLink` |
| `sim.circuit` | Hierarchy, named terminals, bus grouping, standard circuits | `CircuitDefinition`, `Circuit`, `TerminalNode`, `Bus`, `StandardCircuits` |
| `persistence` | Component encoding, validation, discovery and archival | `CircuitJson`, `ComponentLibrary` |
| `graphics` | Editor state, actions, project persistence and Graphics2D painting | `CircuitEditor`, `CircuitCanvas`, `CircuitDocument`, `CircuitProject` |

`Main` schedules editor creation on the Swing event dispatch thread. FlatLaf supplies the Darcula theme. The simulator can run without Swing. Drive each live graph from one thread at a time. The thread-local queue scopes a tick to its caller and provides no cross-thread synchronization.

## Adding an editor component

Follow the [node, gate and circuit walkthroughs](adding-components.md) for worked examples from evaluation to UI and persistence.

1. Implement the logic in `sim` and test it without Swing. A primitive needs a `GateDefinition.Basic` factory. Use a `CircuitDefinition` for logic composed from existing gates.
2. For a new built-in kind, add a stable `CircuitGate.Kind` and register its palette label, factory and painter in `ComponentRegistry`. Primitive symbols use the same painter in the palette and on the canvas. Standard reusable circuits come from `StandardCircuits.ALL`.
3. Put device clicks and status updates in `DeviceInteraction`. Keep Swing configuration prompts in `graphics.dialogs.DeviceDialogs`. The mouse controller handles gesture ordering, selection and wiring.
4. Define shared local drawing and hit bounds in `graphics.canvas.DeviceGeometry`. Use the gate transform for world coordinates. Check all four rotations.
5. For persistent settings, add a typed `ComponentConfig` and map its fields at the `CircuitProject` file boundary. Verify project reload, copy-paste and Undo. Reusable logic with new parameters also needs a component JSON mapping.

## Signal propagation

1. A node stores a binary byte. Writing zero gives LOW and any nonzero byte gives HIGH. A stable node ignores writes of its existing value. Registering a listener synchronizes it with the current state.
2. An outer `SimulationEngine.tick(writes)` runs the writes, then drains an `ArrayDeque` in FIFO order. Nested ticks run their writes immediately and share the active queue. Each accepted change schedules its listeners with the captured value.
3. `NodeLink` responds to emitter changes by reading the current emitter states. Any HIGH emitter resolves HIGH. With no HIGH emitters the result is LOW. Receivers follow that result. A receiver change cannot drive the link.
4. Gate evaluations can enqueue further notifications. Once the outer call returns, all queued work has run. The return value counts nodes suspended in that tick. A nested call only sees the count so far.

**Feedback limit.** Each node accepts up to 64 changes in a tick. The next attempted transition is rejected. The node keeps its last value, reports suspension once, and ignores further writes for that tick. Other nodes continue processing. An unstable marker remains until the node is driven again in a later tick. The editor uses orange to warn about instability.

A NOR SR latch can settle and hold state. An inverter fed back into itself can exhaust the limit. The limit is a heuristic, so a heavily switching acyclic path can also trigger it. Treat downstream values from a suspended signal as unreliable. A tick has no physical time unit, propagation delay, or periodic clock.

## Advancing simulated time

`SimulationClock.advance(milliseconds)` takes elapsed time from its caller and returns whether any timed outputs changed. It advances delays up to each oscillator edge, then batches coincident oscillator transitions in one `SimulationEngine.tick`. A headless caller can supply an exact interval. The Swing canvas supplies wall-clock intervals and requests repaints.

`CircuitDocument.simulationClock()` gathers live oscillator and delay instances, including delays in nested circuits. Rebuild the device list after changing the graph. Elapsed phase and pending edges belong to the live devices, so refreshing the list preserves them.

## Oscillator terminals

Each oscillator starts LOW. The placement fields `lowMillis` and `highMillis` each accept 1 to 10,000 ms and default to 500 ms. Their sum is the full cycle. Older projects convert each duration to the nearest millisecond on load. Changing timing restarts the current level. Stopping drives LOW. Project snapshots and clipboard copies preserve both durations and the run setting. Component export exposes a named clock input.

A shared Swing timer samples elapsed time about every 16 ms and caps each update at 50 ms. Updates split at edge boundaries so downstream gates receive even pulses too short to display. Edges due together share a tick and leave history unchanged. A busy event thread can slow the clocks.

## Delay nodes

`DelayGate` implements a one-bit transport delay. Both edges of a short pulse are queued in order. Each delay starts LOW. The default is 500 ms. Right-clicking the block changes the duration in 1 ms steps from 1 to 10,000 ms. Changing it discards pending transitions and resamples the current input.

The shared timer runs whenever a delay is present, including inside a custom component. `DelayGate.advance` advances all delays to each due instant before applying their outputs in a simulation tick. This keeps chained delays independent of placement order. Timing follows the same elapsed-time cap as oscillators. Projects and clipboard copies preserve `delayMillis`. Rebuilding a circuit reconstructs the queue from current inputs and discards in-flight pulses.

## Wiring, hierarchy and buses

- The editor checks placement membership, port indices, equal widths, and a single driver per target port. An output can fan out to multiple inputs. A bus wire expands to one link per source bit.
- `CircuitDefinition` holds ordered terminal names, port widths, local component IDs and connections. Instantiation creates fresh gates and terminals. Separate placements can share a definition while retaining independent state.
- `Circuit` acts as a gate. Its named input and output terminals bridge the boundary. Signal feedback is allowed. Recursive containment, duplicate gates, invalid endpoints and multiple drivers for a circuit input endpoint are rejected.
- A scalar port has width 1. Buses contain 2 to 32 consecutive nodes, least significant bit first. `Bus.write` batches updates in one tick and rejects unsigned values outside the width. `Bus.read` returns a Java `long` so all unsigned 32-bit values fit.
- Splitters and combiners preserve bit indices. For example, widths `[4, 4, 1]` group nine logical inputs into two operands and a carry. The carry is logical bit index 8 and visible port index 2.

## Component JSON v1

A minimal one-bit pass-through connects the first input to the first output directly.

```json
{
  "version": 1,
  "circuit": {
    "name": "Pass",
    "inputs": ["A"],
    "outputs": ["Y"],
    "components": [],
    "connections": [
      { "source": "$input", "output": 0, "target": "$output", "input": 0 }
    ]
  }
}
```

| Field | Contract |
| --- | --- |
| `name` | Nonblank circuit name. |
| `inputs`, `outputs` | Ordered bit labels. Position determines the zero-based pin index. |
| `inputWidths`, `outputWidths` | Optional arrays. Each width is 1 to 32 and each array must cover its corresponding labels exactly. Omission gives scalar ports. |
| `components` | Each entry has a local `id` and a `type` from `GateDefinition.Basic`, `DELAY` with integer `delayMillis`, or `CIRCUIT` with an embedded `definition`. |
| `connections` | Source ID and output bit index paired with target ID and input bit index. The reserved endpoints `$input` and `$output` refer to the enclosing circuit. |

`CircuitJson` uses strict Gson parsing and validates by instantiating the definition. Export requires at least one output terminal and every exposed output must be connected. Buttons become inputs. Indicators, notes and coordinates stay in the editor. See the [4-bit adder](../examples/components/4-bit%20Adder.json) for a larger example.

The library scans JSON files directly inside the components folder. Invalid entries produce diagnostics while valid files remain available. A refresh replaces library entries by path. The archive directory is outside the scan. Repeated deletions use distinct filenames.

## Editable projects and history

`CircuitSnapshot` captures a whole graph or selection. Each placement carries an immutable `ComponentConfig` for its device settings. The clipboard uses selection-relative coordinates and retains only wires with both endpoints selected. Project history uses world coordinates. Both restore through `CircuitSnapshot.place`, creating fresh devices before reconnecting wires.

`CircuitProject` pairs a snapshot with a viewport. Its private file records map typed settings to the flat version 1 JSON fields and handle older oscillator settings.

`CircuitProject` serializes a version, viewport, ordered `gates` and `wires` to a `.euclase` file. Placements carry kind, position, label, rotation, optional custom definition and applicable input, switch or bus values. A wire references source and target placement indices and their visible port indices. Reordering placements requires remapping wire references.

Driven input values are recomputed when connections are restored. A project records the design and input settings. It does not checkpoint pending events or guarantee restoration of a feedback loop's internal state.

`EditorHistory` retains up to 100 circuit snapshots for Undo. Undo and Redo preserve the current viewport. A fresh edit clears redo history. `ProjectMenu` tracks a save checkpoint. Palette files and Help edits are outside canvas history.

## Distribution and verification

[Windows packaging](../package-windows.ps1) reads the Maven version, bundles runtime dependencies, generates a multi-size ICO from the PNG logo, and uses JDK 21 jpackage for the application image and installer. WiX 3 builds the installer. The portable ZIP includes the application image. CommonMark renders bundled or user-edited Help pages.

Run `mvn test "-Djava.awt.headless=true"`. The [simulation tests](../src/test/java/com/mongzera/euclasedls/sim/) cover gates, links, hierarchy and queue behavior. The [editor tests](../src/test/java/com/mongzera/euclasedls/graphics/) cover wiring, buses, examples, feedback, projects, history, library and Help. Separately check the installed app, icons, dialogs and pointer interactions on Windows when changing packaging or presentation.
