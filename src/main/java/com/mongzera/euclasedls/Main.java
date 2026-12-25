package com.mongzera.euclasedls;

import com.mongzera.euclasedls.graphics.CircuitEditor;
import com.mongzera.euclasedls.sim.NodeLink;
import com.mongzera.euclasedls.sim.gates.AndGate;
import com.mongzera.euclasedls.sim.gates.OrGate;
import com.mongzera.euclasedls.sim.nodes.State;

import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(CircuitEditor::open);
    }
}