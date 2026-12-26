package com.mongzera.euclasedls.sim.nodes;

public class State {
    public static final byte ON = 1;
    public static final byte OFF = 0;
    public static byte toggle(byte state){
        return (state == State.ON ? State.OFF : State.ON);
    }
}
