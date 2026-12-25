package com.mongzera.euclasedls.graphics;

/** A visual branch of a simulation net. */
final class CircuitWire {
    final CircuitGate source;
    final CircuitGate target;
    final int input;

    CircuitWire(CircuitGate source, CircuitGate target, int input) {
        this.source = source;
        this.target = target;
        this.input = input;
    }
}
