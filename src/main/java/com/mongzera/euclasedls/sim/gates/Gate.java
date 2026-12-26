package com.mongzera.euclasedls.sim.gates;

import com.mongzera.euclasedls.sim.nodes.InputNode;
import com.mongzera.euclasedls.sim.nodes.Node;
import com.mongzera.euclasedls.sim.nodes.NodeStateChangeListener;
import com.mongzera.euclasedls.sim.nodes.OutputNode;

public abstract class Gate implements NodeStateChangeListener {

    protected InputNode[] inputNodes;
    protected OutputNode[] outputNodes;

    public Gate(int nInputNode, int nOutputNode){
        this(nInputNode, nOutputNode, true);
    }

    // Registration immediately invokes onStateChange. Composite gates defer it
    // until their internal terminals are ready.
    protected Gate(int nInputNode, int nOutputNode, boolean listenImmediately) {
        this.inputNodes = new InputNode[nInputNode];
        this.outputNodes = new OutputNode[nOutputNode];

        // initialize output nodes
        for(int i = 0; i < nOutputNode; i++){
            this.outputNodes[i] = new OutputNode();
        }

        // initialize input nodes
        for(int i = 0; i < nInputNode; i++){
            this.inputNodes[i] = new InputNode();

        }

        if (listenImmediately) listenToInputs();
    }

    protected final void listenToInputs() {
        for (InputNode input : inputNodes) input.addNodeStateListener(this);
    }

    public Node[] getInputNodes() { return inputNodes; }

    public int getInputNodeCount(){
        return inputNodes.length;
    }

    public int getOutputNodeCount(){
        return outputNodes.length;
    }

    public Node getInputNode(int index){
        if(index < 0 || index >= getInputNodeCount()) throw new ArrayIndexOutOfBoundsException();
        return inputNodes[index];
    }

    public Node getOutputNode(int index){
        if(index < 0 || index >= getOutputNodeCount()) throw new ArrayIndexOutOfBoundsException();
        return outputNodes[index];
    }

}
