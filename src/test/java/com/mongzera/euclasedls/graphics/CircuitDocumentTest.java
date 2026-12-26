package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.nodes.State;
import com.mongzera.euclasedls.sim.circuit.*;
import org.junit.jupiter.api.Test;
import java.awt.Point;
import java.awt.event.MouseEvent;
import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.util.List;
import static com.mongzera.euclasedls.graphics.CircuitGate.Kind.*;

import static org.junit.jupiter.api.Assertions.*;

class CircuitDocumentTest {
    @Test
    void terminalsOnlyConnectInTheirVisibleDirection() {
        CircuitDocument doc = new CircuitDocument();
        CircuitGate input = doc.add(CircuitGate.Kind.INPUT_TERMINAL_NODE, 0, 0);
        CircuitGate output = doc.add(CircuitGate.Kind.OUTPUT_TERMINAL_NODE, 400, 0);
        CircuitGate gate = doc.add(CircuitGate.Kind.NOT, 200, 0);
        assertEquals(0, input.inputs.length);
        doc.connect(output, gate, 0);
        doc.connect(gate, input, 0);
        assertTrue(doc.wires().isEmpty());

        doc.connect(input, gate, 0);
        doc.connect(gate, output, 0);
        assertEquals(State.ON, output.inputs[0].getState());
        input.outputs[0].toggle();
        assertEquals(State.OFF, output.inputs[0].getState());
    }

    private CircuitDefinition halfAdder() {
        CircuitDocument doc = new CircuitDocument();
        CircuitGate a = doc.add(INPUT_TERMINAL_NODE, 10, 200);
        CircuitGate b = doc.add(INPUT_TERMINAL_NODE, 10, 10);
        CircuitGate sum = doc.add(XOR, 200, 10);
        CircuitGate carry = doc.add(AND, 200, 200);
        CircuitGate s = doc.add(OUTPUT_TERMINAL_NODE, 400, 10);
        CircuitGate c = doc.add(OUTPUT_TERMINAL_NODE, 400, 200);
        ((TerminalNode) a.outputs[0]).setName("A");
        ((TerminalNode) b.outputs[0]).setName("B");
        ((TerminalNode) s.inputs[0]).setName("Sum");
        ((TerminalNode) c.inputs[0]).setName("Carry");
        for (CircuitGate gate : List.of(sum, carry)) {
            doc.connect(a, gate, 0);
            doc.connect(b, gate, 1);
        }
        doc.connect(sum, s, 0);
        doc.connect(carry, c, 0);
        CircuitDefinition definition = doc.toDefinition("Half Adder");
        a.outputs[0].toggle();
        a.y = 0;
        assertEquals(definition, doc.toDefinition("Half Adder"));
        assertEquals(List.of("A", "B"), definition.inputs());
        assertEquals(List.of("Sum", "Carry"), definition.outputs());
        return definition;
    }

    @Test
    void preservesIndexedWiresThroughNestingAndCopy() {
        CircuitDocument doc = new CircuitDocument();
        CircuitGate adder = doc.add(CUSTOM, halfAdder(), 200, 30);
        for (int i = 0; i < 2; i++) {
            doc.connect(doc.add(INPUT_TERMINAL_NODE, 10, 100 * i), adder, i);
        }
        CircuitGate carry = doc.add(OUTPUT_TERMINAL_NODE, 500, 30);
        CircuitGate sum = doc.add(OUTPUT_TERMINAL_NODE, 500, 180);
        doc.connect(adder, 1, carry, 0);
        doc.connect(adder, 0, sum, 0);
        Circuit nested = doc.toDefinition("Reversed").instantiate();
        for (int bits = 0; bits < 4; bits++) {
            nested.getInputNode(0).setState((byte) (bits & 1));
            nested.getInputNode(1).setState((byte) (bits >> 1));
            assertEquals(bits == 3 ? 1 : 0, nested.getOutputNode(0).getState());
            assertEquals(Integer.bitCount(bits) % 2, nested.getOutputNode(1).getState());
        }
        CircuitClipboard clipboard = new CircuitClipboard();
        clipboard.copy(doc, List.of(adder, carry, sum));
        var copy = clipboard.paste(doc, new Point(100, 500), 1600, 1000);
        copy.get(0).inputs[0].toggle();
        assertEquals(1, copy.get(2).inputs[0].getState());
        doc.disconnect(copy.get(2), 0);
        copy.get(0).inputs[1].toggle();
        assertEquals(1, copy.get(1).inputs[0].getState());
        assertEquals(0, carry.inputs[0].getState());
        assertThrows(IllegalArgumentException.class, () -> doc.toDefinition("Disconnected"));
    }

