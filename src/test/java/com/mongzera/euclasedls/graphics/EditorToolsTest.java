package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.canvas.CanvasViewport.View;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.List;

import static com.mongzera.euclasedls.graphics.CircuitGate.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class EditorToolsTest {
    private static CircuitMouseController controller(CircuitCanvas canvas) {
        canvas.setSize(800, 500);
        return (CircuitMouseController) canvas.getMouseWheelListeners()[0];
    }

    private static void click(CircuitCanvas canvas, Point point, int modifiers) {
        for (int id : new int[]{MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED}) {
            canvas.dispatchEvent(new MouseEvent(canvas, id, 0, modifiers, point.x, point.y, 1, false, MouseEvent.BUTTON1));
        }
    }

    @Test
    void canvasDeleteRequiresConfirmationAndCanBeUndone() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var doc = new CircuitDocument();
            var canvas = new CircuitCanvas(doc, ignored -> {}) {
                boolean confirmed;
                @Override boolean confirmDelete(int count) {
                    assertEquals(2, count);
                    return confirmed;
                }
            };
            canvas.addGate(AND);
            canvas.addGate(OR);
            canvas.getActionMap().get("selectAll").actionPerformed(null);
            canvas.getActionMap().get("deleteGate").actionPerformed(null);
            assertEquals(2, doc.gates().size());
            canvas.confirmed = true;
            canvas.deleteSelection();
            assertTrue(doc.gates().isEmpty());
            canvas.history(true);
            assertEquals(2, doc.gates().size());
        });
    }

    @Test
    void undoRedoAndNewEditThroughMenus() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var doc = new CircuitDocument();
            var canvas = new CircuitCanvas(doc, ignored -> {});
            var control = controller(canvas);
            var bar = new JMenuBar();
            canvas.addEditorMenus(bar);
            JMenu edit = bar.getMenu(0);
            canvas.addGate(AND);
            control.rotate();
            var gate = doc.gates().getFirst();
            assertEquals(76, gate.bounds().width);
            assertEquals(110, gate.bounds().height);
            click(canvas, gate.inputPoint(1), 0);
            assertEquals(1, gate.inputs[1].getState());
            edit.getItem(0).doClick(0);
            assertEquals(0, doc.gates().getFirst().inputs[1].getState());
            edit.getItem(1).doClick(0);
            assertEquals(1, doc.gates().getFirst().inputs[1].getState());
            canvas.history(true);
            canvas.addGate(OR);
            canvas.history(false);
            assertEquals(2, doc.gates().size());
            canvas.reset(false);
            canvas.history(true);
            assertTrue(doc.gates().isEmpty());
        });
    }

    @Test
    void snapGroupDragDuplicateAlignAndFit() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var doc = new CircuitDocument();
            var a = doc.add(AND, 100, 100);
            var b = doc.add(NOT, 300, 210);
            doc.connect(a, b, 0);
            var canvas = new CircuitCanvas(doc, ignored -> {});
            var control = controller(canvas);
            control.snap = true;
            control.selectAll();
            var before = canvas.snapshot();
            canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED, 0, 0, 150, 130, 1, false, 1));
            for (int x : new int[]{80, -13, -211}) {
                canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_DRAGGED, 0, 0, x, 173, 0, false, 0));
            }
            canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_RELEASED, 0, 0, -211, 173, 1, false, 1));
            assertEquals(-260, a.x);
            assertEquals(140, a.y);
            assertEquals(200, b.x - a.x);
            canvas.history(true);
            assertEquals(before, canvas.snapshot());
            control.selectAll();
            control.duplicate();
            assertEquals(4, doc.gates().size());
            assertEquals(2, doc.wires().size());
            control.align(true);
            assertEquals(doc.gates().get(2).x, doc.gates().get(3).x);
            doc.gates().getFirst().x = -20000;
            control.fit();
            var view = canvas.snapshot().view();
            for (CircuitGate gate : doc.gates()) {
                assertTrue(gate.x * view.zoom() + view.offsetX() >= 0);
                assertTrue((gate.x + gate.width) * view.zoom() + view.offsetX() <= 800);
            }
        });
    }

    @Test
    void routedBranchSelectionDeletionAndUndo() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var doc = new CircuitDocument();
            var source = doc.add(INPUT_TERMINAL_NODE, 40, 180);
            var obstacle = doc.add(OR, 330, 180);
            var target = doc.add(OUTPUT_TERMINAL_NODE, 620, 180);
            var other = doc.add(OUTPUT_TERMINAL_NODE, 620, 375);
            source.outputs[0].toggle();
            doc.connect(source, target, 0);
            var canvas = new CircuitCanvas(doc, ignored -> {});
            controller(canvas);
            var path = doc.wires().getFirst().route(doc.gates());
            for (int i = 1; i < path.size(); i++) {
                Point a = path.get(i - 1), b = path.get(i);
                assertFalse(obstacle.bounds().intersectsLine(a.x, a.y, b.x, b.y));
            }
            Point segment = new Point(370, path.get(2).y);
            click(canvas, segment, MouseEvent.SHIFT_DOWN_MASK);
            click(canvas, other.inputPoint(0), 0);
            assertEquals(2, doc.wires().size());
            assertEquals(1, other.inputs[0].getState());
            click(canvas, new Point(580, other.inputPoint(0).y), 0);
            canvas.deleteSelection();
            assertEquals(1, doc.wires().size());
            assertEquals(0, other.inputs[0].getState());
            assertEquals(1, target.inputs[0].getState());
            canvas.history(true);
            assertEquals(2, doc.wires().size());
        });
    }

    @Test
    void notesAndRotationSurviveSaveAndCopyButStayOutOfLogic(@TempDir Path dir) throws Exception {
        var doc = new CircuitDocument();
        var a = doc.add(INPUT_TERMINAL_NODE, 100, 100);
        var b = doc.add(OUTPUT_TERMINAL_NODE, 400, 100);
        doc.connect(a, b, 0);
        var original = doc.toDefinition("Pass");
        var note = doc.add(NOTE, 250, 300);
        note.setLabel("Carry out");
        a.turns = 3;
        assertEquals(original, doc.toDefinition("Pass"));
        var file = dir.resolve("notes.euclase");
        var project = CircuitProject.capture(doc, new View(0, 0, 1));
        project.save(file);
        var restored = CircuitProject.read(file).rebuild();
        assertEquals(project, CircuitProject.capture(restored, project.view()));
        var copy = new CircuitClipboard();
        copy.copy(doc, List.of(note, a));
        var pasted = copy.paste(doc, new Point(50, 400));
        assertEquals("Carry out", pasted.getFirst().label());
        assertEquals(3, pasted.getLast().turns);
    }
}
