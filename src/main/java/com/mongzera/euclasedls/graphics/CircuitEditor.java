package com.mongzera.euclasedls.graphics;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Entry point: only Swing/Graphics2D; no new dependencies. */
public final class CircuitEditor {
    private static final Color PANEL = new Color(25, 34, 46);

    public static void main(String[] args) {
        SwingUtilities.invokeLater(CircuitEditor::open);
    }

    public static void open() {
        JFrame frame = new JFrame("EuclaseDLS — Circuit Editor");
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        JLabel status = new JLabel(" ");
        status.setForeground(CircuitPainter.TEXT);
        status.setBorder(new EmptyBorder(9, 14, 9, 14));
        status.setOpaque(true);
        status.setBackground(PANEL);

        CircuitDocument document = new CircuitDocument();
        CircuitCanvas canvas = new CircuitCanvas(document, status::setText);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 9));
        toolbar.setBackground(PANEL);
        JLabel title = new JLabel("EuclaseDLS");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
        title.setForeground(CircuitPainter.TEXT);
        title.setBorder(new EmptyBorder(0, 6, 0, 12));
        toolbar.add(title);

        toolbar.add(button( "+ INPUT", () -> canvas.addGate(CircuitGate.Kind.TERMINAL_NODE) ));
        toolbar.add(button("+ AND", () -> canvas.addGate(CircuitGate.Kind.AND)));
        toolbar.add(button("+ OR", () -> canvas.addGate(CircuitGate.Kind.OR)));
        toolbar.add(button("+ XOR", () -> canvas.addGate(CircuitGate.Kind.XOR)));
        toolbar.add(button("Delete", canvas::deleteSelection));
        toolbar.add(button("Example", () -> canvas.reset(true)));
        toolbar.add(button("Clear", () -> canvas.reset(false)));

        JLabel legend = new JLabel("Green = 1   |   Gray = 0");
        legend.setForeground(CircuitPainter.LOW);
        legend.setBorder(new EmptyBorder(0, 14, 0, 0));
        toolbar.add(legend);

        JScrollPane scroll = new JScrollPane(canvas);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getHorizontalScrollBar().setUnitIncrement(24);
        scroll.getVerticalScrollBar().setUnitIncrement(24);

        frame.add(toolbar, BorderLayout.NORTH);
        frame.add(scroll, BorderLayout.CENTER);
        frame.add(status, BorderLayout.SOUTH);
        frame.setSize(1100, 730);
        frame.setMinimumSize(new Dimension(780, 480));
        frame.setLocationRelativeTo(null);
        canvas.reset(true);
        frame.setVisible(true);
    }

    private static JButton button(String label, Runnable action) {
        JButton button = new JButton(label);
        button.setFocusable(false);
        button.setForeground(CircuitPainter.TEXT);
        button.setBackground(CircuitPainter.FILL);
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(66, 83, 104)),
                new EmptyBorder(7, 12, 7, 12)));
        button.addActionListener(e -> action.run());
        return button;
    }
}
