package com.mongzera.euclasedls.graphics;

/** A visual branch of a simulation net. */
final class CircuitWire {
    final CircuitGate source;
    final CircuitGate target;
    final int output, input;

    CircuitWire(CircuitGate source, int output, CircuitGate target, int input) {
        this.source = source;
        this.output = output;
        this.target = target;
        this.input = input;
    }
}
