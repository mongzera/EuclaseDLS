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
            assertEquals(15 + StandardCircuits.ALL.size(), CircuitEditor.createPalette(canvas).getSlotCount());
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
