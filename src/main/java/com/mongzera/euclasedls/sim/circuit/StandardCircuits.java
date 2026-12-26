package com.mongzera.euclasedls.sim.circuit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.mongzera.euclasedls.sim.circuit.CircuitDefinition.*;
import static com.mongzera.euclasedls.sim.circuit.GateDefinition.Basic.*;

/** Built from ordinary gates so exported components remain self-contained. */
public final class StandardCircuits {
    private StandardCircuits() {}

    private record Pin(String source, int index) {}

    private static final class Builder {
        final List<String> inputs = new ArrayList<>();
        final List<String> outputs = new ArrayList<>();
        final Map<String, GateDefinition> parts = new LinkedHashMap<>();
        final List<Connection> wires = new ArrayList<>();

        Pin input(String label) {
            inputs.add(label);
            return new Pin(INPUT, inputs.size() - 1);
        }

        Pin[] word(String prefix, int width) {
            Pin[] pins = new Pin[width];
            for (int i = 0; i < width; i++) pins[i] = input(prefix + i);
            return pins;
        }

        Pin gate(GateDefinition definition, Pin... args) {
            String id = "g" + parts.size();
            parts.put(id, definition);
            for (int i = 0; i < args.length; i++) {
                wires.add(new Connection(args[i].source, args[i].index, id, i));
            }
            return new Pin(id, 0);
        }

        void output(String label, Pin pin) {
            wires.add(new Connection(pin.source, pin.index, OUTPUT, outputs.size()));
            outputs.add(label);
        }

        Pin mux(Pin a, Pin b, Pin select) {
            return gate(OR, gate(AND, a, gate(NOT, select)), gate(AND, b, select));
        }

        CircuitDefinition build(String name) {
            return new CircuitDefinition(name, inputs, outputs, parts, wires);
        }
    }

    public static final List<CircuitDefinition> ALL = List.of(
            arithmetic(false, false), arithmetic(false, true),
            arithmetic(true, false), arithmetic(true, true),
            subtractor(4), subtractor(8), selector(false), selector(true),
            encoder(), decoder(), comparator(), shifter(), alu());

    private static CircuitDefinition arithmetic(boolean subtract, boolean full) {
        Builder b = new Builder();
        Pin a = b.input("A"), other = b.input("B");
        Pin result = b.gate(XOR, a, other);
        Pin carry = b.gate(AND, subtract ? b.gate(NOT, a) : a, other);
        if (full) {
            Pin in = b.input(subtract ? "Bin" : "Cin");
            carry = b.gate(OR, carry, b.gate(AND, subtract ? b.gate(NOT, result) : result, in));
            result = b.gate(XOR, result, in);
        }
        b.output(subtract ? "Difference" : "Sum", result);
        b.output(subtract ? "Bout" : "Cout", carry);
        return b.build((full ? "Full " : "Half ") + (subtract ? "Subtractor" : "Adder"));
    }

    private static CircuitDefinition subtractor(int width) {
        Builder b = new Builder();
        Pin[] a = b.word("A", width), other = b.word("B", width);
        Pin borrow = b.input("Bin");
        CircuitDefinition stage = arithmetic(true, true);
        for (int i = 0; i < width; i++) {
            Pin result = b.gate(stage, a[i], other[i], borrow);
            b.output("Bit " + i, result);
            borrow = new Pin(result.source, 1);
        }
        b.output("Bout", borrow);
        return b.build(width + "-bit Subtractor");
    }

    private static CircuitDefinition selector(boolean split) {
        Builder b = new Builder();
        if (split) {
            Pin data = b.input("Data"), select = b.input("Select");
            b.output("Y0", b.gate(AND, data, b.gate(NOT, select)));
            b.output("Y1", b.gate(AND, data, select));
        } else {
            b.output("Y", b.mux(b.input("A"), b.input("B"), b.input("Select")));
        }
        return b.build(split ? "1:2 Demultiplexer" : "2:1 Multiplexer");
    }

    // One-hot encoding. Valid distinguishes input zero from no active input.
    private static CircuitDefinition encoder() {
        Builder b = new Builder();
        Pin[] d = b.word("D", 4);
        b.output("Bit 0", b.gate(OR, d[1], d[3]));
        Pin high = b.gate(OR, d[2], d[3]);
        b.output("Bit 1", high);
        b.output("Valid", b.gate(OR, high, b.gate(OR, d[0], d[1])));
        return b.build("4:2 Encoder");
    }

    private static CircuitDefinition decoder() {
        Builder b = new Builder();
        Pin a = b.input("A0"), high = b.input("A1");
        Pin lowA = b.gate(NOT, a), lowB = b.gate(NOT, high);
        for (int i = 0; i < 4; i++) {
            b.output("Y" + i, b.gate(AND, (i & 1) == 0 ? lowA : a, i < 2 ? lowB : high));
        }
        return b.build("2:4 Decoder");
    }

    private static CircuitDefinition comparator() {
        Builder b = new Builder();
        Pin[] a = b.word("A", 4), other = b.word("B", 4);
        Pin equal = b.gate(HIGH), less = b.gate(LOW);
        for (int i = 3; i >= 0; i--) {
            Pin smaller = b.gate(AND, b.gate(NOT, a[i]), other[i]);
            less = b.gate(OR, less, b.gate(AND, equal, smaller));
            equal = b.gate(AND, equal, b.gate(XNOR, a[i], other[i]));
        }
        b.output("A < B", less);
        b.output("A = B", equal);
        b.output("A > B", b.gate(NOR, less, equal));
        return b.build("4-bit Comparator");
    }

    private static CircuitDefinition shifter() {
        Builder b = new Builder();
        Pin[] a = b.word("A", 4);
        Pin right = b.input("Right"), zero = b.gate(LOW);
        for (int i = 0; i < 4; i++) {
            b.output("Bit " + i, b.mux(i == 0 ? zero : a[i - 1], i == 3 ? zero : a[i + 1], right));
        }
        b.output("Out", b.mux(a[3], a[0], right));
        return b.build("4-bit Shifter");
    }

    // Op1:Op0 = 00 add, 01 subtract, 10 AND, 11 OR.
    private static CircuitDefinition alu() {
        Builder b = new Builder();
        Pin[] a = b.word("A", 4), other = b.word("B", 4);
        Pin op = b.input("Op0"), logic = b.input("Op1");
        Pin carry = op, zero = b.gate(HIGH);
        CircuitDefinition adder = arithmetic(false, true);
        for (int i = 0; i < 4; i++) {
            Pin sum = b.gate(adder, a[i], b.gate(XOR, other[i], op), carry);
            carry = new Pin(sum.source, 1);
            Pin logical = b.mux(b.gate(AND, a[i], other[i]), b.gate(OR, a[i], other[i]), op);
            Pin result = b.mux(sum, logical, logic);
            b.output("Bit " + i, result);
            zero = b.gate(AND, zero, b.gate(NOT, result));
        }
        b.output("Carry/Borrow", b.gate(AND, b.gate(NOT, logic), b.gate(XOR, carry, op)));
        b.output("Zero", zero);
        return b.build("4-bit ALU");
    }
}
