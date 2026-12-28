package com.mongzera.euclasedls.sim;

import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.nodes.NodeStateChangeListener;
import com.mongzera.euclasedls.sim.nodes.NodeType;
import com.mongzera.euclasedls.sim.nodes.State;

import java.util.ArrayList;

/**
 *  This class allows multiple nodes to share a connection
 *  If one of the nodes is high, it sets all the connected nodes to high as well, similar to how wires work.
 */

public class NodeLink implements NodeStateChangeListener {
    private ArrayList<Node> nodes = new ArrayList<>();

    public ArrayList<Node> getNodes() {
        return nodes;
    }

    public void addNode(Node node) {
        if (nodes.contains(node)) return;

        nodes.add(node);
        // Registration already synchronizes an emitter. Receivers need an initial drive.
        node.addNodeStateListener(this);
        if (node.getType() == NodeType.RECEIVER) SimulationEngine.tick(this::resolve);
    }

    public void removeNode(Node node) {
        if (!nodes.remove(node)) return;

        node.removeNodeStateListener(this);
        if (node.getType() == NodeType.EMITTER) SimulationEngine.tick(this::resolve);
    }

    @Override
    public void onStateChange(NodeType type, byte state) {
        if (type != NodeType.EMITTER) return;

        resolve();
    }

    private void resolve() {
        byte resolvedState = State.OFF;

        // Resolve the signal using emitters only
        for (Node node : nodes) {
            if (node.getType() == NodeType.EMITTER &&
                    node.getState() == State.ON) {

                resolvedState = State.ON;
                break;
            }
        }

        // Propagate to all receivers
        for (Node node : nodes) {
            if (node.getType() == NodeType.RECEIVER) {
                node.setState(resolvedState);
            }
        }
    }
}
