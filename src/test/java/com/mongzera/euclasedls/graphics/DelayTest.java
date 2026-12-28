package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.canvas.CanvasViewport.View;
import com.mongzera.euclasedls.persistence.CircuitJson;
import com.mongzera.euclasedls.sim.gates.DelayGate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.SwingUtilities;
import java.awt.Point;
import java.nio.file.Path;
import java.util.List;

import static com.mongzera.euclasedls.graphics.CircuitGate.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class DelayTest {
    @Test
    void millisecondRangeSurvivesProjectReload(@TempDir Path dir) throws Exception {
        for (int millis : new int[]{1, 37, 10_000}) {
            var doc = new CircuitDocument();
            doc.add(DELAY, 0, 0).restoreDelay(millis);
            var file = dir.resolve("delay-" + millis + ".euclase");
            CircuitProject.capture(doc, new View(0, 0, 1)).save(file);
            var gate = CircuitProject.read(file).rebuild().gates().getFirst();
            var delays = new java.util.ArrayList<DelayGate>();
            gate.collectDelays(delays);
            gate.inputs[0].setStateOn();
            assertFalse(DelayGate.advance(delays, millis - 1));
            assertTrue(DelayGate.advance(delays, 1));
            assertEquals(1, gate.outputs[0].getState());
        }
    }

    @Test
    void shortPulseSurvivesTwoDelaysInReversePlacementOrder() {
        var doc = new CircuitDocument();
        var second = doc.add(DELAY, 150, 0);
        var first = doc.add(DELAY, 0, 0);
        doc.connect(first, second, 0);
        var delays = new java.util.ArrayList<DelayGate>();
        doc.gates().forEach(gate -> gate.collectDelays(delays));
        first.inputs[0].setStateOn();
        DelayGate.advance(delays, 25);
        first.inputs[0].setStateOff();
        DelayGate.advance(delays, 974);
        assertEquals(0, second.outputs[0].getState());
        DelayGate.advance(delays, 1);
        assertEquals(1, second.outputs[0].getState());
        DelayGate.advance(delays, 25);
        assertEquals(0, second.outputs[0].getState());
    }

    @Test
    void changingDelayReschedulesCurrentInput() {
        var gate = new DelayGate(500);
        gate.getInputNode(0).setStateOn();
        DelayGate.advance(List.of(gate), 450);
        gate.setDelayMillis(100);
        assertFalse(DelayGate.advance(List.of(gate), 99));
        assertTrue(DelayGate.advance(List.of(gate), 1));
        assertEquals(1, gate.getOutputNode(0).getState());
        assertThrows(IllegalArgumentException.class, () -> gate.setDelayMillis(0));
        assertThrows(IllegalArgumentException.class, () -> gate.setDelayMillis(10001));
    }

    @Test
    void projectClipboardAndReusableComponentPreserveDelay(@TempDir Path dir) throws Exception {
        var doc = new CircuitDocument();
        var source = doc.add(INPUT_TERMINAL_NODE, 0, 0);
        var delay = doc.add(DELAY, 150, 0);
        var output = doc.add(OUTPUT_TERMINAL_NODE, 300, 0);
        delay.restoreDelay(150);
        doc.connect(source, delay, 0);
        doc.connect(delay, output, 0);
        var project = dir.resolve("delay.euclase");
        CircuitProject.capture(doc, new View(0, 0, 1)).save(project);
        assertEquals(150, CircuitProject.read(project).rebuild().gates().get(1).delayMillis());
        var clipboard = new CircuitClipboard();
        clipboard.copy(doc, List.of(delay));
        assertEquals(150, clipboard.paste(new CircuitDocument(), new Point()).getFirst().delayMillis());

        var file = dir.resolve("delay.json");
        CircuitJson.save(file, doc.toDefinition("Delayed"));
        var definition = CircuitJson.load(file);
        SwingUtilities.invokeAndWait(() -> {
            var parent = new CircuitDocument();
            var instance = parent.add(CUSTOM, definition, 0, 0);
            var other = parent.add(CUSTOM, definition, 200, 0);
            var canvas = new CircuitCanvas(parent, ignored -> {});
            instance.inputs[0].setStateOn();
            canvas.advanceClocks(50);
            canvas.advanceClocks(50);
            assertEquals(0, instance.outputs[0].getState());
            canvas.advanceClocks(50);
            assertEquals(1, instance.outputs[0].getState());
            assertEquals(0, other.outputs[0].getState());
        });
    }
}
