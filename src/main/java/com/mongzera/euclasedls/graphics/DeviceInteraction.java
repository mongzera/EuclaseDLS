package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.graphics.dialogs.DeviceDialogs;
import com.mongzera.euclasedls.sim.circuit.Bus;
import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.nodes.OscillatorNode;

import java.awt.Point;
import java.util.function.Consumer;

/** Device actions only. Selection, wiring and drag gestures stay with the controller. */
final class DeviceInteraction {
    private final CircuitCanvas canvas;
    private final Consumer<String> status;
    private CircuitGate pressedButton;

    DeviceInteraction(CircuitCanvas canvas, Consumer<String> status) {
        this.canvas = canvas;
        this.status = status;
    }

    boolean configure(CircuitGate gate, Point point) {
        if (gate.terminal() instanceof OscillatorNode clock) {
            if (DeviceDialogs.editClock(canvas, clock)) {
                canvas.recordEdit();
                status.accept("Clock set to " + clock.highMillis() + " ms HIGH, " + clock.lowMillis() + " ms LOW.");
            }
            return true;
        }
        if (!gate.onDelayBody(point)) return false;
        int initial = gate.delayMillis();
        int chosen = DeviceDialogs.editDelay(canvas, initial);
        if (chosen != initial) {
            gate.restoreDelay(chosen);
            canvas.recordEdit();
            status.accept("Delay set to " + chosen + " ms.");
        }
        return true;
    }

    static String tooltip(CircuitGate gate, Point point) {
        if (gate.onDelayBody(point)) return "Right-click to set delay in milliseconds";
        if (gate.terminal() instanceof OscillatorNode clock && gate.bounds().contains(point)) {
            return "HIGH " + clock.highMillis() + " ms, LOW " + clock.lowMillis() + " ms. Right-click to edit timing.";
        }
        return null;
    }

    boolean press(CircuitGate gate, Point point) {
        if (!gate.onInputControl(point)) return false;
        if (gate.bits > 0) {
            editWord(gate.outputs, 0, gate.bits);
        } else if (gate.outputs[0] instanceof OscillatorNode clock) {
            clock.setRunning(!clock.isRunning());
            status.accept(clock.isRunning() ? "Clock running with a " + (clock.highMillis() + clock.lowMillis())
                    + " ms cycle." : "Clock paused at LOW.");
        } else if (gate.kind == CircuitGate.Kind.BUTTON) {
            pressedButton = gate;
            gate.outputs[0].setStateOn();
            status.accept("Button pressed.");
        } else {
            gate.outputs[0].toggle();
            status.accept("Input toggled.");
        }
        return true;
    }

    void editWord(Node[] nodes, int start, int width) {
        if (DeviceDialogs.editWord(canvas, nodes, start, width))
            status.accept("Bus value: " + Bus.read(nodes, start, width));
    }

    void releaseButton() {
        if (pressedButton == null) return;
        pressedButton.outputs[0].setStateOff();
        pressedButton = null;
        canvas.updateStability();
        status.accept("Button released.");
        canvas.repaint();
    }

}
