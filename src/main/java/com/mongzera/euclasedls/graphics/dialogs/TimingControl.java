package com.mongzera.euclasedls.graphics.dialogs;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;

/** Edits a local duration until the enclosing dialog is confirmed. */
final class TimingControl extends JPanel {
    final JSlider slider;
    final JTextField input = new JTextField(6);
    final JButton minus = new JButton("-");
    final JButton plus = new JButton("+");
    private boolean syncing;

    TimingControl(String title, int initial, int maximum) {
        super(new BorderLayout(8, 8));
        setBorder(BorderFactory.createTitledBorder(title));
        slider = new JSlider(1, maximum, initial);
        slider.setPreferredSize(new Dimension(320, slider.getPreferredSize().height));
        slider.getAccessibleContext().setAccessibleName(title);
        input.getAccessibleContext().setAccessibleName(title + " in milliseconds");
        input.setHorizontalAlignment(JTextField.CENTER);
        minus.setToolTipText("Decrease by 1 ms");
        plus.setToolTipText("Increase by 1 ms");
        minus.addActionListener(e -> slider.setValue(value() - 1));
        plus.addActionListener(e -> slider.setValue(value() + 1));

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
        controls.add(minus);
        controls.add(input);
        controls.add(plus);
        controls.add(new JLabel("ms"));
        add(controls, BorderLayout.NORTH);
        add(new JLabel("1 ms"), BorderLayout.WEST);
        add(slider, BorderLayout.CENTER);
        add(new JLabel(maximum + " ms"), BorderLayout.EAST);

        input.setText(Integer.toString(initial));
        slider.addChangeListener(e -> {
            if (syncing) return;
            syncing = true;
            input.setText(Integer.toString(value()));
            syncing = false;
            updateButtons();
        });
        input.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { readInput(); }
            public void removeUpdate(DocumentEvent e) { readInput(); }
            public void changedUpdate(DocumentEvent e) { readInput(); }
        });
        updateButtons();
    }

    int value() { return slider.getValue(); }

    boolean validInput() {
        int number = parse();
        return number >= 1 && number <= slider.getMaximum();
    }

    private int parse() {
        try {
            return Integer.parseInt(input.getText().strip());
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }

    private void readInput() {
        if (syncing) return;
        if (validInput()) {
            syncing = true;
            slider.setValue(parse());
            syncing = false;
        }
        updateButtons();
    }

    private void updateButtons() {
        boolean valid = validInput();
        minus.setEnabled(valid && value() > 1);
        plus.setEnabled(valid && value() < slider.getMaximum());
        input.putClientProperty("JComponent.outline", valid ? null : "error");
    }
}
