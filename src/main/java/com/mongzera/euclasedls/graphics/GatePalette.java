package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.persistence.ComponentLibrary;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public final class GatePalette extends JPanel {

    private static final Color BACKGROUND =
            new Color(25, 34, 46);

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

        setBackground(BACKGROUND);
        setPreferredSize(new Dimension(270, 0));

        setBorder(BorderFactory.createMatteBorder(
                0, 1, 0, 0,
                new Color(52, 68, 87)
        ));

        // Palette header
        JLabel title = new JLabel("Components");

        title.setForeground(CircuitPainter.TEXT);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 15f));
        title.setBorder(new EmptyBorder(14, 12, 14, 12));

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(BACKGROUND);
        header.add(title, BorderLayout.CENTER);
        refresh.setVisible(false);
        header.add(refresh, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // Two-column component grid
        slots = new JPanel(new GridLayout(0, 2, 8, 8));
        slots.setBackground(BACKGROUND);
        slots.setBorder(new EmptyBorder(0, 10, 10, 10));

        // Keep the slots aligned at the top
        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(BACKGROUND);
        content.add(slots, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(
                content,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER
        );

        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(BACKGROUND);
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        add(scroll, BorderLayout.CENTER);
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
        slots.add(slot);
        slots.revalidate();
        slots.repaint();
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
        if (old != null) slots.remove(old);
        slots.add(button);
        slots.revalidate();
        slots.repaint();
    }

    void applyLibrary(Path directory, ComponentLibrary library, CircuitCanvas canvas) {
        Path root = directory.toAbsolutePath().normalize();
        files.entrySet().removeIf(entry -> {
            if (!root.equals(entry.getKey().getParent())) return false;
            slots.remove(entry.getValue());
            return true;
        });
        library.entries().forEach((path, definition) -> registerFile(path, definition, canvas));
        slots.revalidate();
        slots.repaint();
    }

    public void clearSlots() {
        files.clear();
        slots.removeAll();
        slots.revalidate();
        slots.repaint();
    }

    public int getSlotCount() {
        return slots.getComponentCount();
    }

    // --------------------------------------------------
    // Component slot
    // --------------------------------------------------

    private static final class SlotButton extends JButton {

        private final String name;
        private final IconPainter painter;

        private SlotButton(
                String name,
                IconPainter painter,
                Runnable action) {

            super(name);

            this.name = name;
            this.painter = painter;

            setPreferredSize(new Dimension(110, 90));

            setContentAreaFilled(false);
            setBorderPainted(false);
            setRolloverEnabled(true);

            setCursor(Cursor.getPredefinedCursor(
                    Cursor.HAND_CURSOR
            ));

            setToolTipText("Add " + name);

            addActionListener(e -> action.run());
        }

        @Override
        protected void paintComponent(Graphics graphics) {

            Graphics2D g = (Graphics2D) graphics.create();

            try {
                g.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                int width = getWidth();
                int height = getHeight();

                boolean hovered = getModel().isRollover();
                boolean pressed = getModel().isPressed();

                Color background;

                if (pressed) {
                    background = new Color(48, 72, 100);
                } else if (hovered) {
                    background = new Color(48, 65, 85);
                } else {
                    background = CircuitPainter.FILL;
                }

                // Slot background
                g.setColor(background);

                g.fillRoundRect(
                        0, 0, width - 1, height - 1,
                        8, 8
                );

                // Slot border
                g.setColor(
                        hovered || hasFocus()
                                ? CircuitPainter.ACCENT
                                : new Color(66, 83, 104)
                );

                g.drawRoundRect(
                        0, 0, width - 1, height - 1,
                        8, 8
                );

                // Component icon
                Rectangle iconBounds = new Rectangle(
                        12,
                        7,
                        Math.max(1, width - 24),
                        Math.max(1, height - 34)
                );

                painter.paint(
                        g,
                        iconBounds,
                        background,
                        CircuitPainter.LOW
                );

                // Component name
                g.setColor(CircuitPainter.TEXT);

                g.setFont(new Font(
                        Font.SANS_SERIF,
                        Font.BOLD,
                        12
                ));

                FontMetrics fm = g.getFontMetrics();

                String label = name;
                if (fm.stringWidth(label) > width - 8) {
                    int end = label.length();
                    while (end > 0 && fm.stringWidth(label.substring(0, end) + "...") > width - 8) end--;
                    label = label.substring(0, end) + "...";
                }
                int textX = (width - fm.stringWidth(label)) / 2;
                int textY = height - 11;

                g.drawString(label, textX, textY);

            } finally {
                g.dispose();
            }
        }
    }
}