    @Test
    void customPinsHaveSeparateHitAreasAndRenderWithinBounds() {
        CircuitDocument doc = new CircuitDocument();
        CircuitDefinition wide = new CircuitDefinition("Wide", java.util.Collections.nCopies(9, "Input"),
                java.util.Collections.nCopies(5, "Output"), java.util.Map.of(), List.of());
        CircuitGate gate = doc.add(CUSTOM, wide, 20, 20);
        assertTrue(gate.inputPoint(0).distance(gate.inputPoint(1)) > 26);
        assertTrue(gate.outputPoint(0).distance(gate.outputPoint(1)) > 26);
        assertTrue(gate.bounds().contains(gate.inputPoint(8)));
        var graphics = new BufferedImage(600, 500, BufferedImage.TYPE_INT_ARGB).createGraphics();
        try {
            CircuitPainter.gate(graphics, gate, true, doc);
        } finally {
            graphics.dispose();
        }
    }

    @Test
    void clickingSecondOutputWiresCarry() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            CircuitDocument doc = new CircuitDocument();
            CircuitCanvas canvas = new CircuitCanvas(doc, message -> {});
            canvas.setSize(800, 500);
            CircuitGate adder = doc.add(CUSTOM, halfAdder(), 100, 100);
            CircuitGate out = doc.add(OUTPUT_TERMINAL_NODE, 500, 100);
            for (Point point : List.of(adder.outputPoint(1), out.inputPoint(0))) {
                canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, point.x, point.y, 1, false, MouseEvent.BUTTON1));
            }
            assertEquals(1, doc.wires().size());
            assertEquals(1, doc.wires().get(0).output);
            adder.inputs[0].toggle();
            assertEquals(0, out.inputs[0].getState());
            adder.inputs[1].toggle();
            assertEquals(1, out.inputs[0].getState());
        });
    }

    @Test
    void renameOnCanvasPreservesSignalAndCopiedNames() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            CircuitDocument doc = new CircuitDocument();
            CircuitCanvas canvas = new CircuitCanvas(doc, message -> {});
            canvas.setSize(800, 500);
            CircuitGate source = doc.add(INPUT_TERMINAL_NODE, 100, 100);
            CircuitGate target = doc.add(OUTPUT_TERMINAL_NODE, 350, 100);
            doc.connect(source, target, 0);
            source.outputs[0].toggle();
            for (CircuitGate gate : List.of(source, target)) {
                canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED,
                        System.currentTimeMillis(), 0, gate.x + 55, gate.y + 5, 2, false, MouseEvent.BUTTON1));
                var field = (javax.swing.JTextField) canvas.getComponent(0);
                field.setText(gate == source ? " A " : "Sum");
                field.postActionEvent();
                assertEquals(0, canvas.getComponentCount());
            }
            canvas.rename(target);
            ((javax.swing.JTextField) canvas.getComponent(0)).setText("Discard");
            canvas.finishRename(false);
            assertEquals(1, target.inputs[0].getState());
            var definition = doc.toDefinition("Pass");
            assertEquals(List.of("A"), definition.inputs());
            assertEquals(List.of("Sum"), definition.outputs());
            CircuitClipboard clipboard = new CircuitClipboard();
            clipboard.copy(doc, doc.gates());
            var copy = clipboard.paste(doc, new Point(100, 250), 800, 500);
            assertEquals("Sum", copy.get(1).terminal().getName());
        });
    }
}
