package com.mongzera.euclasedls.sim.nodes;

import java.util.ArrayList;

public abstract class Node {
    private final NodeType type;
    private final ArrayList<NodeStateChangeListener> nodeStateChangeListeners = new ArrayList<>();
    protected byte state = 0;

    public Node(NodeType type){
        this.type = type;
    }

    public void toggle(){
        this.setState(State.toggle(state));
    }

    public void setStateOn(){
        this.setState(State.ON);
    }

    public void setStateOff(){
        this.setState(State.OFF);
    }

    public void setState(byte state){

        // ignore if previous state is the same for the new state
        if(this.state == state) return;

        // normalize state
        this.state = (byte) (state == 0 ? 0 : 1);

        if(!nodeStateChangeListeners.isEmpty()){
            for(NodeStateChangeListener listener : nodeStateChangeListeners){
                listener.onStateChange(type, state);
            }
        }
    }

    public NodeType getType(){
        return type;
    }

    public byte getState(){
        return  (state != 0 ? (byte)1 : (byte)0);
    }

    public void addNodeStateListener(NodeStateChangeListener nodeStateChangeListener){

        // check if a listener is already added before adding
        if(this.nodeStateChangeListeners.contains(nodeStateChangeListener)) return;

        this.nodeStateChangeListeners.add(nodeStateChangeListener);

        // invoke the state change once on add, so that it syncs with the current state
        nodeStateChangeListener.onStateChange(type, state);
    }

    public void removeNodeStateListener(NodeStateChangeListener nodeStateChangeListener){
        nodeStateChangeListeners.remove(nodeStateChangeListener);
    }


}

