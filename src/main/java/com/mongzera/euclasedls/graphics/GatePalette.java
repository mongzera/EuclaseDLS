package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.persistence.ComponentLibrary;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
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

public final class GatePalette extends JPanel {

    private final JTextField search = new JTextField();
    private final List<SlotButton> components = new ArrayList<>();
    private final JLabel empty = new JLabel("No matching components", SwingConstants.CENTER);
    private final JPanel slots;
    private final Map<Path, SlotButton> files = new LinkedHashMap<>();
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
        header.add(search, BorderLayout.SOUTH);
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
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { filter(); }
            @Override public void removeUpdate(DocumentEvent e) { filter(); }
            @Override public void changedUpdate(DocumentEvent e) { filter(); }
        });
    }

    private void filter() {
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        slots.removeAll();
        for (SlotButton slot : components) {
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

        SlotButton slot = new SlotButton(
                name,
                painter,
                action
        );

        slot.setToolTipText(name);
        components.add(slot);
        filter();
    }

    void onRefresh(Path directory, Runnable action) {
        refresh.setToolTipText("Reload components from " + directory);
        refresh.addActionListener(event -> action.run());
        refresh.setVisible(true);
    }

    void setRefreshing(boolean busy) {
        refresh.setEnabled(!busy);
    }

    void registerFile(Path path, CircuitDefinition definition, CircuitCanvas canvas) {
        Path file = path.toAbsolutePath().normalize();
        SlotButton button = new SlotButton(definition.name(), GatePainter::drawCustom,
                () -> canvas.addCircuit(definition));
        button.setToolTipText(definition.name() + " - " + file);
        SlotButton old = files.put(file, button);
        if (old != null) components.remove(old);
        components.add(button);
        filter();
    }

    void applyLibrary(Path directory, ComponentLibrary library, CircuitCanvas canvas) {
        Path root = directory.toAbsolutePath().normalize();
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

        private SlotButton(String name, IconPainter painter, Runnable action) {
            super(name);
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
