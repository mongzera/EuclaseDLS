package com.mongzera.euclasedls.util;

public class MathUtil {
    public static int clamp(int n, int min, int max){
        if(n < min) return min;
        else if(n > max) return max;
        return n;
    }

    public static byte clamp(byte n, byte min, byte max){
        if(n < min) return min;
        else if(n > max) return max;
        return n;
    }

    public static float clamp(float n, float min, float max){
        if(n < min) return min;
        else if(n > max) return max;
        return n;
    }
}
