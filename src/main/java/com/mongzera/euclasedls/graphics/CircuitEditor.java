package com.mongzera.euclasedls.graphics;

import com.formdev.flatlaf.FlatDarculaLaf;
import com.mongzera.euclasedls.sim.circuit.CircuitDefinition;
import com.mongzera.euclasedls.sim.circuit.TerminalNode;
import com.mongzera.euclasedls.sim.circuit.StandardCircuits;
import com.mongzera.euclasedls.persistence.CircuitJson;
import com.mongzera.euclasedls.persistence.ComponentLibrary;
import java.util.concurrent.ExecutionException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public final class CircuitEditor {

    private static final Path LIBRARY = Path.of(System.getProperty("user.home"), "EuclaseDLS", "components");

    static void installTheme() {
        FlatDarculaLaf.setup();
        UIManager.put("Button.arc", 10);
        UIManager.put("Component.arc", 8);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("ScrollBar.thumbArc", 12);
    }

    private CircuitEditor() {}

    public static void main(String[] args) {
        SwingUtilities.invokeLater(CircuitEditor::open);
    }

    public static void open() {

        installTheme();
        JFrame frame = new JFrame();
        Image logo = new ImageIcon(CircuitEditor.class.getResource("/EuclaseDLSLogo.png")).getImage();
        frame.setIconImages(java.util.stream.IntStream.of(16, 20, 24, 32, 40, 48, 64, 128, 256)
                .mapToObj(size -> logo.getScaledInstance(size, size, Image.SCALE_SMOOTH))
                .toList());

        // Status bar
        JLabel status = new JLabel("Ready");

        // Circuit
        CircuitDocument document = new CircuitDocument();

        CircuitCanvas canvas = new CircuitCanvas(
                document,
                status::setText
        );

        // Interface panels
        canvas.reset(true);
        ProjectMenu projects = new ProjectMenu(frame, canvas, status);
        JMenuBar menuBar = new JMenuBar();
        menuBar.add(projects);
        canvas.addEditorMenus(menuBar);
        frame.setJMenuBar(menuBar);
        GatePalette palette = createPalette(canvas);
        JPanel toolbar = createToolbar(canvas, projects, palette, document, status);

        // Layout
        frame.add(toolbar, BorderLayout.NORTH);
        frame.add(canvas, BorderLayout.CENTER);
        frame.add(palette, BorderLayout.EAST);
        frame.add(createStatusBar(status, canvas), BorderLayout.SOUTH);

        frame.setSize(1280, 730);
        frame.setMinimumSize(new Dimension(900, 480));
        frame.setLocationRelativeTo(null);


        palette.onRefresh(LIBRARY, () -> refreshLibrary(canvas, palette, status));
        frame.setVisible(true);
        refreshLibrary(canvas, palette, status);
    }

    // --------------------------------------------------
    // Component palette
    // --------------------------------------------------

    private static void refreshLibrary(CircuitCanvas canvas, GatePalette palette, JLabel status) {
        palette.setRefreshing(true);
        new SwingWorker<ComponentLibrary, Void>() {
            @Override protected ComponentLibrary doInBackground() throws IOException {
                return ComponentLibrary.scan(LIBRARY);
            }

            @Override protected void done() {
                palette.setRefreshing(false);
                try {
                    ComponentLibrary library = get();
                    palette.applyLibrary(LIBRARY, library, canvas);
                    String message = library.entries().size() + " components loaded from " + LIBRARY;
                    if (!library.errors().isEmpty()) {
                        message += " (skipped " + library.errors().size() + "). " + library.errors().get(0);
                    }
                    status.setText(message);
                } catch (ExecutionException error) {
                    status.setText("Cannot refresh library: " + error.getCause().getMessage());
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private static void createComponent(CircuitCanvas canvas, CircuitDocument document,
                                        GatePalette palette, JLabel status) {
        canvas.finishRename(true);
        JPanel fields = new JPanel(new GridLayout(0, 2, 8, 6));
        JTextField name = new JTextField(18);
        fields.add(new JLabel("Component name"));
        fields.add(name);
        Map<TerminalNode, JTextField> labels = new LinkedHashMap<>();
        int inputs = 0, outputs = 0;
        for (CircuitGate gate : document.gates()) {
            TerminalNode terminal;
            if (gate.isInputTerminal()) {
                terminal = (TerminalNode) gate.outputs[0];
                fields.add(new JLabel("Input " + (++inputs)));
            } else if (gate.kind == CircuitGate.Kind.OUTPUT_TERMINAL_NODE || gate.kind == CircuitGate.Kind.BUS_OUTPUT) {
                terminal = (TerminalNode) gate.inputs[0];
                fields.add(new JLabel("Output " + (++outputs)));
            } else continue;
            JTextField label = new JTextField(terminal.getName());
            fields.add(label);
            labels.put(terminal, label);
        }

        JScrollPane form = new JScrollPane(fields);
        form.setPreferredSize(new Dimension(450, Math.min(360, fields.getPreferredSize().height + 8)));
        JCheckBox save = new JCheckBox("Save a copy as JSON", true);
        Object[] message = {"Save in the default components folder to load automatically on startup.",
                "Unwired inputs start at 0. Switch states are temporary.", form, save};
        while (JOptionPane.showConfirmDialog(canvas, message, "Create Component",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            if (name.getText().isBlank() || labels.values().stream().anyMatch(f -> f.getText().isBlank())) {
                JOptionPane.showMessageDialog(canvas, "Enter a name for the component and each terminal.");
                continue;
            }
            try {
                CircuitDefinition definition = document.toDefinition(name.getText().strip(),
                        terminal -> labels.get(terminal).getText().strip());
                if (save.isSelected()) {
                    Path file = saveComponent(canvas, definition);
                    if (file == null) continue;
                    palette.registerFile(file, definition, canvas);
                } else {
                    palette.registerSession(definition, canvas);
                }
                labels.forEach((terminal, field) -> terminal.setName(field.getText().strip()));
                canvas.recordEdit();
                status.setText(definition.name() + (save.isSelected() ? " saved and added to the palette." : " added to the palette for this session."));
                canvas.repaint();
            } catch (IOException error) {
                JOptionPane.showMessageDialog(canvas, error.getMessage(), "Cannot save component",
                        JOptionPane.ERROR_MESSAGE);
                continue;
            } catch (IllegalArgumentException error) {
                JOptionPane.showMessageDialog(canvas, error.getMessage(), "Cannot create component",
                        JOptionPane.WARNING_MESSAGE);
            }
            return;
        }
    }

    private static JFileChooser componentChooser() {
        JFileChooser chooser = new JFileChooser(LIBRARY.toFile());
        chooser.setFileFilter(new FileNameExtensionFilter("EuclaseDLS component (*.json)", "json"));
        return chooser;
    }

    private static Path saveComponent(CircuitCanvas canvas, CircuitDefinition definition) throws IOException {
        JFileChooser chooser = componentChooser();
        chooser.setDialogTitle("Save Component");
        chooser.setSelectedFile(new java.io.File(chooser.getCurrentDirectory(), definition.name().replaceAll("[^a-zA-Z0-9 _-]", "_") + ".json"));
        if (chooser.showSaveDialog(canvas) != JFileChooser.APPROVE_OPTION) return null;
        Path file = chooser.getSelectedFile().toPath();
        if (!file.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".json")) {
            file = Path.of(file + ".json");
        }
        if (Files.exists(file) && JOptionPane.showConfirmDialog(canvas,
                "Replace " + file.getFileName() + "?", "Confirm overwrite",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return null;
        CircuitJson.save(file, definition);
        return file;
    }

    private static void loadComponent(CircuitCanvas canvas, GatePalette palette, JLabel status) {
        JFileChooser chooser = componentChooser();
        chooser.setDialogTitle("Load Component");
        if (chooser.showOpenDialog(canvas) != JFileChooser.APPROVE_OPTION) return;
        try {
            CircuitDefinition definition = CircuitJson.load(chooser.getSelectedFile().toPath());
            palette.registerFile(chooser.getSelectedFile().toPath(), definition, canvas);
            status.setText(definition.name() + " loaded. Select it in the palette to place it.");
        } catch (IOException error) {
            JOptionPane.showMessageDialog(canvas, error.getMessage(), "Cannot load component",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private static void busSlot(GatePalette palette, String label, String symbol,
                                java.util.function.IntConsumer place) {
        palette.addSlot(label, DevicePainter.sourceIcon(symbol, CircuitPainter.BUS), () -> {
            JSpinner width = new JSpinner(new SpinnerNumberModel(8, 2, 32, 1));
            while (JOptionPane.showConfirmDialog(palette, new Object[]{"Bit width (2-32)", width},
                    label, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
                try {
                    width.commitEdit();
                    place.accept((Integer) width.getValue());
                    break;
                } catch (java.text.ParseException invalid) {
                    JOptionPane.showMessageDialog(palette, "Enter a width from 2 to 32.");
                }
            }
        });
    }

    static GatePalette createPalette(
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
                "OSCILLATOR",
                DevicePainter.sourceIcon("CLK", CircuitPainter.ACCENT),
                () -> canvas.addGate(
                        CircuitGate.Kind.OSCILLATOR_TERMINAL_NODE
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

        palette.addSlot("DELAY", GatePainter::drawCustom, () -> canvas.addGate(CircuitGate.Kind.DELAY));
        palette.addSlot("BUFFER", GatePainter::drawBuffer, () -> canvas.addGate(CircuitGate.Kind.BUFFER));
        palette.addSlot("HIGH", DevicePainter.sourceIcon("1", CircuitPainter.HIGH),
                () -> canvas.addGate(CircuitGate.Kind.HIGH));
        palette.addSlot("LOW", DevicePainter.sourceIcon("0", CircuitPainter.LOW),
                () -> canvas.addGate(CircuitGate.Kind.LOW));
        palette.addSlot("Push Button", DevicePainter.sourceIcon("PUSH", CircuitPainter.ACCENT),
                () -> canvas.addGate(CircuitGate.Kind.BUTTON));
        palette.addSlot("LED", DevicePainter::ledIcon, () -> canvas.addGate(CircuitGate.Kind.LED));
        palette.addSlot("7-Segment", DevicePainter::displayIcon,
                () -> canvas.addGate(CircuitGate.Kind.SEVEN_SEGMENT));
        busSlot(palette, "Bus Input", "IN", bits -> canvas.addBus(CircuitGate.Kind.BUS_INPUT, bits));
        busSlot(palette, "Bus Output", "OUT", bits -> canvas.addBus(CircuitGate.Kind.BUS_OUTPUT, bits));
        busSlot(palette, "Splitter", "1:N", bits -> canvas.addAdapter(bits, true));
        busSlot(palette, "Combiner", "N:1", bits -> canvas.addAdapter(bits, false));
        busSlot(palette, "Binary", "101", bits -> canvas.addBus(CircuitGate.Kind.BINARY, bits));
        busSlot(palette, "Decimal", "123", bits -> canvas.addBus(CircuitGate.Kind.DECIMAL, bits));
        busSlot(palette, "Hexadecimal", "0xF", bits -> canvas.addBus(CircuitGate.Kind.HEX, bits));
        for (CircuitDefinition definition : StandardCircuits.ALL) {
            palette.addSlot(definition.name(), GatePainter::drawCustom, () -> canvas.addCircuit(definition));
        }
        return palette;
    }

    // --------------------------------------------------
    // Toolbar
    // --------------------------------------------------

    private static JPanel createToolbar(CircuitCanvas canvas, ProjectMenu projects, GatePalette palette,
                                        CircuitDocument document, JLabel status) {
        JPanel toolbar = new JPanel();
        toolbar.setLayout(new BoxLayout(toolbar, BoxLayout.X_AXIS));
        toolbar.setBorder(new EmptyBorder(8, 12, 8, 12));
        JLabel title = new JLabel("EuclaseDLS");
        title.putClientProperty("FlatLaf.styleClass", "h3");
        toolbar.add(title);
        toolbar.add(Box.createHorizontalStrut(20));
        JButton examples = new JButton("Examples  \u25be");
        examples.setMargin(new Insets(5, 12, 5, 12));
        JPopupMenu menu = new JPopupMenu();
        for (var example : CircuitExamples.ALL) {
            JMenuItem item = new JMenuItem(example.name());
            item.addActionListener(event -> projects.showExample(example));
            menu.add(item);
        }
        examples.addActionListener(event -> menu.show(examples, 0, examples.getHeight()));
        toolbar.add(examples);
        toolbar.add(Box.createHorizontalStrut(6));
        toolbar.add(button("Clear", () -> projects.reset(false)));
        toolbar.add(Box.createHorizontalStrut(6));
        toolbar.add(button("Delete", canvas::deleteSelection));
        toolbar.add(Box.createHorizontalGlue());
        toolbar.add(button("Load Component", () -> loadComponent(canvas, palette, status)));
        toolbar.add(Box.createHorizontalStrut(8));
        JButton create = button("Create Component", () -> createComponent(canvas, document, palette, status));
        create.putClientProperty("FlatLaf.style", "background: #365D91; foreground: #FFFFFF");
        toolbar.add(create);
        return toolbar;
    }

    private static JPanel createStatusBar(JLabel status, CircuitCanvas canvas) {
        JPanel bar = new JPanel(new BorderLayout(16, 0));
        bar.setBorder(new EmptyBorder(5, 14, 5, 12));
        bar.add(status, BorderLayout.CENTER);
        status.addPropertyChangeListener("text", event -> status.setToolTipText(status.getText()));

        JPanel signals = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        JLabel warning = new JLabel("Unstable signal");
        warning.setForeground(CircuitPainter.UNSTABLE);
        warning.setToolTipText("Possible oscillation. Orange marks signals that exceeded the change limit.");
        warning.setVisible(Boolean.TRUE.equals(canvas.getClientProperty("unstable")));
        canvas.addPropertyChangeListener("unstable", e -> warning.setVisible(Boolean.TRUE.equals(e.getNewValue())));
        signals.add(warning);
        JLabel high = new JLabel("\u25cf  1  High");
        high.setForeground(CircuitPainter.HIGH);
        signals.add(high);
        signals.add(new JLabel("\u25cf  0  Low"));
        JButton zoom = button("100%", canvas::resetView);
        zoom.putClientProperty("JButton.buttonType", "toolBarButton");
        zoom.setToolTipText("Reset view (Home)");
        canvas.addPropertyChangeListener("zoom", event ->
                zoom.setText(canvas.getZoom() < 0.01 ? "<1%" : Math.round(canvas.getZoom() * 100) + "%"));
        signals.add(zoom);
        bar.add(signals, BorderLayout.EAST);
        return bar;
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

        button.setMargin(new Insets(5, 12, 5, 12));
        button.addActionListener(e -> action.run());

        return button;
    }
}
