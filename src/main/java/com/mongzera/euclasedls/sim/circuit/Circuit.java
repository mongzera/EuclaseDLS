package com.mongzera.euclasedls.sim.circuit;

import com.mongzera.euclasedls.sim.NodeLink;
import com.mongzera.euclasedls.sim.gates.Gate;
import com.mongzera.euclasedls.sim.gates.DelayGate;
import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.nodes.NodeType;

import java.util.*;

/** A live composite gate. Terminal indices match the external pin indices. */
public final class Circuit extends Gate {
    private final InputTerminalNode[] inputs;
    private final OutputTerminalNode[] outputs;
    private final Set<Gate> gates = new HashSet<>();
    private final Set<Node> internalPins = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<Node, NodeLink> nets = new IdentityHashMap<>();
    private final Set<Node> driven = new HashSet<>();

    public Circuit() {
        this(0, 0);
    }

    public Circuit(int inputCount, int outputCount) {
        super(inputCount, outputCount, false);
        inputs = new InputTerminalNode[inputCount];
        outputs = new OutputTerminalNode[outputCount];
        for (int i = 0; i < inputCount; i++) {
            inputs[i] = new InputTerminalNode();
        }
        for (int i = 0; i < outputCount; i++) {
            outputs[i] = new OutputTerminalNode();
            Node external = getOutputNode(i);
            outputs[i].addNodeStateListener((type, state) -> external.setState(state));
        }
        listenToInputs();
    }

    @Override
    public void onStateChange(NodeType type, byte state) {
        for (int i = 0; i < inputs.length; i++) {
            inputs[i].setState(inputNodes[i].getState());
        }
    }

    public InputTerminalNode getInputTerminal(int index) {
        return inputs[index];
    }

    public OutputTerminalNode getOutputTerminal(int index) {
        return outputs[index];
    }

    /** Supply a fresh gate instance for each placement. */
    public <T extends Gate> T addGate(T gate) {
        Objects.requireNonNull(gate);
        if (gate instanceof Circuit child && child.contains(this)) {
            throw new IllegalArgumentException("Recursive circuit");
        }
        if (!gates.add(gate)) throw new IllegalArgumentException("Duplicate gate");
        for (Node input : gate.getInputNodes()) internalPins.add(input);
        for (int i = 0; i < gate.getOutputNodeCount(); i++) {
            internalPins.add(gate.getOutputNode(i));
        }
        return gate;
    }

    public void collectDelays(List<DelayGate> delays) {
        for (Gate gate : gates) {
            if (gate instanceof DelayGate delay) delays.add(delay);
            if (gate instanceof Circuit child) child.collectDelays(delays);
        }
    }

    private boolean contains(Circuit circuit) {
        if (this == circuit) return true;
        for (Gate gate : gates) {
            if (gate instanceof Circuit child && child.contains(circuit)) return true;
        }
        return false;
    }

    /** Connect one internal emitter to a receiver, allowing fan-out. */
    public void connect(Node source, Node target) {
        if (source.getType() != NodeType.EMITTER || target.getType() != NodeType.RECEIVER ||
                !(internalPins.contains(source) || Arrays.asList(inputs).contains(source)) ||
                !(internalPins.contains(target) || Arrays.asList(outputs).contains(target))) {
            throw new IllegalArgumentException("Invalid circuit endpoints");
        }
        if (driven.contains(target)) throw new IllegalArgumentException("Input already connected");
        NodeLink net = nets.computeIfAbsent(source, node -> {
            NodeLink link = new NodeLink();
            link.addNode(node);
            return link;
        });
        driven.add(target);
        net.addNode(target);
    }

    /** Includes feedback wholly inside nested instances. */
    public boolean isUnstable() {
        for (Node node : internalPins) if (node.isUnstable()) return true;
        for (Node node : inputs) if (node.isUnstable()) return true;
        for (Node node : outputs) if (node.isUnstable()) return true;
        for (Gate gate : gates) {
            if (gate instanceof Circuit child && child.isUnstable()) return true;
        }
        return false;
    }
}
