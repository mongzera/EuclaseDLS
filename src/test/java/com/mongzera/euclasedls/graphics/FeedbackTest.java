package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.persistence.CircuitJson;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.SwingUtilities;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static com.mongzera.euclasedls.graphics.CircuitGate.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class FeedbackTest {
    @Test
    void unstableLoopIsEditableAndRecoversAfterDisconnection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var doc = new CircuitDocument();
            var inverter = doc.add(NOT, 150, 150);
            var canvas = new CircuitCanvas(doc, ignored -> {});
            assertEquals("Connected.", doc.connect(inverter, inverter, 0));
            canvas.recordEdit();
            assertTrue(doc.wires().getFirst().isUnstable());
            assertEquals(true, canvas.getClientProperty("unstable"));
            doc.disconnect(inverter, 0);
            canvas.recordEdit();
            assertFalse(inverter.isUnstable());
            assertEquals(false, canvas.getClientProperty("unstable"));
            canvas.history(true);
            assertTrue(doc.gates().getFirst().isUnstable());
            canvas.history(false);
            assertFalse(doc.gates().getFirst().isUnstable());
        });
    }

    @Test
    void savedNestedLatchHoldsBothStates(@TempDir Path dir) throws Exception {
        var latch = CircuitExamples.ALL.stream().filter(e -> e.name().equals("SR Latch (NOR)"))
                .findFirst().orElseThrow().project(900, 600).rebuild().toDefinition("Latch");
        var wrapper = new CircuitDefinition("Wrapper", List.of("S", "R"), List.of("Q"),
                Map.of("memory", latch), List.of(
                new CircuitDefinition.Connection("$input", 0, "memory", 0),
                new CircuitDefinition.Connection("$input", 1, "memory", 1),
                new CircuitDefinition.Connection("memory", 0, "$output", 0)));
        Path file = dir.resolve("latch.json");
        CircuitJson.save(file, wrapper);
        var circuit = CircuitJson.load(file).instantiate();
        var other = wrapper.instantiate();
        assertEquals(0, circuit.getOutputNode(0).getState());
        for (int pin : new int[]{0, 1, 0}) {
            circuit.getInputNode(pin).setStateOn();
            circuit.getInputNode(pin).setStateOff();
            assertEquals(1 - pin, circuit.getOutputNode(0).getState());
            assertFalse(circuit.isUnstable());
            assertEquals(0, other.getOutputNode(0).getState());
        }
    }
}
