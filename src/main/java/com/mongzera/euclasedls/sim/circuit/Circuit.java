package com.mongzera.euclasedls.sim.circuit;

import com.mongzera.euclasedls.sim.NodeLink;
import com.mongzera.euclasedls.sim.gates.Gate;
import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.nodes.NodeType;

import java.util.*;

/** A live combinational gate. Terminal indices match the external pin indices. */
public final class Circuit extends Gate {
    private final InputTerminalNode[] inputs;
    private final OutputTerminalNode[] outputs;
    private final Set<Gate> gates = new HashSet<>();
    private final Map<Node, Gate> owners = new IdentityHashMap<>();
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
        for (Node input : gate.getInputNodes()) owners.put(input, gate);
        for (int i = 0; i < gate.getOutputNodeCount(); i++) {
            owners.put(gate.getOutputNode(i), gate);
        }
        return gate;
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
                !(owners.containsKey(source) || Arrays.asList(inputs).contains(source)) ||
                !(owners.containsKey(target) || Arrays.asList(outputs).contains(target))) {
            throw new IllegalArgumentException("Invalid circuit endpoints");
        }
        if (driven.contains(target)) throw new IllegalArgumentException("Input already connected");
        if (reaches(owners.get(target), owners.get(source), new HashSet<>())) {
            throw new IllegalArgumentException("Feedback loop");
        }
        NodeLink net = nets.computeIfAbsent(source, node -> {
            NodeLink link = new NodeLink();
            link.addNode(node);
            return link;
        });
        driven.add(target);
        net.addNode(target);
    }

    private boolean reaches(Gate from, Gate to, Set<Gate> visited) {
        if (from == null || to == null || !visited.add(from)) return false;
        if (from == to) return true;
        for (int i = 0; i < from.getOutputNodeCount(); i++) {
            NodeLink net = nets.get(from.getOutputNode(i));
            if (net == null) continue;
            for (Node node : net.getNodes()) {
                if (node.getType() == NodeType.RECEIVER && reaches(owners.get(node), to, visited)) {
                    return true;
                }
            }
        }
        return false;
    }

}
