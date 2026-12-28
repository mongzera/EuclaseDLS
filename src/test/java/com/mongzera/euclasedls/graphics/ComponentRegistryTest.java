package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.canvas.DeviceGeometry;
import com.mongzera.euclasedls.sim.circuit.GateDefinition;
import org.junit.jupiter.api.Test;

import static com.mongzera.euclasedls.graphics.CircuitGate.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class ComponentRegistryTest {
    @Test
    void primitiveFactoriesMatchPaletteEntriesAndProduceIndependentGates() {
        var registered = java.util.EnumSet.noneOf(GateDefinition.Basic.class);
        for (var kind : CircuitGate.Kind.values()) {
            if (kind == CUSTOM || kind == NOTE) continue;
            if (kind == BUS_INPUT || kind == BUS_OUTPUT || kind == BINARY || kind == DECIMAL || kind == HEX) continue;
            assertNotNull(ComponentRegistry.painter(kind));
            var doc = new CircuitDocument();
            var first = doc.add(kind, 0, 0);
            var second = doc.add(kind, 200, 0);
            if (first.definition instanceof GateDefinition.Basic basic) assertTrue(registered.add(basic));
            if (first.outputs.length > 0) assertNotSame(first.outputs[0], second.outputs[0]);
            if (first.inputs.length > 0) assertNotSame(first.inputs[0], second.inputs[0]);
        }
        assertEquals(java.util.EnumSet.allOf(GateDefinition.Basic.class), registered);
    }

    @Test
    void rotatedControlHitsUseLocalDrawingBounds() {
        var doc = new CircuitDocument();
        var button = doc.add(BUTTON, -80, 240);
        var bus = doc.add(BUS_INPUT, null, 600, -300, 8);
        var delay = doc.add(DELAY, -400, -100);
        for (int turns = 0; turns < 4; turns++) {
            button.turns = bus.turns = delay.turns = turns;
            var face = DeviceGeometry.switchFace();
            assertTrue(button.onInputControl(button.worldPoint(face.x + 1, face.y + 1)));
            assertFalse(button.onInputControl(button.outputPoint(0)));
            var field = DeviceGeometry.wordField(bus.width);
            assertTrue(bus.onInputControl(bus.worldPoint(field.x - 1, field.y + 4)));
            assertFalse(bus.onInputControl(bus.worldPoint(field.x - 5, field.y + 4)));
            assertTrue(delay.onDelayBody(delay.worldPoint(55, 38)));
            assertFalse(delay.onDelayBody(delay.inputPoint(0)));
        }
    }
}
