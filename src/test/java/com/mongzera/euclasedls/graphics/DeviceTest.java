package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.persistence.CircuitJson;
import com.mongzera.euclasedls.sim.circuit.StandardCircuits;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.SwingUtilities;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Path;

import static com.mongzera.euclasedls.graphics.CircuitGate.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class DeviceTest {
    @Test
    void legacyClockIsConvertedToMilliseconds(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("legacy.euclase");
        java.nio.file.Files.writeString(file, """
                {"version":1,"view":{"offsetX":0,"offsetY":0,"zoom":1},"wires":[],
                 "gates":[{"kind":"OSCILLATOR_TERMINAL_NODE","x":0,"y":0,"inputs":[],
                           "name":"CLK","switchState":1,"frequencyHz":3.0,"dutyPercent":25}]}
                """);
        var project = CircuitProject.read(file);
        var gate = project.rebuild().gates().getFirst();
        assertEquals(83, gate.highMillis());
        assertEquals(250, gate.lowMillis());
        project.save(file);
        String json = java.nio.file.Files.readString(file);
        assertFalse(json.contains("frequencyHz"));
        assertFalse(json.contains("dutyPercent"));
        assertTrue(json.contains("highMillis"));
        assertTrue(json.contains("lowMillis"));
    }

    @Test
    void independentHighAndLowDurations() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var doc = new CircuitDocument();
            var gate = doc.add(OSCILLATOR_TERMINAL_NODE, 0, 0);
            gate.restoreTiming(250, 250);
            var canvas = new CircuitCanvas(doc, ignored -> {});
            assertEquals(250, gate.highMillis());
            assertThrows(IllegalArgumentException.class, () -> gate.restoreTiming(0, 1));
            assertThrows(IllegalArgumentException.class, () -> gate.restoreTiming(1, 10001));
            gate.restoreTiming(125, 375);
            canvas.recordEdit();
            canvas.advanceClocks(374);
            assertEquals(0, gate.outputs[0].getState());
            canvas.advanceClocks(1);
            assertEquals(1, gate.outputs[0].getState());
            canvas.advanceClocks(124);
            assertEquals(1, gate.outputs[0].getState());
            canvas.advanceClocks(1);
            assertEquals(0, gate.outputs[0].getState());
            canvas.history(true);
            assertEquals(250, doc.gates().getFirst().highMillis());
            canvas.history(false);
            assertEquals(125, doc.gates().getFirst().highMillis());
        });
    }

    @Test
    void oneMillisecondPulseReachesDelayBetweenFrames() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var doc = new CircuitDocument();
            var gate = doc.add(OSCILLATOR_TERMINAL_NODE, 0, 0);
            gate.restoreTiming(1, 99);
            var delay = doc.add(DELAY, 150, 0);
            delay.restoreDelay(50);
            doc.connect(gate, delay, 0);
            var canvas = new CircuitCanvas(doc, ignored -> {});
            canvas.advanceClocks(120);
            canvas.advanceClocks(29);
            assertEquals(1, delay.outputs[0].getState());
            canvas.advanceClocks(1);
            assertEquals(0, delay.outputs[0].getState());
        });
    }

    @Test
    void independentClockRatesAndUndo() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var doc = new CircuitDocument();
            var slow = doc.add(OSCILLATOR_TERMINAL_NODE, 0, 0);
            var fast = doc.add(OSCILLATOR_TERMINAL_NODE, 150, 0);
            var canvas = new CircuitCanvas(doc, ignored -> {});
            assertEquals(500, slow.lowMillis());
            for (int invalid : new int[]{0, -1, 10001}) {
                assertThrows(IllegalArgumentException.class, () -> fast.restoreTiming(1, invalid));
            }
            fast.restoreTiming(200, 200);
            canvas.recordEdit();
            for (int i = 0; i < 4; i++) canvas.advanceClocks(50);
            assertEquals(1, fast.outputs[0].getState());
            assertEquals(0, slow.outputs[0].getState());
            for (int i = 0; i < 6; i++) canvas.advanceClocks(50);
            assertEquals(0, fast.outputs[0].getState());
            assertEquals(1, slow.outputs[0].getState());
            canvas.history(true);
            assertEquals(500, doc.gates().getLast().lowMillis());
            canvas.history(false);
            assertEquals(200, doc.gates().getLast().lowMillis());
        });
    }

    @Test
    void displayedCanvasDrivesClockAutomatically() throws Exception {
        var high = new java.util.concurrent.CountDownLatch(1);
        var canvas = new java.util.concurrent.atomic.AtomicReference<CircuitCanvas>();
        SwingUtilities.invokeAndWait(() -> {
            var doc = new CircuitDocument();
            var source = doc.add(OSCILLATOR_TERMINAL_NODE, 0, 0);
            source.outputs[0].addNodeStateListener((type, state) -> {
                if (state == 1) high.countDown();
            });
            canvas.set(new CircuitCanvas(doc, ignored -> {}));
            canvas.get().addNotify();
        });
        try {
            assertTrue(high.await(4, java.util.concurrent.TimeUnit.SECONDS));
        } finally {
            SwingUtilities.invokeAndWait(canvas.get()::removeNotify);
        }
    }

    @Test
    void oscillatorDrivesWiresWithoutChangingProjectHistory() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var doc = new CircuitDocument();
            var clock = doc.add(OSCILLATOR_TERMINAL_NODE, 30, 40);
            clock.setLabel("CLK");
            var output = doc.add(OUTPUT_TERMINAL_NODE, 300, 40);
            doc.connect(clock, output, 0);
            var canvas = new CircuitCanvas(doc, ignored -> {});
            canvas.setSize(600, 300);
            var initial = canvas.snapshot();
            for (int i = 0; i < 10; i++) canvas.advanceClocks(50);
            assertEquals(1, output.inputs[0].getState());
            assertEquals(initial, canvas.snapshot());
            assertEquals(java.util.List.of("CLK"), doc.toDefinition("Clocked").inputs());

            canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED, 0, 0, 70, 78, 1, false, 1));
            assertEquals(0, output.inputs[0].getState());
            for (int i = 0; i < 10; i++) canvas.advanceClocks(50);
            assertEquals(0, output.inputs[0].getState());
            assertEquals((byte) 0, canvas.snapshot().rebuild().gates().getFirst().switchState());
            canvas.history(true);
            assertEquals(initial, canvas.snapshot());
            for (int i = 0; i < 10; i++) canvas.advanceClocks(50);
            assertEquals(1, doc.gates().getLast().inputs[0].getState());
        });
    }

    @Test
    void pausedClockSurvivesSaveAndPaste(@TempDir Path dir) throws Exception {
        var doc = new CircuitDocument();
        var gate = doc.add(OSCILLATOR_TERMINAL_NODE, 0, 0);
        gate.restoreSwitch((byte) 0);
        gate.restoreTiming(300, 100);
        var clipboard = new CircuitClipboard();
        clipboard.copy(doc, doc.gates());
        var copy = clipboard.paste(doc, new java.awt.Point(150, 0)).getFirst();
        gate.restoreSwitch((byte) 1);
        gate.restoreTiming(9900, 100);
        assertEquals((byte) 0, copy.switchState());
        Path file = dir.resolve("clocks.euclase");
        CircuitProject.capture(doc, new com.mongzera.euclasedls.graphics.canvas.CanvasViewport.View(0, 0, 1)).save(file);
        var loaded = CircuitProject.read(file).rebuild();
        assertEquals(300, loaded.gates().getLast().highMillis());
        assertEquals(9900, loaded.gates().getFirst().highMillis());
        assertEquals(100, loaded.gates().getLast().lowMillis());
        assertEquals(100, loaded.gates().getFirst().lowMillis());
        assertEquals((byte) 1, loaded.gates().getFirst().switchState());
        assertEquals((byte) 0, loaded.gates().getLast().switchState());
    }

    @Test
    void pressAndReleaseDriveIndicatorsWithoutLatching(@TempDir Path dir) throws Exception {
        CircuitDocument doc = new CircuitDocument();
        var button = doc.add(BUTTON, 30, 40);
        var buffer = doc.add(BUFFER, 200, 40);
        var led = doc.add(LED, 400, 40);
        var display = doc.add(SEVEN_SEGMENT, 400, 160);
        var output = doc.add(OUTPUT_TERMINAL_NODE, 650, 40);
        doc.connect(button, buffer, 0);
        doc.connect(buffer, led, 0);
        doc.connect(buffer, display, 0);
        doc.connect(buffer, output, 0);
        doc.connect(doc.add(HIGH, 40, 200), display, 1);
        doc.connect(doc.add(LOW, 40, 300), display, 2);
        assertEquals(1, display.inputs[1].getState());
        assertEquals(0, display.inputs[2].getState());
        SwingUtilities.invokeAndWait(() -> {
            CircuitCanvas canvas = new CircuitCanvas(doc, message -> {});
            canvas.setSize(850, 500);
            // Notes and custom gates have no fixed entry. Splitter and Combiner each add one.
            assertEquals(CircuitGate.Kind.values().length + StandardCircuits.ALL.size(),
                    CircuitEditor.createPalette(canvas).getSlotCount());
            var before = canvas.snapshot();
            canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED, 0, 0, 70, 78, 1, false, 1));
            assertEquals(1, led.inputs[0].getState());
            assertEquals(1, display.inputs[0].getState());
            assertEquals(before, canvas.snapshot());
            var image = new BufferedImage(850, 500, BufferedImage.TYPE_INT_RGB);
            var graphics = image.createGraphics();
            try {
                canvas.paint(graphics);
                assertEquals(CircuitPainter.HIGH.getRGB(), image.getRGB(490, 209));
                assertEquals(CircuitPainter.HIGH.getRGB(), image.getRGB(458, 78));
            } finally {
                graphics.dispose();
            }
            canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_RELEASED, 1, 0, 500, 20, 1, false, 1));
            assertEquals(0, led.inputs[0].getState());
            assertEquals(before, canvas.snapshot());
            assertEquals(before, CircuitProject.capture(before.rebuild(), before.view()));
        });
        var definition = doc.toDefinition("Pass");
        assertEquals(1, definition.inputs().size());
        assertEquals(1, definition.outputs().size());
        assertEquals(3, definition.components().size());
        Path file = dir.resolve("devices.json");
        CircuitJson.save(file, definition);
        var restored = CircuitJson.load(file).instantiate();
        restored.getInputNode(0).toggle();
        assertEquals(1, restored.getOutputNode(0).getState());
    }
}
