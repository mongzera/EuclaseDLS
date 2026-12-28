package com.mongzera.euclasedls.sim.circuit;

import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.SimulationEngine;
import java.util.*;
import java.util.stream.IntStream;

/** Unsigned words are represented by consecutive nodes, least significant bit first. */
public final class Bus {
    public static final int MAX_WIDTH = 32;

    private Bus() {}

    public static void checkWidth(int width) {
        if (width < 2 || width > MAX_WIDTH) throw new IllegalArgumentException("Bus width must be 2 to 32 bits");
    }

    public static long read(Node[] bits, int start, int width) {
        long value = 0;
        for (int i = 0; i < width; i++) value |= (long) bits[start + i].getState() << i;
        return value;
    }

    public static void write(Node[] bits, int start, int width, long value) {
        if (width < 1 || width > MAX_WIDTH || value < 0 || value >= (1L << width))
            throw new IllegalArgumentException("Value does not fit " + width + " bits");
        Objects.checkFromIndexSize(start, width, bits.length);
        SimulationEngine.tick(() -> {
            for (int i = 0; i < width; i++) bits[start + i].setState((byte) ((value >>> i) & 1));
        });
    }

    public static CircuitDefinition adapter(int width, boolean split) {
        checkWidth(width);
        var labels = IntStream.range(0, width).mapToObj(i -> "Bit " + i).toList();
        var bus = IntStream.range(0, width).mapToObj(i -> "Bus[" + i + "]").toList();
        var connections = IntStream.range(0, width).mapToObj(i ->
                new CircuitDefinition.Connection(CircuitDefinition.INPUT, i, CircuitDefinition.OUTPUT, i)).toList();
        var singles = Collections.nCopies(width, 1);
        return new CircuitDefinition(width + "-bit " + (split ? "Splitter" : "Combiner"),
                split ? bus : labels, split ? labels : bus, Map.of(), connections,
                split ? List.of(width) : singles, split ? singles : List.of(width));
    }

    public static CircuitDefinition grouped(CircuitDefinition circuit) {
        return new CircuitDefinition(circuit.name(), circuit.inputs(), circuit.outputs(),
                circuit.components(), circuit.connections(),
                group(circuit.inputs(), circuit.inputWidths()), group(circuit.outputs(), circuit.outputWidths()));
    }

    private static List<Integer> group(List<String> labels, List<Integer> widths) {
        if (labels.size() != widths.size()) return widths;
        List<Integer> result = new ArrayList<>();
        for (int i = 0; i < labels.size();) {
            String first = labels.get(i);
            int count = 1;
            if (first.endsWith("0")) {
                String prefix = first.substring(0, first.length() - 1);
                while (count < MAX_WIDTH && i + count < labels.size()
                        && labels.get(i + count).equals(prefix + count)) count++;
            }
            result.add(count);
            i += count;
        }
        return result;
    }
}
