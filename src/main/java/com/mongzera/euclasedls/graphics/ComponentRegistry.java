package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import com.mongzera.euclasedls.sim.circuit.InputTerminalNode;
import com.mongzera.euclasedls.sim.nodes.OscillatorNode;
import java.util.function.Supplier;
import com.mongzera.euclasedls.sim.circuit.GateDefinition;
import com.mongzera.euclasedls.sim.circuit.GateDefinition.Basic;
import com.mongzera.euclasedls.sim.circuit.StandardCircuits;
import com.mongzera.euclasedls.sim.gates.DelayGate;
import com.mongzera.euclasedls.graphics.dialogs.DeviceDialogs;
import com.mongzera.euclasedls.graphics.GatePalette.Category;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.mongzera.euclasedls.graphics.CircuitGate.Kind.*;

/** Fixed-size palette entries in display order. Gate definitions create fresh simulation instances. */
final class ComponentRegistry {
    private record Entry(String label, GatePalette.IconPainter painter, GateDefinition definition) {}
    private record InputFactory(String prefix, Supplier<InputTerminalNode> create) {}
    private static final Map<CircuitGate.Kind, InputFactory> sources = new java.util.EnumMap<>(CircuitGate.Kind.class);
    private static final Map<CircuitGate.Kind, Entry> entries = new LinkedHashMap<>();

    static {
        source(INPUT_TERMINAL_NODE, "INPUT", DevicePainter::drawInputTerminalIcon, "Input Terminal ", InputTerminalNode::new);
        device(OUTPUT_TERMINAL_NODE, "OUTPUT", DevicePainter::drawOutputTerminalIcon);
        source(OSCILLATOR_TERMINAL_NODE, "OSCILLATOR", DevicePainter.sourceIcon("CLK", CircuitPainter.ACCENT),
                "Clock ", OscillatorNode::new);
        gate(NOT, Basic.NOT, GatePainter::drawNot);
        gate(AND, Basic.AND, GatePainter::drawAnd);
        gate(OR, Basic.OR, GatePainter::drawOr);
        gate(XOR, Basic.XOR, GatePainter::drawXor);
        gate(NAND, Basic.NAND, GatePainter::drawNand);
        gate(NOR, Basic.NOR, GatePainter::drawNor);
        gate(XNOR, Basic.XNOR, GatePainter::drawXnor);
        gate(DELAY, new GateDefinition.Delay(DelayGate.DEFAULT_MS), GatePainter::drawCustom);
        gate(BUFFER, Basic.BUFFER, GatePainter::drawBuffer);
        gate(HIGH, Basic.HIGH, DevicePainter.sourceIcon("1", CircuitPainter.HIGH));
        gate(LOW, Basic.LOW, DevicePainter.sourceIcon("0", CircuitPainter.LOW));
        source(BUTTON, "Push Button", DevicePainter.sourceIcon("PUSH", CircuitPainter.ACCENT),
                "Button ", InputTerminalNode::new);
        device(LED, "LED", DevicePainter::ledIcon);
        device(SEVEN_SEGMENT, "7-Segment", DevicePainter::displayIcon);
    }

    private ComponentRegistry() {}

    private static void source(CircuitGate.Kind kind, String label, GatePalette.IconPainter painter,
                               String prefix, Supplier<InputTerminalNode> factory) {
        device(kind, label, painter);
        sources.put(kind, new InputFactory(prefix, factory));
    }

    static InputTerminalNode createInput(CircuitGate.Kind kind, int index) {
        InputFactory factory = sources.get(kind);
        if (factory == null) return null;
        InputTerminalNode node = factory.create.get();
        node.setName(factory.prefix + index);
        return node;
    }

    private static void device(CircuitGate.Kind kind, String label, GatePalette.IconPainter painter) {
        entries.put(kind, new Entry(label, painter, null));
    }

    private static void gate(CircuitGate.Kind kind, GateDefinition definition, GatePalette.IconPainter painter) {
        entries.put(kind, new Entry(kind.name(), painter, definition));
    }

    static GateDefinition definition(CircuitGate.Kind kind) {
        Entry entry = entries.get(kind);
        if (entry == null || entry.definition == null) throw new IllegalArgumentException("Missing gate factory for " + kind);
        return entry.definition;
    }

    static GatePalette.IconPainter painter(CircuitGate.Kind kind) {
        return entries.get(kind).painter;
    }

    static GatePalette createPalette(CircuitCanvas canvas) {
        GatePalette palette = new GatePalette();
        entries.forEach((kind, entry) -> palette.addSlot(
                entry.definition instanceof Basic ? Category.BASIC : Category.DEVICES,
                entry.label, entry.painter, () -> canvas.addGate(kind)));
        busSlot(palette, "Bus Input", "IN", bits -> canvas.addBus(BUS_INPUT, bits));
        busSlot(palette, "Bus Output", "OUT", bits -> canvas.addBus(BUS_OUTPUT, bits));
        busSlot(palette, "Splitter", "1:N", bits -> canvas.addAdapter(bits, true));
        busSlot(palette, "Combiner", "N:1", bits -> canvas.addAdapter(bits, false));
        busSlot(palette, "Binary", "101", bits -> canvas.addBus(BINARY, bits));
        busSlot(palette, "Decimal", "123", bits -> canvas.addBus(DECIMAL, bits));
        busSlot(palette, "Hexadecimal", "0xF", bits -> canvas.addBus(HEX, bits));
        for (CircuitDefinition definition : StandardCircuits.ALL) {
            palette.addSlot(Category.STANDARD, definition.name(), GatePainter::drawCustom, () -> canvas.addCircuit(definition));
        }
        return palette;
    }

    private static void busSlot(GatePalette palette, String label, String symbol,
                                java.util.function.IntConsumer place) {
        palette.addSlot(Category.DEVICES, label, DevicePainter.sourceIcon(symbol, CircuitPainter.BUS), () -> {
            int width = DeviceDialogs.chooseWidth(palette, label);
            if (width > 0) place.accept(width);
        });
    }
}
