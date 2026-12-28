package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.canvas.CanvasViewport.View;

import com.mongzera.euclasedls.sim.circuit.Bus;
import java.awt.Rectangle;
import java.util.List;
import java.util.function.Consumer;

import static com.mongzera.euclasedls.graphics.CircuitGate.Kind.*;

/** Each example builds a fresh, editable document using the editor's own wiring rules. */
final class CircuitExamples {
    record Example(String name, Consumer<CircuitExamples> build) {
        CircuitProject project(int width, int height) {
            CircuitExamples example = new CircuitExamples();
            build.accept(example);
            CircuitDocument doc = example.doc;
            Rectangle bounds = doc.gates().getFirst().bounds();
            for (CircuitGate gate : doc.gates()) bounds.add(gate.bounds());
            double zoom = Math.clamp(Math.min(width / (bounds.width + 100.0),
                    height / (bounds.height + 100.0)), 0.25, 1.0);
            View view = new View(width / 2.0 - bounds.getCenterX() * zoom,
                    height / 2.0 - bounds.getCenterY() * zoom, zoom);
            return CircuitProject.capture(doc, view);
        }
    }

    static final List<Example> ALL = List.of(
            new Example("Signal Fan-out", example -> example.doc.sample()),
            new Example("NAND Inverter", CircuitExamples::inverter),
            new Example("3-bit Parity", CircuitExamples::parity),
            new Example("Half Adder", CircuitExamples::halfAdder),
            new Example("Full Adder", CircuitExamples::fullAdder),
            new Example("Half Subtractor", CircuitExamples::halfSubtractor),
            new Example("2-to-1 Multiplexer", CircuitExamples::multiplexer),
            new Example("1-to-2 Demultiplexer", CircuitExamples::demultiplexer),
            new Example("4-bit Bus", CircuitExamples::bus),
            new Example("SR Latch (NOR)", CircuitExamples::latch));

    private final CircuitDocument doc = new CircuitDocument();

    private CircuitGate input(String name, int x, int y) {
        CircuitGate gate = doc.add(INPUT_TERMINAL_NODE, x, y);
        gate.terminal().setName(name);
        return gate;
    }

    private CircuitGate gate(CircuitGate.Kind kind, int x, int y, CircuitGate... sources) {
        CircuitGate gate = doc.add(kind, x, y);
        for (int i = 0; i < sources.length; i++) doc.connect(sources[i], gate, i);
        return gate;
    }

    private void output(String name, int x, int y, CircuitGate source) {
        gate(OUTPUT_TERMINAL_NODE, x, y, source).terminal().setName(name);
    }

    private void latch() {
        var set = doc.add(BUTTON, 60, 350);
        var reset = doc.add(BUTTON, 60, 80);
        set.setLabel("Set");
        reset.setLabel("Reset");
        var q = doc.add(NOR, 330, 95);
        var inverse = doc.add(NOR, 500, 335);
        doc.connect(reset, q, 0);
        doc.connect(set, inverse, 1);
        // Drive Q low first for a reproducible initial state.
        doc.connect(inverse, q, 1);
        doc.connect(q, inverse, 0);
        output("Q", 710, 95, q);
        output("Q bar", 710, 335, inverse);
        doc.add(NOTE, 270, 475).setLabel("Pulse Set or Reset, then release to hold.");
    }

    private void bus() {
        var input = doc.add(BUS_INPUT, null, 40, 165, 4);
        input.setLabel("Data");
        Bus.write(input.outputs, 0, 4, 10);
        var split = doc.add(CUSTOM, Bus.adapter(4, true), 300, 120);
        var combine = doc.add(CUSTOM, Bus.adapter(4, false), 590, 120);
        doc.connect(input, split, 0);
        for (int bit = 0; bit < 4; bit++) doc.connect(split, bit, combine, bit);
        var result = doc.add(BUS_OUTPUT, null, 905, 25, 4);
        result.setLabel("Result");
        doc.connect(combine, result, 0);
        doc.connect(combine, doc.add(BINARY, null, 905, 140, 4), 0);
        doc.connect(combine, doc.add(DECIMAL, null, 905, 255, 4), 0);
        doc.connect(combine, doc.add(HEX, null, 905, 370, 4), 0);
    }

    private void inverter() {
        var a = input("A", 60, 100);
        output("NOT A", 540, 100, gate(NAND, 300, 100, a, a));
    }

    private void parity() {
        var a = input("A", 60, 60);
        var b = input("B", 110, 190);
        var c = input("C", 310, 320);
        var pair = gate(XOR, 310, 125, a, b);
        output("Odd parity", 760, 220, gate(XOR, 540, 220, pair, c));
    }

    private void halfAdder() {
        var a = input("A", 60, 60);
        var b = input("B", 130, 260);
        output("Sum", 590, 60, gate(XOR, 360, 60, a, b));
        output("Carry", 590, 260, gate(AND, 360, 260, a, b));
    }

    private void fullAdder() {
        var a = input("A", 60, 160);
        var b = input("B", 120, 380);
        var cin = input("Cin", 280, 40);
        var pair = gate(XOR, 340, 175, a, b);
        var carry = gate(AND, 340, 380, a, b);
        var sum = gate(XOR, 580, 60, cin, pair);
        var propagated = gate(AND, 580, 225, cin, pair);
        output("Sum", 1000, 60, sum);
        output("Cout", 1000, 320, gate(OR, 810, 320, propagated, carry));
    }

    private void halfSubtractor() {
        var a = input("A", 60, 180);
        var b = input("B", 150, 340);
        var difference = gate(XOR, 540, 60, a, b);
        var inverted = gate(NOT, 240, 215, a);
        output("Difference", 770, 60, difference);
        output("Borrow", 770, 315, gate(AND, 540, 315, inverted, b));
    }

    private void multiplexer() {
        var a = input("A", 280, 40);
        var b = input("B", 280, 380);
        var select = input("Select", 60, 240);
        var inverted = gate(NOT, 280, 155, select);
        var first = gate(AND, 520, 85, a, inverted);
        var second = gate(AND, 570, 320, select, b);
        output("Result", 1000, 200, gate(OR, 800, 200, first, second));
    }

    private void demultiplexer() {
        var data = input("Data", 330, 180);
        var select = input("Select", 60, 320);
        var inverted = gate(NOT, 190, 50, select);
        output("Y0", 770, 70, gate(AND, 530, 70, inverted, data));
        output("Y1", 770, 290, gate(AND, 530, 290, data, select));
    }
}
