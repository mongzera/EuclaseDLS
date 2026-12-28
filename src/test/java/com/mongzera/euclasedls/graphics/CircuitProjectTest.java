package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.canvas.CanvasViewport.View;
import com.mongzera.euclasedls.persistence.CircuitJson;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static com.mongzera.euclasedls.graphics.CircuitGate.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class CircuitProjectTest {
    @Test
    void clipboardAndProjectRestoreTheSameSelection(@TempDir Path dir) throws IOException {
        var doc = new CircuitDocument();
        var external = doc.add(HIGH, -300, 0);
        var clock = doc.add(OSCILLATOR_TERMINAL_NODE, -100, 50);
        clock.restoreTiming(17, 33);
        clock.restoreSwitch((byte) 0);
        var delay = doc.add(DELAY, 100, 50);
        delay.restoreDelay(81);
        var and = doc.add(AND, 300, 50);
        var bus = doc.add(BUS_INPUT, null, 0, 200, 8);
        com.mongzera.euclasedls.sim.circuit.Bus.write(bus.outputs, 0, 8, 173);
        assertEquals("Connected.", doc.connect(clock, delay, 0));
        assertEquals("Connected.", doc.connect(delay, and, 0));
        assertEquals("Connected.", doc.connect(external, and, 1));
        var selected = List.of(clock, delay, and, bus);
        var expected = CircuitSnapshot.capture(doc, selected, -100, 50);
        var clipboard = new CircuitClipboard();
        clipboard.copy(doc, selected);
        delay.restoreDelay(200);
        var pasted = new CircuitDocument();
        pasted.add(LOW, 0, 0);
        var copies = clipboard.paste(pasted, new java.awt.Point(400, 600));
        assertEquals(expected, CircuitSnapshot.capture(pasted, copies, 400, 600));
        assertEquals(2, pasted.wires().size());
        assertEquals(0, copies.get(2).inputs[1].getState());
        assertEquals(81, copies.get(1).delayMillis());

        var project = new CircuitProject(new View(0, 0, 1), expected);
        Path file = dir.resolve("selection.euclase");
        project.save(file);
        var restored = CircuitProject.read(file).rebuild();
        assertEquals(expected, CircuitSnapshot.capture(restored, restored.gates(), 0, 0));
    }

    @Test
    void restoresStandaloneEditableGraphAndCamera(@TempDir Path dir) throws Exception {
        CircuitDocument doc = new CircuitDocument();
        CircuitGate a = doc.add(INPUT_TERMINAL_NODE, -8000, 10);
        a.terminal().setName("A — low");
        a.outputs[0].toggle();
        var definition = CircuitJson.load(Path.of("examples/components/4-bit Adder.json"));
        CircuitGate adder = doc.add(CUSTOM, definition, -7600, 20);
        adder.inputs[4].setStateOn();
        CircuitGate result = doc.add(OUTPUT_TERMINAL_NODE, -7000, 300);
        result.terminal().setName("Bit 1");
        doc.connect(a, adder, 0);
        doc.connect(adder, 1, result, 0);
        CircuitGate spare = doc.add(AND, 25, -1500);
        doc.connect(adder, 1, spare, 1);
        doc.add(OUTPUT_TERMINAL_NODE, 0, 0);
        View view = new View(12000.25, -75.5, 1.5);
        CircuitProject original = CircuitProject.capture(doc, view);
        Path file = dir.resolve("board.euclase");
        original.save(file);
        CircuitProject restored = CircuitProject.read(file);
        assertEquals(original, restored);
        SwingUtilities.invokeAndWait(() -> {
            CircuitDocument loaded = new CircuitDocument();
            CircuitCanvas canvas = new CircuitCanvas(loaded, message -> {});
            canvas.openProject(restored);
            assertEquals(original, canvas.snapshot());
            assertEquals(1, loaded.gates().get(2).inputs[0].getState());
            assertEquals(1, loaded.gates().get(3).inputs[1].getState());
            loaded.gates().get(0).outputs[0].toggle();
            assertEquals(0, loaded.gates().get(2).inputs[0].getState());
            assertEquals(1, result.inputs[0].getState());
            assertNotEquals(original, canvas.snapshot());
        });
        CircuitProject empty = CircuitProject.capture(new CircuitDocument(), view);
        empty.save(file);
        assertEquals(empty, CircuitProject.read(file));
    }

    @Test
    void invalidGraphCannotReplaceActiveCanvas() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            CircuitDocument doc = new CircuitDocument();
            CircuitCanvas canvas = new CircuitCanvas(doc, message -> {});
            canvas.reset(true);
            var before = canvas.snapshot();
            var invalid = new CircuitProject(before.view(), new CircuitSnapshot(before.circuit().gates(),
                    List.of(new CircuitSnapshot.Wire(0, 0, 1, 0), new CircuitSnapshot.Wire(2, 0, 1, 0))));
            assertThrows(IllegalArgumentException.class, () -> canvas.openProject(invalid));
            assertEquals(before, canvas.snapshot());
        });
    }

    @Test
    void rejectsMalformedFilesAndWrongFormats(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("bad.euclase");
        for (String data : List.of("", "null", "{", "{}", "{\"version\":42}", "{\"version\":1,\"circuit\":{}}")) {
            Files.writeString(file, data);
            assertThrows(IOException.class, () -> CircuitProject.read(file));
        }
    }
}
