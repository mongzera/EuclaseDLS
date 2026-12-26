package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import com.mongzera.euclasedls.sim.circuit.TerminalNode;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public final class CircuitEditor {

    private static final Color PANEL =
            new Color(25, 34, 46);

    private CircuitEditor() {}

    public static void main(String[] args) {
        SwingUtilities.invokeLater(CircuitEditor::open);
    }

    public static void open() {

        JFrame frame = new JFrame(
                "EuclaseDLS — Circuit Editor"
        );

        frame.setDefaultCloseOperation(
                JFrame.DISPOSE_ON_CLOSE
        );

        // Status bar
        JLabel status = createStatusBar();

        // Circuit
        CircuitDocument document = new CircuitDocument();

        CircuitCanvas canvas = new CircuitCanvas(
                document,
                status::setText
        );

        // Interface panels
        JPanel toolbar = createToolbar(canvas);

        GatePalette palette = createPalette(canvas);

        toolbar.add(button("Create Component", () ->
                createComponent(canvas, document, palette, status)));

        JScrollPane scroll = new JScrollPane(canvas);

        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getHorizontalScrollBar().setUnitIncrement(24);
        scroll.getVerticalScrollBar().setUnitIncrement(24);

        // Layout
        frame.add(toolbar, BorderLayout.NORTH);
        frame.add(scroll, BorderLayout.CENTER);
        frame.add(palette, BorderLayout.EAST);
        frame.add(status, BorderLayout.SOUTH);

        frame.setSize(1280, 730);
        frame.setMinimumSize(new Dimension(900, 480));
        frame.setLocationRelativeTo(null);

        canvas.reset(true);

        frame.setVisible(true);
    }

    // --------------------------------------------------
    // Component palette
    // --------------------------------------------------

    private static void createComponent(CircuitCanvas canvas, CircuitDocument document,
                                        GatePalette palette, JLabel status) {
        JPanel fields = new JPanel(new GridLayout(0, 2, 8, 6));
        JTextField name = new JTextField(18);
        fields.add(new JLabel("Component name"));
        fields.add(name);
        Map<TerminalNode, JTextField> labels = new LinkedHashMap<>();
        int inputs = 0, outputs = 0;
        for (CircuitGate gate : document.gates()) {
            TerminalNode terminal;
            if (gate.kind == CircuitGate.Kind.INPUT_TERMINAL_NODE) {
                terminal = (TerminalNode) gate.outputs[0];
                fields.add(new JLabel("Input " + (++inputs)));
            } else if (gate.kind == CircuitGate.Kind.OUTPUT_TERMINAL_NODE) {
                terminal = (TerminalNode) gate.inputs[0];
                fields.add(new JLabel("Output " + (++outputs)));
            } else continue;
            JTextField label = new JTextField(terminal.getName());
            fields.add(label);
            labels.put(terminal, label);
        }

        JScrollPane form = new JScrollPane(fields);
        form.setPreferredSize(new Dimension(450, Math.min(360, fields.getPreferredSize().height + 8)));
        Object[] message = {"Add the entire canvas to this session's palette.",
                "Unwired inputs start at 0. Switch states are temporary.", form};
        while (JOptionPane.showConfirmDialog(canvas, message, "Create Component",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            if (name.getText().isBlank() || labels.values().stream().anyMatch(f -> f.getText().isBlank())) {
                JOptionPane.showMessageDialog(canvas, "Enter a name for the component and each terminal.");
                continue;
            }
            try {
                CircuitDefinition definition = document.toDefinition(name.getText().strip(),
                        terminal -> labels.get(terminal).getText().strip());
                labels.forEach((terminal, field) -> terminal.setName(field.getText().strip()));
                palette.addSlot(definition.name(), GatePainter::drawCustom, () -> canvas.addCircuit(definition));
                status.setText(definition.name() + " added to the palette for this session.");
                canvas.repaint();
            } catch (IllegalArgumentException error) {
                JOptionPane.showMessageDialog(canvas, error.getMessage(), "Cannot create component",
                        JOptionPane.WARNING_MESSAGE);
            }
            return;
        }
    }

    private static GatePalette createPalette(
            CircuitCanvas canvas) {

        GatePalette palette = new GatePalette();

        palette.addSlot(
                "INPUT",
                CircuitEditor::drawInputTerminalIcon,
                () -> canvas.addGate(
                        CircuitGate.Kind.INPUT_TERMINAL_NODE
                )
        );

        palette.addSlot(
                "OUTPUT",
                CircuitEditor::drawOutputTerminalIcon,
                () -> canvas.addGate(
                        CircuitGate.Kind.OUTPUT_TERMINAL_NODE
                )
        );

        palette.addSlot(
                "NOT",
                GatePainter::drawNot,
                () -> canvas.addGate(
                        CircuitGate.Kind.NOT
                )
        );

        palette.addSlot(
                "AND",
                GatePainter::drawAnd,
                () -> canvas.addGate(
                        CircuitGate.Kind.AND
                )
        );

        palette.addSlot(
                "OR",
                GatePainter::drawOr,
                () -> canvas.addGate(
                        CircuitGate.Kind.OR
                )
        );

        palette.addSlot(
                "XOR",
                GatePainter::drawXor,
                () -> canvas.addGate(
                        CircuitGate.Kind.XOR
                )
        );

        palette.addSlot(
                "NAND",
                GatePainter::drawNand,
                () -> canvas.addGate(
                        CircuitGate.Kind.NAND
                )
        );

        palette.addSlot(
                "NOR",
                GatePainter::drawNor,
                () -> canvas.addGate(
                        CircuitGate.Kind.NOR
                )
        );

        palette.addSlot(
                "XNOR",
                GatePainter::drawXnor,
                () -> canvas.addGate(
                        CircuitGate.Kind.XNOR
                )
        );

        return palette;
    }

    // --------------------------------------------------
    // Toolbar
    // --------------------------------------------------

    private static JPanel createToolbar(
            CircuitCanvas canvas) {

        JPanel toolbar = new JPanel(
                new FlowLayout(FlowLayout.LEFT, 8, 9)
        );

        toolbar.setBackground(PANEL);

        JLabel title = new JLabel("EuclaseDLS");

        title.setFont(
                title.getFont().deriveFont(Font.BOLD, 16f)
        );

        title.setForeground(CircuitPainter.TEXT);
        title.setBorder(new EmptyBorder(0, 6, 0, 12));

        toolbar.add(title);

        toolbar.add(button(
                "Delete", canvas::deleteSelection
        ));

        toolbar.add(button(
                "Example", () -> canvas.reset(true)
        ));

        toolbar.add(button(
                "Clear", () -> canvas.reset(false)
        ));

        JLabel legend = new JLabel(
                "Green = 1   |   Gray = 0"
        );

        legend.setForeground(CircuitPainter.LOW);
        legend.setBorder(new EmptyBorder(0, 14, 0, 0));

        toolbar.add(legend);

        return toolbar;
    }

    // --------------------------------------------------
    // Status bar
    // --------------------------------------------------

    private static JLabel createStatusBar() {

        JLabel status = new JLabel("Ready");

        status.setForeground(CircuitPainter.TEXT);
        status.setBorder(new EmptyBorder(9, 14, 9, 14));
        status.setOpaque(true);
        status.setBackground(PANEL);

        return status;
    }

    // --------------------------------------------------
    // Terminal icon
    // --------------------------------------------------

    private static void drawInputTerminalIcon(
            Graphics2D g,
            Rectangle bounds,
            Color fill,
            Color outline) {

        int size = Math.min(
                bounds.width,
                bounds.height
        ) - 8;

        size = Math.max(1, size);

        int x = bounds.x + (bounds.width - size) / 2;
        int y = bounds.y + (bounds.height - size) / 2;

        g.setColor(fill);
        g.fillRoundRect(x, y, size, size, 6, 6);

        g.setColor(outline);
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(x, y, size, size, 6, 6);

        g.drawLine(
                x + size,
                y + size / 2,
                bounds.x + bounds.width,
                y + size / 2
        );

        g.setColor(CircuitPainter.TEXT);
        g.setFont(new Font(
                Font.MONOSPACED,
                Font.BOLD,
                22
        ));

        FontMetrics fm = g.getFontMetrics();

        g.drawString(
                "0",
                x + (size - fm.stringWidth("0")) / 2,
                y + (size + fm.getAscent() - fm.getDescent()) / 2
        );
    }

    private static void drawOutputTerminalIcon( Graphics2D g, Rectangle bounds, Color fill, Color outline) {

        int size = Math.min(bounds.width, bounds.height) - 8;
        size = Math.max(1, size);

        int x = bounds.x + (bounds.width - size) / 2;
        int y = bounds.y + (bounds.height - size) / 2;
        int centerY = y + size / 2;

        // Connection line on the left
        g.setColor(outline);
        g.setStroke(new BasicStroke(2f));
        g.drawLine(bounds.x, centerY, x, centerY);

        // Circular indicator
        g.setColor(fill);
        g.fillOval(x, y, size, size);

        g.setColor(outline);
        g.drawOval(x, y, size, size);

        // Centered value
        g.setColor(CircuitPainter.TEXT);
        g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 22));

        FontMetrics fm = g.getFontMetrics();

        g.drawString(
                "0",
                x + (size - fm.stringWidth("0")) / 2,
                y + (size + fm.getAscent() - fm.getDescent()) / 2
        );
    }

    // --------------------------------------------------
    // Standard button
    // --------------------------------------------------

    private static JButton button(
            String label, Runnable action) {

        JButton button = new JButton(label);

        button.setFocusable(false);
        button.setForeground(CircuitPainter.TEXT);
        button.setBackground(CircuitPainter.FILL);

        button.setBorder(
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(
                                new Color(66, 83, 104)
                        ),
                        new EmptyBorder(7, 12, 7, 12)
                )
        );

        button.addActionListener(e -> action.run());

        return button;
    }
}