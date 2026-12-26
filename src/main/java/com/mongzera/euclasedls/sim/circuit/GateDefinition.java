package com.mongzera.euclasedls.sim.circuit;

import com.mongzera.euclasedls.sim.gates.*;

import java.util.function.Supplier;

/** Each placement gets a fresh gate, including all nested state. */
public sealed interface GateDefinition permits GateDefinition.Basic, CircuitDefinition {
    Gate instantiate();

    enum Basic implements GateDefinition {
        AND(AndGate::new), OR(OrGate::new), XOR(XorGate::new),
        NAND(NandGate::new), NOR(NorGate::new), XNOR(XnorGate::new), NOT(NotGate::new),
        BUFFER(BufferGate::new), HIGH(() -> new ConstantGate(true)), LOW(() -> new ConstantGate(false));

        private final Supplier<Gate> factory;

        Basic(Supplier<Gate> factory) {
            this.factory = factory;
        }

        @Override
        public Gate instantiate() {
            return factory.get();
        }
    }
}
