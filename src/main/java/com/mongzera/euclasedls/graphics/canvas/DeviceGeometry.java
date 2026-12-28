package com.mongzera.euclasedls.graphics.canvas;

import java.awt.Rectangle;

/** Local shapes before placement and rotation. Each caller gets its own rectangle. */
public final class DeviceGeometry {
    private DeviceGeometry() {}

    public static Rectangle switchFace() { return new Rectangle(15, 15, 50, 46); }
    public static Rectangle wordField(int width) { return new Rectangle(18, 24, width - 36, 34); }
    public static Rectangle block() { return new Rectangle(18, 10, 74, 56); }
}
