package com.mongzera.euclasedls.graphics;

import com.mongzera.euclasedls.sim.circuit.Bus;
import com.mongzera.euclasedls.sim.gates.DelayGate;
import com.mongzera.euclasedls.sim.nodes.OscillatorNode;

/** Immutable device settings. Transient signals and queued edges stay on live devices. */
sealed interface ComponentConfig {
    enum None implements ComponentConfig { INSTANCE }
    record Switch(byte switchState) implements ComponentConfig {
        public Switch { binary(switchState); }
    }
    record Oscillator(byte switchState, int highMillis, int lowMillis) implements ComponentConfig {
        public Oscillator {
            binary(switchState);
            OscillatorNode.validateTiming(highMillis, lowMillis);
        }
    }
    record Delay(int delayMillis) implements ComponentConfig {
        public Delay { DelayGate.validate(delayMillis); }
    }
    record BusPort(int bits, long word) implements ComponentConfig {
        public BusPort { Bus.checkWidth(bits); }
    }

    static byte binary(Byte value) {
        if (value == null || (value != 0 && value != 1)) throw new IllegalArgumentException("Invalid signal");
        return value;
    }

    static ComponentConfig capture(CircuitGate gate) {
        return switch (gate.kind) {
            case INPUT_TERMINAL_NODE -> new Switch(gate.switchState());
            case OSCILLATOR_TERMINAL_NODE -> new Oscillator(gate.switchState(), gate.highMillis(), gate.lowMillis());
            case DELAY -> new Delay(gate.delayMillis());
            case BUS_INPUT -> new BusPort(gate.bits, Bus.read(gate.outputs, 0, gate.bits));
            case BUS_OUTPUT, BINARY, DECIMAL, HEX -> new BusPort(gate.bits, 0);
            default -> None.INSTANCE;
        };
    }

    default int bits() { return 0; }

    default void apply(CircuitGate gate) {
        switch (this) {
            case Switch input -> gate.restoreSwitch(input.switchState());
            case Oscillator clock -> {
                gate.restoreTiming(clock.highMillis(), clock.lowMillis());
                gate.restoreSwitch(clock.switchState());
            }
            case Delay delay -> gate.restoreDelay(delay.delayMillis());
            case BusPort port -> {
                if (gate.kind == CircuitGate.Kind.BUS_INPUT) Bus.write(gate.outputs, 0, port.bits(), port.word());
            }
            case None ignored -> {}
        }
    }
}
