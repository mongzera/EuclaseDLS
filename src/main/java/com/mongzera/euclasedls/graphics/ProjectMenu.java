package com.mongzera.euclasedls.graphics;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** File actions share the same save checkpoint and cancellation behavior. */
final class ProjectMenu extends JMenu {
    private final JFrame frame;
    private final CircuitCanvas canvas;
    private final JLabel status;
    private Path file;
    private CircuitProject checkpoint;

    ProjectMenu(JFrame frame, CircuitCanvas canvas, JLabel status) {
        super("File");
        this.frame = frame;
        this.canvas = canvas;
        this.status = status;
        checkpoint = canvas.snapshot();
        item("New Project", "ctrl N", () -> reset(false));
        item("Open Project...", "ctrl O", this::open);
        addSeparator();
        item("Save Project", "ctrl S", () -> save(false));
        item("Save Project As...", "ctrl shift S", () -> save(true));
        addSeparator();
        item("Close", "ctrl W", this::close);
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) { close(); }
        });
        updateTitle();
    }

    private void item(String label, String shortcut, Runnable action) {
        JMenuItem item = new JMenuItem(label);
        item.setAccelerator(KeyStroke.getKeyStroke(shortcut));
        item.addActionListener(event -> action.run());
        add(item);
    }

    private void updateTitle() {
        frame.setTitle("EuclaseDLS — " + (file == null ? "Untitled" : file.getFileName()));
    }

    private boolean mayReplace() {
        if (checkpoint.equals(canvas.snapshot())) return true;
        int choice = JOptionPane.showOptionDialog(frame, "Save changes to the current project?",
                "Unsaved changes", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                null, new String[]{"Save", "Discard", "Cancel"}, "Save");
        return choice == 1 || (choice == 0 && save(false));
    }

    private void close() {
        if (mayReplace()) frame.dispose();
    }

    void showExample(CircuitExamples.Example example) {
        if (!mayReplace()) return;
        canvas.openProject(example.project(canvas.getWidth(), canvas.getHeight()));
        file = null;
        checkpoint = canvas.snapshot();
        updateTitle();
        status.setText(example.name() + " loaded.");
    }

    void reset(boolean example) {
        if (!mayReplace()) return;
        canvas.reset(example);
        file = null;
        checkpoint = canvas.snapshot();
        updateTitle();
    }

    private JFileChooser chooser() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("EuclaseDLS projects (*.euclase)", "euclase"));
        if (file != null) chooser.setCurrentDirectory(file.toAbsolutePath().getParent().toFile());
        return chooser;
    }

    private void open() {
        JFileChooser chooser = chooser();
        if (chooser.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION || !mayReplace()) return;
        Path selected = chooser.getSelectedFile().toPath();
        try {
            canvas.openProject(CircuitProject.read(selected));
            file = selected;
            checkpoint = canvas.snapshot();
            updateTitle();
            status.setText("Opened " + file);
        } catch (IOException | RuntimeException error) {
            JOptionPane.showMessageDialog(frame, error.getMessage(), "Cannot open project", JOptionPane.ERROR_MESSAGE);
        }
    }

    private boolean save(boolean saveAs) {
        CircuitProject project = canvas.snapshot();
        Path destination = file;
        if (saveAs || destination == null) {
            JFileChooser chooser = chooser();
            if (file != null) chooser.setSelectedFile(file.toFile());
            if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return false;
            destination = chooser.getSelectedFile().toPath();
            if (!destination.toString().toLowerCase(Locale.ROOT).endsWith(".euclase")) {
                destination = Path.of(destination + ".euclase");
            }
            if (Files.exists(destination) && JOptionPane.showConfirmDialog(frame,
                    "Replace " + destination.getFileName() + "?", "Confirm overwrite",
                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return false;
        }
        try {
            project.save(destination);
            file = destination;
            checkpoint = project;
            updateTitle();
            status.setText("Saved " + file);
            return true;
        } catch (IOException | RuntimeException error) {
            JOptionPane.showMessageDialog(frame, error.getMessage(), "Cannot save project", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }
}
