package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.canvas.DeviceGeometry;
import java.awt.*;
import java.awt.geom.*;

public final class GatePainter {

    public static final int WIDTH = 110;
    public static final int HEIGHT = 76;

    private GatePainter() {}

    public static void drawAnd(
            Graphics2D g, Rectangle bounds,
            Color fill, Color outline) {

        draw(g, bounds, andShape(), fill, outline, false, false);
    }

    public static void drawNand(
            Graphics2D g, Rectangle bounds,
            Color fill, Color outline) {

        draw(g, bounds, andShape(), fill, outline, true, false);
    }

    public static void drawOr(
            Graphics2D g, Rectangle bounds,
            Color fill, Color outline) {

        draw(g, bounds, orShape(), fill, outline, false, false);
    }

    public static void drawNor(
            Graphics2D g, Rectangle bounds,
            Color fill, Color outline) {

        draw(g, bounds, orShape(), fill, outline, true, false);
    }

    public static void drawXor(
            Graphics2D g, Rectangle bounds,
            Color fill, Color outline) {

        draw(g, bounds, orShape(), fill, outline, false, true);
    }

    public static void drawXnor(
            Graphics2D g, Rectangle bounds,
            Color fill, Color outline) {

        draw(g, bounds, orShape(), fill, outline, true, true);
    }

    public static void drawNot(
            Graphics2D g, Rectangle bounds,
            Color fill, Color outline) {

        draw(g, bounds, triangleShape(), fill, outline, true, false);
    }

    public static void drawBuffer(
            Graphics2D g, Rectangle bounds,
            Color fill, Color outline) {

        draw(g, bounds, triangleShape(), fill, outline, false, false);
    }

    public static void drawCustom(
            Graphics2D g, Rectangle bounds,
            Color fill, Color outline) {

        Rectangle block = DeviceGeometry.block();
        Shape shape = new RoundRectangle2D.Double(block.x, block.y, block.width, block.height, 8, 8);

        draw(g, bounds, shape, fill, outline, false, false);
    }

    // --------------------------------------------------
    // Shape definitions
    // --------------------------------------------------

    private static Shape andShape() {
        Path2D p = new Path2D.Double();

        p.moveTo(22, 10);
        p.lineTo(51, 10);
        p.curveTo(105, 10, 105, 66, 51, 66);
        p.lineTo(22, 66);
        p.closePath();

        return p;
    }

    private static Shape orShape() {
        Path2D p = new Path2D.Double();

        p.moveTo(18, 10);
        p.curveTo(53, 8, 75, 11, 92, 38);
        p.curveTo(75, 65, 53, 68, 18, 66);
        p.curveTo(35, 48, 35, 28, 18, 10);
        p.closePath();

        return p;
    }

    private static Shape triangleShape() {
        Path2D p = new Path2D.Double();

        p.moveTo(27, 10);
        p.lineTo(92, 38);
        p.lineTo(27, 66);
        p.closePath();

        return p;
    }

    // --------------------------------------------------
    // Common rendering
    // --------------------------------------------------

    private static void draw(
            Graphics2D g,
            Rectangle bounds,
            Shape shape,
            Color fill,
            Color outline,
            boolean inverted,
            boolean exclusive) {

        Graphics2D d = (Graphics2D) g.create();

        try {
            d.translate(bounds.x, bounds.y);

            d.scale(
                    bounds.width / (double) WIDTH,
                    bounds.height / (double) HEIGHT
            );

            d.setStroke(new BasicStroke(2f));

            d.setColor(fill);
            d.fill(shape);

            d.setColor(outline);
            d.draw(shape);

            // Additional curve for XOR and XNOR
            if (exclusive) {
                Path2D curve = new Path2D.Double();

                curve.moveTo(10, 10);
                curve.curveTo(27, 28, 27, 48, 10, 66);

                d.draw(curve);
            }

            // Inversion bubble for NOT, NAND, NOR, XNOR
            if (inverted) {
                Shape bubble = new Ellipse2D.Double(
                        92, 33, 10, 10
                );

                d.setColor(fill);
                d.fill(bubble);

                d.setColor(outline);
                d.draw(bubble);
            }

        } finally {
            d.dispose();
        }
    }
}