package com.mongzera.euclasedls.sim.nodes;

import com.mongzera.euclasedls.sim.SimulationEngine;
import java.util.ArrayList;

public abstract class Node {
    private final NodeType type;
    private final ArrayList<NodeStateChangeListener> nodeStateChangeListeners = new ArrayList<>();
    protected byte state = 0;
    private Object lastTick;
    private int changes;
    private boolean unstable;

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

    public void setState(byte value) {
        byte normalized = value == 0 ? State.OFF : State.ON;
        if (state == normalized && !unstable) return;
        SimulationEngine.tick(() -> apply(normalized));
    }

    private void apply(byte next) {
        Object tick = SimulationEngine.tickToken();
        if (tick != lastTick) {
            lastTick = tick;
            changes = 0;
            unstable = false;
        }
        if (unstable || state == next) return;
        if (changes == SimulationEngine.MAX_CHANGES_PER_NODE) {
            unstable = true;
            SimulationEngine.reportSuspension();
            return;
        }
        changes++;
        state = next;
        for (NodeStateChangeListener listener : nodeStateChangeListeners) {
            SimulationEngine.schedule(() -> listener.onStateChange(type, next));
        }
    }

    /** Stays visible until the next attempt to drive this node in a later tick. */
    public boolean isUnstable() {
        return unstable;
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
        byte initial = state;
        SimulationEngine.schedule(() -> nodeStateChangeListener.onStateChange(type, initial));
    }

    public void removeNodeStateListener(NodeStateChangeListener nodeStateChangeListener){
        nodeStateChangeListeners.remove(nodeStateChangeListener);
    }


}

