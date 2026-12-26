package com.mongzera.euclasedls.graphics.canvas;

import javax.swing.JPanel;
import java.awt.Graphics2D;
import java.awt.Point;

/** The panel stays window-sized. Offsets are in screen pixels at every zoom. */
public class CanvasViewport {
    private static final double MIN_ZOOM = 0.0000001;
    private static final double MAX_ZOOM = 4.0;
    private static final double ZOOM_FACTOR = 1.1;

    private final JPanel canvas;
    private double offsetX, offsetY;
    private double zoom = 1.0;

    public CanvasViewport(JPanel canvas) {
        this.canvas = canvas;
    }

    /** @deprecated The camera no longer needs world dimensions. */
    @Deprecated
    public CanvasViewport(JPanel canvas, int worldWidth, int worldHeight) {
        this(canvas);
    }

    /** @deprecated There is no fixed world width. */
    @Deprecated
    public int getWorldWidth() { return Integer.MAX_VALUE; }

    /** @deprecated There is no fixed world height. */
    @Deprecated
    public int getWorldHeight() { return Integer.MAX_VALUE; }

    private void setZoom(double value) {
        zoom = value;
        canvas.putClientProperty("zoom", value);
    }

    public double getZoom() { return zoom; }

    public Point toWorld(Point point) {
        return new Point((int) Math.round((point.x - offsetX) / zoom),
                         (int) Math.round((point.y - offsetY) / zoom));
    }

    public Point toScreen(Point point) {
        return new Point((int) Math.round(point.x * zoom + offsetX),
                         (int) Math.round(point.y * zoom + offsetY));
    }

    public void apply(Graphics2D g) {
        g.translate(offsetX, offsetY);
        g.scale(zoom, zoom);
    }

    public Point zoomAt(Point anchor, double wheelRotation) {
        double next = Math.clamp(zoom * Math.pow(ZOOM_FACTOR, -wheelRotation), Math.min(zoom, 0.25), MAX_ZOOM);
        // Preserve the exact world position beneath the cursor across zoom steps.
        double ratio = next / zoom;
        offsetX = anchor.x - (anchor.x - offsetX) * ratio;
        offsetY = anchor.y - (anchor.y - offsetY) * ratio;
        setZoom(next);
        canvas.repaint();
        return toWorld(anchor);
    }

    public Point panBy(Point anchor, int dx, int dy) {
        offsetX += dx;
        offsetY += dy;
        canvas.repaint();
        return toWorld(anchor);
    }

    public record View(double offsetX, double offsetY, double zoom) {
        public View {
            if (!Double.isFinite(offsetX) || !Double.isFinite(offsetY) ||
                    !Double.isFinite(zoom) || zoom < MIN_ZOOM || zoom > MAX_ZOOM) {
                throw new IllegalArgumentException("Invalid viewport");
            }
        }
    }

    public View snapshot() {
        return new View(offsetX, offsetY, zoom);
    }

    public void restore(View view) {
        offsetX = view.offsetX();
        offsetY = view.offsetY();
        setZoom(view.zoom());
        canvas.repaint();
    }

    public void fit(java.awt.Rectangle area) {
        double scale = Math.clamp(Math.min(canvas.getWidth() / (area.width + 100.0),
                canvas.getHeight() / (area.height + 100.0)), MIN_ZOOM, MAX_ZOOM);
        restore(new View(canvas.getWidth() / 2.0 - area.getCenterX() * scale,
                canvas.getHeight() / 2.0 - area.getCenterY() * scale, scale));
    }

    public void reset() {
        offsetX = offsetY = 0;
        setZoom(1.0);
        canvas.repaint();
    }
}
