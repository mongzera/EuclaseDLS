package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.persistence.CircuitJson;
import com.mongzera.euclasedls.persistence.ComponentLibrary;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ComponentLibraryTest {
    @Test
    void categoryAndSearchSurviveRefresh(@TempDir Path root) throws Exception {
        var pass = new CircuitDefinition("Pass", List.of("A"), List.of("Y"), Map.of(),
                List.of(new CircuitDefinition.Connection("$input", 0, "$output", 0)));
        Path file = root.resolve("pass.json");
        SwingUtilities.invokeAndWait(() -> {
            var canvas = new CircuitCanvas(new CircuitDocument(), ignored -> {});
            var palette = CircuitEditor.createPalette(canvas);
            var category = findControl(palette, JComboBox.class);
            var search = findControl(palette, JTextField.class);
            palette.registerSession(pass, canvas);
            var library = new ComponentLibrary(Map.of(file, pass), List.of());
            palette.applyLibrary(root, library, canvas);
            assertNotNull(findSlot(palette, file));
            category.setSelectedItem(GatePalette.Category.BASIC);
            assertNull(findSlot(palette, file));
            assertNotNull(findSlot(palette, Path.of("AND")));
            category.setSelectedItem(GatePalette.Category.STANDARD);
            assertNotNull(findSlot(palette, Path.of("Half Adder")));
            category.setSelectedItem(GatePalette.Category.DEVICES);
            assertNotNull(findSlot(palette, Path.of("Bus Input")));
            category.setSelectedItem(GatePalette.Category.CUSTOM);
            assertNull(findSlot(palette, Path.of("Half Adder")));
            search.setText("xyz");
            assertNull(findSlot(palette, file));
            palette.applyLibrary(root, library, canvas);
            assertNull(findSlot(palette, file));
            search.setText("PASS");
            assertNotNull(findSlot(palette, file));
            assertEquals(GatePalette.Category.CUSTOM, category.getSelectedItem());
        });
    }

    private static <T> T findControl(Container parent, Class<T> type) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child)) return type.cast(child);
            if (child instanceof Container nested) {
                T found = findControl(nested, type);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test
    void refreshPreservesSessionAndPlacedGates(@TempDir Path home) throws Exception {
        Path root = home.resolve("components");
        assertTrue(ComponentLibrary.scan(root).entries().isEmpty());
        CircuitDefinition pass = new CircuitDefinition("Pass", List.of("A"), List.of("Y"), Map.of(),
                List.of(new CircuitDefinition.Connection("$input", 0, "$output", 0)));
        Path file = root.resolve("pass.JSON");
        CircuitJson.save(file, pass);
        Files.writeString(root.resolve("broken.json"), "{");
        Files.writeString(root.resolve("ignored.txt"), "text");
        ComponentLibrary library = ComponentLibrary.scan(root);
        assertEquals(Map.of(file, pass), library.entries());
        assertEquals(1, library.errors().size());
        Files.delete(file);
        ComponentLibrary removed = ComponentLibrary.scan(root);
        SwingUtilities.invokeAndWait(() -> {
            CircuitDocument doc = new CircuitDocument();
            CircuitCanvas canvas = new CircuitCanvas(doc, ignored -> {});
            GatePalette palette = new GatePalette();
            palette.addSlot("Session", GatePainter::drawCustom, () -> {});
            palette.registerFile(home.resolve("external.json"), pass, canvas);
            palette.applyLibrary(root, library, canvas);
            palette.applyLibrary(root, library, canvas);
            palette.registerFile(file, pass, canvas);
            assertEquals(3, palette.getSlotCount());
            JButton slot = findSlot(palette, file);
            assertNotNull(slot);
            slot.doClick(0);
            slot.doClick(0);
            palette.applyLibrary(root, removed, canvas);
            assertEquals(2, palette.getSlotCount());
            assertEquals(2, doc.gates().size());
            doc.gates().get(0).inputs[0].toggle();
            assertEquals(1, doc.gates().get(0).outputs[0].getState());
            assertEquals(0, doc.gates().get(1).outputs[0].getState());
        });
    }

    @Test
    void confirmedRemovalArchivesOnlyLibraryFiles(@TempDir Path home) throws Exception {
        Path root = Files.createDirectory(home.resolve("components"));
        Path file = root.resolve("pass.json");
        Path external = home.resolve("external.json");
        var pass = new CircuitDefinition("Pass", List.of("A"), List.of("Y"), Map.of(),
                List.of(new CircuitDefinition.Connection("$input", 0, "$output", 0)));
        CircuitJson.save(file, pass);
        CircuitJson.save(external, pass);
        var library = ComponentLibrary.scan(root);
        SwingUtilities.invokeAndWait(() -> {
            var doc = new CircuitDocument();
            var canvas = new CircuitCanvas(doc, ignored -> {});
            var palette = new GatePalette() {
                boolean confirmed;
                @Override boolean confirmRemoval(String action, String name, String detail) {
                    return confirmed;
                }
            };
            palette.applyLibrary(root, library, canvas);
            JButton slot = findSlot(palette, file);
            slot.doClick(0);
            JMenuItem delete = (JMenuItem) slot.getComponentPopupMenu().getComponent(0);
            delete.doClick(0);
            assertTrue(Files.exists(file));
            assertEquals(1, palette.getSlotCount());
            palette.confirmed = true;
            delete.doClick(0);
            assertEquals(0, palette.getSlotCount());
            var placed = doc.gates().getFirst();
            placed.inputs[0].toggle();
            assertEquals(1, placed.outputs[0].getState());
            palette.registerFile(external, pass, canvas);
            ((JMenuItem) findSlot(palette, external).getComponentPopupMenu().getComponent(0)).doClick(0);
            assertEquals(0, palette.getSlotCount());
        });
        assertTrue(Files.exists(external));
        assertTrue(Files.exists(root.resolve("Deleted/pass.json")));
        assertTrue(ComponentLibrary.scan(root).entries().isEmpty());
    }

    private JButton findSlot(Container parent, Path file) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton button && button.getToolTipText() != null &&
                    button.getToolTipText().endsWith(file.toString())) return button;
            if (child instanceof Container nested) {
                JButton found = findSlot(nested, file);
                if (found != null) return found;
            }
        }
        return null;
    }
}
