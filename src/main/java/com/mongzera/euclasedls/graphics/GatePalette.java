package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.persistence.ComponentLibrary;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class GatePalette extends JPanel {

    enum Category {
        ALL("All Components"), BASIC("Basic Gates"), DEVICES("Devices & Buses"),
        STANDARD("Standard Circuits"), CUSTOM("Custom Circuits");

        private final String label;
        Category(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    private final JComboBox<Category> category = new JComboBox<>(Category.values());
    private final JTextField search = new JTextField();
    private final List<SlotButton> components = new ArrayList<>();
    private final JLabel empty = new JLabel("No matching components", SwingConstants.CENTER);
    private final JPanel slots;
    private final Map<Path, SlotButton> files = new LinkedHashMap<>();
    private Path libraryDirectory;
    private final JButton refresh = new JButton("Refresh");

    @FunctionalInterface
    public interface IconPainter {
        void paint(
                Graphics2D g,
                Rectangle bounds,
                Color fill,
                Color outline
        );
    }

    public GatePalette() {
        super(new BorderLayout());

        setPreferredSize(new Dimension(280, 0));
        setBorder(new EmptyBorder(12, 12, 0, 12));
        JLabel title = new JLabel("Components");
        title.putClientProperty("FlatLaf.styleClass", "h3");
        JPanel header = new JPanel(new BorderLayout(8, 10));
        header.setBorder(new EmptyBorder(0, 0, 12, 0));
        header.add(title, BorderLayout.CENTER);
        refresh.setVisible(false);
        header.add(refresh, BorderLayout.EAST);
        search.putClientProperty("JTextField.placeholderText", "Search components");
        search.putClientProperty("JTextField.showClearButton", true);
        search.getAccessibleContext().setAccessibleName("Search components");
        category.getAccessibleContext().setAccessibleName("Component category");
        JPanel filters = new JPanel(new GridLayout(2, 1, 0, 6));
        filters.add(category);
        filters.add(search);
        header.add(filters, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        slots = new JPanel(new GridLayout(0, 2, 8, 8));
        slots.setBorder(new EmptyBorder(0, 0, 12, 4));
        JPanel content = new JPanel(new BorderLayout());
        content.add(slots, BorderLayout.NORTH);
        content.add(empty, BorderLayout.CENTER);
        empty.setVisible(false);
        JScrollPane scroll = new JScrollPane(content, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        add(scroll, BorderLayout.CENTER);
        category.addActionListener(event -> {
            filter();
            scroll.getVerticalScrollBar().setValue(0);
        });
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { filter(); }
            @Override public void removeUpdate(DocumentEvent e) { filter(); }
            @Override public void changedUpdate(DocumentEvent e) { filter(); }
        });
    }

    private void filter() {
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        Category selected = (Category) category.getSelectedItem();
        slots.removeAll();
        for (SlotButton slot : components) {
            if (selected != Category.ALL && selected != slot.category) continue;
            if (slot.getText().toLowerCase(Locale.ROOT).contains(query)) slots.add(slot);
        }
        empty.setVisible(slots.getComponentCount() == 0);
        slots.revalidate();
        slots.repaint();
    }

    // --------------------------------------------------
    // Public API
    // --------------------------------------------------

    public void addSlot(
            String name,
            IconPainter painter,
            Runnable action) {

        addSlot(Category.BASIC, name, painter, action);
    }

    void addSlot(Category group, String name, IconPainter painter, Runnable action) {
        SlotButton slot = new SlotButton(group, name, painter, action);

        slot.setToolTipText(name);
        components.add(slot);
        filter();
    }

    void onRefresh(Path directory, Runnable action) {
        libraryDirectory = directory.toAbsolutePath().normalize();
        refresh.setToolTipText("Reload components from " + directory);
        refresh.addActionListener(event -> action.run());
        refresh.setVisible(true);
    }

    void setRefreshing(boolean busy) {
        refresh.setEnabled(!busy);
    }

    void registerSession(CircuitDefinition definition, CircuitCanvas canvas) {
        registerCustom(null, definition, canvas);
    }

    void registerFile(Path path, CircuitDefinition definition, CircuitCanvas canvas) {
        registerCustom(path.toAbsolutePath().normalize(), definition, canvas);
    }

    private void registerCustom(Path file, CircuitDefinition definition, CircuitCanvas canvas) {
        SlotButton button = new SlotButton(Category.CUSTOM, definition.name(), GatePainter::drawCustom,
                () -> canvas.addCircuit(definition));
        if (file != null) {
            SlotButton old = files.put(file, button);
            if (old != null) components.remove(old);
        }
        boolean saved = file != null && file.getParent().equals(libraryDirectory);
        String action = saved ? "Delete component" : "Remove from palette";
        button.setToolTipText(definition.name() + " (right-click for options)" + (file == null ? "" : " - " + file));
        JPopupMenu menu = new JPopupMenu();
        menu.add(action + "...").addActionListener(event -> {
            String detail = saved ? "Move this file to the library's Deleted folder?\n" + file
                    : file == null ? "This session-only definition will be removed."
                    : "The original file will be kept.\n" + file;
            if (!confirmRemoval(action, definition.name(), detail) || !components.contains(button)) return;
            try {
                if (saved) ComponentLibrary.archive(libraryDirectory, file);
                if (file != null) files.remove(file);
                components.remove(button);
                filter();
            } catch (IOException | SecurityException error) {
                JOptionPane.showMessageDialog(this, error.getMessage(), "Cannot delete component",
                        JOptionPane.ERROR_MESSAGE);
            }
        });
        button.setComponentPopupMenu(menu);
        components.add(button);
        filter();
    }

    boolean confirmRemoval(String action, String name, String detail) {
        return JOptionPane.showOptionDialog(this,
                action + " - " + name + "?\n" + detail + "\nPlaced components will stay on the canvas.",
                action, JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                null, new String[]{action, "Cancel"}, "Cancel") == 0;
    }

    void applyLibrary(Path directory, ComponentLibrary library, CircuitCanvas canvas) {
        Path root = directory.toAbsolutePath().normalize();
        libraryDirectory = root;
        files.entrySet().removeIf(entry -> {
            if (!root.equals(entry.getKey().getParent())) return false;
            components.remove(entry.getValue());
            return true;
        });
        library.entries().forEach((path, definition) -> registerFile(path, definition, canvas));
        filter();
    }

    public void clearSlots() {
        files.clear();
        components.clear();
        filter();
    }

    public int getSlotCount() {
        return components.size();
    }

    // --------------------------------------------------
    // Component slot
    // --------------------------------------------------

    private static final class SlotButton extends JButton {

        private final Category category;

        private SlotButton(Category category, String name, IconPainter painter, Runnable action) {
            super(name);
            this.category = category;
            setPreferredSize(new Dimension(104, 80));
            setMargin(new Insets(4, 4, 4, 4));
            setHorizontalTextPosition(CENTER);
            setVerticalTextPosition(BOTTOM);
            setIconTextGap(5);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setIcon(new Icon() {
                @Override public int getIconWidth() { return 68; }
                @Override public int getIconHeight() { return 40; }

                @Override public void paintIcon(Component component, Graphics graphics, int x, int y) {
                    Graphics2D g = (Graphics2D) graphics.create();
                    try {
                        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        boolean highlight = getModel().isRollover() || hasFocus();
                        painter.paint(g, new Rectangle(x, y, getIconWidth(), getIconHeight()),
                                CircuitPainter.FILL, highlight ? CircuitPainter.ACCENT : getForeground());
                    } finally {
                        g.dispose();
                    }
                }
            });
            addActionListener(e -> action.run());
        }
    }
}
