package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.canvas.CanvasViewport;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.*;

class CanvasViewportTest {
    @Test
    void panZoomAndReturnHome() {
        JPanel panel = new JPanel();
        CanvasViewport camera = new CanvasViewport(panel);
        Point cursor = new Point(320, 220);
        Point world = camera.panBy(cursor, 50000, -80000);
        assertEquals(new Point(-49680, 80220), world);
        for (int step : new int[]{-4, 3, 50, -100}) {
            assertEquals(world, camera.zoomAt(cursor, step));
            assertEquals(cursor, camera.toScreen(world));
        }
        camera.reset();
        assertEquals(1.0, camera.getZoom());
        assertEquals(cursor, camera.toWorld(cursor));
    }

    @Test
    void dragAndPasteAcrossFormerEdges() {
        CircuitDocument doc = new CircuitDocument();
        CircuitGate a = doc.add(CircuitGate.Kind.NOT, 50, 100);
        CircuitGate b = doc.add(CircuitGate.Kind.AND, 300, 50);
        CircuitSelection selection = new CircuitSelection();
        selection.selectAll(doc.gates());
        selection.beginDrag(new Point(50, 100));
        selection.dragTo(new Point(-10000, 20000));
        assertEquals(-10000, a.x);
        assertEquals(19950, b.y);
        CircuitClipboard clipboard = new CircuitClipboard();
        clipboard.copy(doc, selection.getSelected());
        var copy = clipboard.paste(doc, new Point(50000, -60000));
        assertEquals(50250, copy.get(1).x);
        assertEquals(-59950, copy.get(0).y);
    }

    @Test
    void placingAndRenderingAfterMiddleButtonPan() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            CircuitDocument doc = new CircuitDocument();
            CircuitCanvas canvas = new CircuitCanvas(doc, message -> {});
            canvas.setSize(800, 600);
            canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED, 0, 0,
                    100, 100, 100, 100, 1, false, MouseEvent.BUTTON2));
            canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_DRAGGED, 1, 0,
                    5100, -2900, 5100, -2900, 0, false, MouseEvent.NOBUTTON));
            canvas.dispatchEvent(new MouseEvent(canvas, MouseEvent.MOUSE_RELEASED, 2, 0,
                    5100, -2900, 5100, -2900, 1, false, MouseEvent.BUTTON2));
            canvas.addGate(CircuitGate.Kind.NOT);
            assertTrue(doc.gates().get(0).bounds().contains(-4600, 3300));
            var image = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
            var graphics = image.createGraphics();
            try {
                canvas.paint(graphics);
            } finally {
                graphics.dispose();
            }
            assertNotEquals(CircuitPainter.BACKGROUND.getRGB(), image.getRGB(400, 300));
            canvas.getActionMap().get("resetView").actionPerformed(null);
            canvas.addGate(CircuitGate.Kind.NOT);
            assertTrue(doc.gates().get(1).bounds().contains(400, 300));
        });
    }
}
