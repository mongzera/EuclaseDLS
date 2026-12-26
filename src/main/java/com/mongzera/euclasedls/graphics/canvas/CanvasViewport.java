package com.mongzera.euclasedls.graphics.canvas;

import javax.swing.*;
import java.awt.*;

public class CanvasViewport {

    private static final double MIN_ZOOM = 0.25;
    private static final double MAX_ZOOM = 4.0;
    private static final double ZOOM_FACTOR = 1.1;

    private final JPanel canvas;

    private final int worldWidth;
    private final int worldHeight;

    private double zoom = 1.0;

    public CanvasViewport(
            JPanel canvas,
            int worldWidth,
            int worldHeight
    ) {
        this.canvas = canvas;
        this.worldWidth = worldWidth;
        this.worldHeight = worldHeight;

        updateSize();
    }

    public double getZoom() {
        return zoom;
    }

    public int getWorldWidth() {
        return worldWidth;
    }

    public int getWorldHeight() {
        return worldHeight;
    }

    // Coordinate transformations

    public Point toWorld(Point point) {
        return new Point(
                (int) Math.round(point.x / zoom),
                (int) Math.round(point.y / zoom)
        );
    }

    public Point toScreen(Point point) {
        return new Point(
                (int) Math.round(point.x * zoom),
                (int) Math.round(point.y * zoom)
        );
    }

    public void apply(Graphics2D g) {
        g.scale(zoom, zoom);
    }

    // Zooming

    public Point zoomAt(Point anchor, double wheelRotation) {

        double requested = zoom * Math.pow(
                ZOOM_FACTOR,
                -wheelRotation
        );

        double newZoom = Math.max(
                MIN_ZOOM,
                Math.min(MAX_ZOOM, requested)
        );

        if (newZoom == zoom) {
            return toWorld(anchor);
        }

        JViewport viewport = getViewport();

        double worldX = anchor.x / zoom;
        double worldY = anchor.y / zoom;

        Point cursor = new Point(anchor);

        if (viewport != null) {
            Point view = viewport.getViewPosition();
            cursor.translate(-view.x, -view.y);
        }

        zoom = newZoom;

        updateSize();

        if (viewport != null) {

            Point target = new Point(
                    (int) Math.round(
                            worldX * zoom - cursor.x
                    ),
                    (int) Math.round(
                            worldY * zoom - cursor.y
                    )
            );

            setViewPosition(viewport, target);

            Point actual = viewport.getViewPosition();

            anchor = new Point(
                    actual.x + cursor.x,
                    actual.y + cursor.y
            );
        }

        canvas.repaint();

        return toWorld(anchor);
    }

    // Panning

    public Point panBy(Point anchor, int dx, int dy) {

        JViewport viewport = getViewport();

        if (viewport == null) {
            return toWorld(anchor);
        }

        Point cursor = SwingUtilities.convertPoint(
                canvas, anchor, viewport
        );

        Point view = viewport.getViewPosition();

        view.translate(-dx, -dy);

        setViewPosition(viewport, view);

        Point actual = viewport.getViewPosition();

        canvas.repaint();

        return toWorld(new Point(
                actual.x + cursor.x,
                actual.y + cursor.y
        ));
    }

    // Internal viewport management

    private JViewport getViewport() {
        return (JViewport) SwingUtilities.getAncestorOfClass(
                JViewport.class,
                canvas
        );
    }

    private void updateSize() {

        Dimension size = new Dimension(
                (int) Math.ceil(worldWidth * zoom),
                (int) Math.ceil(worldHeight * zoom)
        );

        canvas.setPreferredSize(size);

        JViewport viewport = getViewport();

        if (viewport != null) {

            Dimension extent = viewport.getExtentSize();

            viewport.setViewSize(new Dimension(
                    Math.max(size.width, extent.width),
                    Math.max(size.height, extent.height)
            ));
        }

        canvas.revalidate();
    }

    private void setViewPosition(
            JViewport viewport,
            Point position
    ) {
        Dimension extent = viewport.getExtentSize();
        Dimension size = viewport.getViewSize();

        int maxX = Math.max(0, size.width - extent.width);
        int maxY = Math.max(0, size.height - extent.height);

        viewport.setViewPosition(new Point(
                Math.max(0, Math.min(position.x, maxX)),
                Math.max(0, Math.min(position.y, maxY))
        ));
    }
}