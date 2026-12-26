package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.canvas.CanvasViewport.View;
import com.mongzera.euclasedls.persistence.CircuitJson;
import com.mongzera.euclasedls.sim.circuit.Bus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;

import static com.mongzera.euclasedls.graphics.CircuitGate.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class BusTest {
    @Test
    void unsignedDisplaysAndIndependentFanout() {
        var doc = new CircuitDocument();
        var source = doc.add(BUS_INPUT, null, 0, 0, 32);
        var binary = doc.add(BINARY, null, 300, 0, 32);
        var decimal = doc.add(DECIMAL, null, 300, 100, 32);
        var hex = doc.add(HEX, null, 300, 200, 32);
        for (var display : List.of(binary, decimal, hex)) doc.connect(source, display, 0);
        Bus.write(source.outputs, 0, 32, 0xFFFFFFFFL);
        assertEquals("1".repeat(32), DevicePainter.wordText(binary));
        assertEquals("4294967295", DevicePainter.wordText(decimal));
        assertEquals("0xFFFFFFFF", DevicePainter.wordText(hex));
        assertThrows(IllegalArgumentException.class, () -> Bus.write(source.outputs, 0, 32, 1L << 32));
        doc.disconnect(binary, 0);
        Bus.write(source.outputs, 0, 32, 42);
        assertEquals("0".repeat(32), DevicePainter.wordText(binary));
        assertEquals("42", DevicePainter.wordText(decimal));
        assertEquals("0x0000002A", DevicePainter.wordText(hex));
        assertTrue(doc.connect(source, doc.add(LED, 0, 400), 0).contains("mismatch"));
        assertTrue(doc.connect(source, doc.add(HEX, null, 0, 500, 8), 0).contains("mismatch"));
        assertEquals(2, doc.wires().size());
        assertThrows(IllegalArgumentException.class, () -> Bus.adapter(33, false));
        assertThrows(IllegalArgumentException.class, () -> Bus.adapter(1, true));
    }

    @Test
    void groupedAdderRetainsScalarCarryAndSurvivesExport(@TempDir Path dir) throws Exception {
        var original = CircuitJson.load(Path.of("examples/components/8-bit Adder.json"));
        var grouped = Bus.grouped(original);
        assertEquals(List.of(8, 8, 1), grouped.inputWidths());
        assertEquals(List.of(8, 1), grouped.outputWidths());
        var doc = new CircuitDocument();
        var a = doc.add(BUS_INPUT, null, 0, 0, 8);
        var b = doc.add(BUS_INPUT, null, 0, 100, 8);
        var cin = doc.add(INPUT_TERMINAL_NODE, 0, 200);
        var adder = doc.add(CUSTOM, grouped, 300, 80);
        var sum = doc.add(BUS_OUTPUT, null, 600, 0, 8);
        var carry = doc.add(OUTPUT_TERMINAL_NODE, 600, 100);
        doc.connect(a, adder, 0);
        doc.connect(b, adder, 1);
        doc.connect(cin, adder, 2);
        doc.connect(adder, 0, sum, 0);
        doc.connect(adder, 1, carry, 0);
        assertEquals(List.of("A [8]", "B [8]", "Cin"), adder.inputLabels());
        Bus.write(a.outputs, 0, 8, 255);
        Bus.write(b.outputs, 0, 8, 1);
        cin.outputs[0].toggle();
        assertEquals(1, Bus.read(sum.inputs, 0, 8));
        assertEquals(1, carry.inputs[0].getState());
        var file = dir.resolve("wrapped.json");
        CircuitJson.save(file, doc.toDefinition("Wrapped"));
        var restored = CircuitJson.load(file);
        assertEquals(grouped.inputWidths(), restored.inputWidths());
        assertEquals(grouped.outputWidths(), restored.outputWidths());
        var instance = restored.instantiate();
        Bus.write(instance.getInputNodes(), 0, 8, 137);
        Bus.write(instance.getInputNodes(), 8, 8, 127);
        assertEquals(1, instance.getOutputNode(3).getState());
        assertEquals(1, instance.getOutputNode(8).getState());
    }

    @Test
    void saveCopyAndUndoPreserveAdaptersAndValues(@TempDir Path dir) throws Exception {
        var example = CircuitExamples.ALL.stream().filter(e -> e.name().equals("4-bit Bus")).findFirst().orElseThrow();
        var before = example.project(1100, 600);
        var file = dir.resolve("bus.euclase");
        before.save(file);
        var project = CircuitProject.read(file);
        assertEquals(before, project);
        SwingUtilities.invokeAndWait(() -> {
            var doc = new CircuitDocument();
            var canvas = new CircuitCanvas(doc, message -> {});
            canvas.setSize(1100, 600);
            canvas.openProject(project);
            assertEquals("1010", DevicePainter.wordText(doc.gates().get(4)));
            var graphics = new BufferedImage(1100, 600, BufferedImage.TYPE_INT_RGB).createGraphics();
            try {
                canvas.paint(graphics);
            } finally {
                graphics.dispose();
            }
            var clipboard = new CircuitClipboard();
            clipboard.copy(doc, doc.gates());
            var pasted = clipboard.paste(doc, new Point(0, 700));
            assertEquals("10", DevicePainter.wordText(pasted.get(5)));
            Bus.write(pasted.getFirst().outputs, 0, 4, 7);
            assertEquals("7", DevicePainter.wordText(pasted.get(5)));
            assertEquals("10", DevicePainter.wordText(doc.gates().get(5)));
            canvas.recordEdit();
            canvas.history(true);
            assertEquals(before, canvas.snapshot());
            canvas.history(false);
            assertEquals(14, doc.gates().size());
        });
    }

    @Test
    void manuallyDrivenMultiBitInputsPersist() {
        var doc = new CircuitDocument();
        var splitter = doc.add(CUSTOM, Bus.adapter(5, true), 0, 0);
        Bus.write(splitter.inputs, 0, 5, 21);
        var project = CircuitProject.capture(doc, new View(0, 0, 1));
        var restored = project.rebuild().gates().getFirst();
        assertEquals(21, Bus.read(restored.outputs, 0, 5));
    }
}
