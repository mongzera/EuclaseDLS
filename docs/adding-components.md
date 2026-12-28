# Adding nodes, gates and circuits

[README](../README.md) | [Technical specification](technical-specification.md) | [Design decisions](decisions.md)

Start with the behavior you want. The smallest implementation often reuses an existing simulation type.

| What are you building? | Start here | Working example |
| --- | --- | --- |
| A signal source, receiver or named boundary pin | [1. Nodes](#1-nodes) | Oscillator |
| An operation that reads inputs and drives outputs | [2. Gates](#2-gates) | AND, Delay |
| A network of existing operations with named pins | [3. Circuits](#3-circuits) | Half Adder |

## Follow a signal

```text
User action or SimulationClock.advance(ms)
    -> source Node.setState(...)
    -> SimulationEngine queues listener notifications
    -> NodeLink resolves emitters and writes receivers
    -> Gate.onStateChange(...) writes output nodes
    -> further links and gates run until the queue drains
    -> editor repaints the resulting state
```

Evaluation happens on state changes. Painting reads the resulting signals. A normal outer write returns after propagation settles or a node hits the change limit. Use [SimulationEngine](../src/main/java/com/mongzera/euclasedls/sim/SimulationEngine.java).tick for simultaneous writes. Read the outputs after the outer tick returns. [SimulationClock](../src/main/java/com/mongzera/euclasedls/sim/SimulationClock.java) advances elapsed time for oscillators and delays. A propagation tick has no fixed duration.

**Decide what should survive before writing the UI.** A project saves an editable placement. A reusable component saves a logic definition. These are separate contracts.

| Example | Project, clipboard and history | Reusable component JSON |
| --- | --- | --- |
| Oscillator | Name, running flag, HIGH and LOW durations | Named external input pin |
| AND | Placement, rotation, manual inputs and wires | Part with type `AND` |
| Delay | Placement and configured delay | Part with type `DELAY` and `delayMillis` |
| Half Adder | Custom placement with embedded definition | Nested `CIRCUIT` with embedded definition |
| LED | Indicator and wiring | Omitted |

## 1. Nodes

### Evaluation

[Node](../src/main/java/com/mongzera/euclasedls/sim/nodes/Node.java) holds one binary signal. Use `setState`, `setStateOn`, `setStateOff` or `toggle` so listeners, normalization and oscillation protection all run. Direct assignment to the backing field bypasses those mechanisms. [NodeLink](../src/main/java/com/mongzera/euclasedls/sim/NodeLink.java) resolves HIGH when any emitter is HIGH. Receivers never drive the link.

The names below describe **which side of a component boundary** you are on.

| Class | Role on a link | Typical use |
| --- | --- | --- |
| [InputNode](../src/main/java/com/mongzera/euclasedls/sim/nodes/InputNode.java) | Receiver | Input of a gate |
| [OutputNode](../src/main/java/com/mongzera/euclasedls/sim/nodes/OutputNode.java) | Emitter | Output of a gate |
| [InputTerminalNode](../src/main/java/com/mongzera/euclasedls/sim/circuit/InputTerminalNode.java) | Emitter | Named input driving the inside of a circuit |
| [OutputTerminalNode](../src/main/java/com/mongzera/euclasedls/sim/circuit/OutputTerminalNode.java) | Receiver | Named output sampling the inside of a circuit |

Reuse these classes for ordinary pins. Introduce a subclass when the pin itself needs behavior. For example, [OscillatorNode](../src/main/java/com/mongzera/euclasedls/sim/nodes/OscillatorNode.java) extends `InputTerminalNode`, stores HIGH and LOW durations, and advances when elapsed time reaches its next edge.

Here is a headless check using existing classes. Start LOW for 375 ms, then hold HIGH for 125 ms.

```java
var source = new OscillatorNode();
source.setTiming(125, 375);
var receiver = new InputNode();
var wire = new NodeLink();
wire.addNode(source);
wire.addNode(receiver);
var clock = new SimulationClock(List.of(source), List.of());

clock.advance(374);
assertEquals(0, receiver.getState());
clock.advance(1);
assertEquals(1, receiver.getState());
clock.advance(125);
assertEquals(0, receiver.getState());
```

### UI

1. Internal gate pins need no palette entry. For a placeable terminal, add a stable kind in [CircuitGate](../src/main/java/com/mongzera/euclasedls/graphics/CircuitGate.java).Kind.
2. Register a named source in [ComponentRegistry](../src/main/java/com/mongzera/euclasedls/graphics/ComponentRegistry.java) with `source(kind, label, icon, prefix, factory)`. The supplier creates a fresh `InputTerminalNode` per placement. The existing oscillator entry uses `OscillatorNode::new`. A receiver needs its own construction path. Follow `OUTPUT_TERMINAL_NODE` and `terminal()` for a named output, or LED for a display-only sink.
3. Put device actions in [DeviceInteraction](../src/main/java/com/mongzera/euclasedls/graphics/DeviceInteraction.java). A plain input already toggles on click. Add special press, release or configuration behavior only when needed. Use [DeviceDialogs](../src/main/java/com/mongzera/euclasedls/graphics/dialogs/DeviceDialogs.java) for prompts and [TimingControl](../src/main/java/com/mongzera/euclasedls/graphics/dialogs/TimingControl.java) for millisecond fields.
4. Draw the state in [CircuitPainter](../src/main/java/com/mongzera/euclasedls/graphics/CircuitPainter.java) or [DevicePainter](../src/main/java/com/mongzera/euclasedls/graphics/DevicePainter.java). Share local control bounds through [DeviceGeometry](../src/main/java/com/mongzera/euclasedls/graphics/canvas/DeviceGeometry.java) and transform them with `CircuitGate.worldBounds` for hit testing.
5. For a new timed device family, check [CircuitDocument](../src/main/java/com/mongzera/euclasedls/graphics/CircuitDocument.java).simulationClock and the scheduler. The current scheduler explicitly knows oscillators and delays. Registering a palette icon alone cannot advance a new kind of timed device.

### Persistence

- **Project.** Follow [ComponentConfig](../src/main/java/com/mongzera/euclasedls/graphics/ComponentConfig.java).Oscillator through `capture` and `apply`. Map saved fields in [CircuitProject](../src/main/java/com/mongzera/euclasedls/graphics/CircuitProject.java).FileGate.encode and `decode`. The oscillator uses `switchState` for running, plus `highMillis` and `lowMillis`. It restarts LOW. Its current phase stays out of saved state.
- **Component.** `CircuitDocument.toDefinition` assigns external bit indices to input terminals and maps their wires to `$input`. The parent supplies the signal. For a new output terminal, check the explicit output-kind branch and the terminal naming dialog in [CircuitEditor](../src/main/java/com/mongzera/euclasedls/graphics/CircuitEditor.java). Display-only sinks should be recognized by `isDisplay()` so export skips their wires too.

**Verify** initial synchronization, fan-out, independent placements, pause/resume and renaming. See [NodeLinkTest](../src/test/java/com/mongzera/euclasedls/sim/NodeLinkTest.java), [SimulationClockTest](../src/test/java/com/mongzera/euclasedls/sim/SimulationClockTest.java) and [DeviceTest](../src/test/java/com/mongzera/euclasedls/graphics/DeviceTest.java).

## 2. Gates

### Evaluation

Use [Gate](../src/main/java/com/mongzera/euclasedls/sim/gates/Gate.java) as the base class. [AndGate](../src/main/java/com/mongzera/euclasedls/sim/gates/AndGate.java) shows the working pattern. The current [PrimitiveGate](../src/main/java/com/mongzera/euclasedls/sim/gates/PrimitiveGate.java) truth-table callback is empty.

The following example adds an implication operation. It returns LOW only when A is HIGH and B is LOW. This is a tutorial example, not a registered component.

```java
package com.mongzera.euclasedls.sim.gates;

import com.mongzera.euclasedls.sim.nodes.NodeType;

public final class ImpliesGate extends Gate {
    public ImpliesGate() {
        super(2, 1);
    }

    @Override
    public void onStateChange(NodeType type, byte state) {
        boolean a = inputNodes[0].getState() == 1;
        boolean b = inputNodes[1].getState() == 1;
        outputNodes[0].setState((byte) (!a || b ? 1 : 0));
    }
}
```

Read all relevant inputs when computing a result. The callback arguments describe a notification and do not identify an input index. Listener registration immediately synchronizes the current value. For a gate whose evaluation depends on initialized fields, call `super(inputs, outputs, false)`, initialize those fields, then call `listenToInputs()` once. [DelayGate](../src/main/java/com/mongzera/euclasedls/sim/gates/DelayGate.java) demonstrates this ordering.

### UI

1. Add `IMPLIES(ImpliesGate::new)` to [GateDefinition](../src/main/java/com/mongzera/euclasedls/sim/circuit/GateDefinition.java).Basic and `IMPLIES` to `CircuitGate.Kind`. The first is the reusable logic identifier. The second is the editor placement identifier.
2. Inside the static registration block of `ComponentRegistry`, add `gate(IMPLIES, Basic.IMPLIES, GatePainter::drawCustom);`. The registry explicitly pairs the factory and symbol. The generic block renderer is enough to start. Add a dedicated method in [GatePainter](../src/main/java/com/mongzera/euclasedls/graphics/GatePainter.java) if a distinct symbol helps.
3. The ordinary gate path in `CircuitGate` instantiates the definition and takes its input and output arrays. The painter and wiring code derive pin counts from those arrays. A plain combinational gate needs no mouse handler.

### Persistence

**Fixed gate.** `ComponentConfig.None` covers a gate without settings. [CircuitSnapshot](../src/main/java/com/mongzera/euclasedls/graphics/CircuitSnapshot.java) stores manual inputs and restores driven inputs from wires. [CircuitJson](../src/main/java/com/mongzera/euclasedls/persistence/CircuitJson.java) writes a basic part as `{"id":"g0","type":"IMPLIES"}` and reads the type through `GateDefinition.Basic.valueOf`. Treat both enum identifiers as file-format keys. Renaming either requires migration.

**Configurable gate.** Follow Delay if two placements can have different behavior. There are two routes to check.

| Route | Where the value goes |
| --- | --- |
| Save project, copy or undo | Live setting &rarr; `ComponentConfig.Delay` &rarr; snapshot &rarr; `apply`. Project files additionally map the value in `FileGate`. |
| Create reusable component | `CircuitGate.exportDefinition()` &rarr; `GateDefinition.Delay` &rarr; `CircuitJson.encode/decode` &rarr; fresh `DelayGate`. |

A new parameterized definition must be permitted by the sealed `GateDefinition` interface. Export the current value after editing. Capturing the factory default would silently lose the user's setting. For timed gates, also check `Circuit.collectDelays` and `CircuitGate.collectDelays` so nested instances advance.

**Verify** the initial output before toggling anything, every input combination, two independent instances and a JSON round trip. For implication, the ordered results for 00, 01, 10, 11 are 1, 1, 0, 1. See [GateTest](../src/test/java/com/mongzera/euclasedls/sim/GateTest.java), [ComponentRegistryTest](../src/test/java/com/mongzera/euclasedls/graphics/ComponentRegistryTest.java) and [DelayTest](../src/test/java/com/mongzera/euclasedls/graphics/DelayTest.java).

## 3. Circuits

### Evaluation

A reusable circuit is an immutable [CircuitDefinition](../src/main/java/com/mongzera/euclasedls/sim/circuit/CircuitDefinition.java). Calling `instantiate()` builds a live [Circuit](../src/main/java/com/mongzera/euclasedls/sim/circuit/Circuit.java) with independent nodes, gates and links. The parent sees a gate with ordered input and output pins.

Here is a complete Half Adder definition using the public API. The built-in version uses the private builder in [StandardCircuits](../src/main/java/com/mongzera/euclasedls/sim/circuit/StandardCircuits.java) to express the same wiring.

```java
var halfAdder = new CircuitDefinition(
    "Half Adder", List.of("A", "B"), List.of("Sum", "Cout"),
    Map.of("sum", GateDefinition.Basic.XOR, "carry", GateDefinition.Basic.AND),
    List.of(
        new CircuitDefinition.Connection("$input", 0, "sum", 0),
        new CircuitDefinition.Connection("$input", 1, "sum", 1),
        new CircuitDefinition.Connection("$input", 0, "carry", 0),
        new CircuitDefinition.Connection("$input", 1, "carry", 1),
        new CircuitDefinition.Connection("sum", 0, "$output", 0),
        new CircuitDefinition.Connection("carry", 0, "$output", 1)
    ));
```

Each connection is `(source ID, source output bit, target ID, target input bit)`. IDs are local to the definition. The terminal lists determine pin order. The second output above is `Cout` because it targets `$output` index 1. For buses, keep logical bit indices separate from grouped visual port indices. Bit 0 comes first.

### UI

Choose one distribution path.

- **User library.** Wire a circuit on the canvas, name the terminals, connect every output and choose **Create Component**. Save in `~/EuclaseDLS/components/` for automatic discovery. Use **Load Component** for a file elsewhere.
- **Bundled component.** Add a definition factory to `StandardCircuits` and include its result in `ALL`. The registry iterates that list. Its private builder supports `input`, `word`, `gate`, `output` and `build`. The builder's `gate` returns output zero. Use explicit connections for other child outputs.
- **Editable demonstration.** Add a layout to [CircuitExamples](../src/main/java/com/mongzera/euclasedls/graphics/CircuitExamples.java) for the Examples menu. This creates a project users can inspect and modify.

All reusable definitions share `CircuitCanvas.addCircuit` and the `CUSTOM` placement kind. Optional port grouping runs before placement. A new composition needs no new enum constant, painter or JSON type.

### Persistence

Save and reload the definition, then evaluate the restored graph.

```java
Path file = tempDir.resolve("half-adder.json");
CircuitJson.save(file, halfAdder);
var restored = CircuitJson.load(file).instantiate();
SimulationEngine.tick(() -> {
    restored.getInputNode(0).setStateOn();
    restored.getInputNode(1).setStateOn();
});
assertEquals(0, restored.getOutputNode(0).getState());
assertEquals(1, restored.getOutputNode(1).getState());
```

A standalone component has a version and a circuit definition. A nested part has type `CIRCUIT` and embeds the child definition. A project embeds its custom definitions alongside editable placements. Once loaded, the project can reopen without the original library files.

**Verify** all input combinations for small circuits, pin ordering, independent nested copies and reopening after removing the source file. When adding a bundled circuit, extend the expected-result logic in [StandardCircuitsTest](../src/test/java/com/mongzera/euclasedls/sim/StandardCircuitsTest.java). It exercises every entry in `ALL`. See also [CircuitDefinitionTest](../src/test/java/com/mongzera/euclasedls/sim/CircuitDefinitionTest.java), [CircuitProjectTest](../src/test/java/com/mongzera/euclasedls/graphics/CircuitProjectTest.java) and [ComponentLibraryTest](../src/test/java/com/mongzera/euclasedls/graphics/ComponentLibraryTest.java).

## Before submitting

Run `mvn test "-Djava.awt.headless=true"` on JDK 21, or `.\build.cmd -JarOnly` on Windows. The examples above use the project simulation packages, `java.util.List`, `java.util.Map`, `java.nio.file.Path`, and JUnit Jupiter assertions. Use a JUnit `@TempDir Path tempDir` for the file example.

For a visible component, place two copies, rotate one, and check the pins and clickable areas. Change one setting, copy and paste, then undo and redo. Save and reopen the project. Finally export the logic and place the exported component in a fresh project. Check which settings and external pins survived each path.
