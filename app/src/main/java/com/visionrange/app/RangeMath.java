package com.visionrange.app;

import java.util.Arrays;

/** Median and robust spread for a small window of range measurements (metres). */
final class RangeMath {
    static float median(float[] values) {
        if (values.length == 0) return Float.NaN;
        float[] a = values.clone(); Arrays.sort(a);
        int n = a.length;
        return n % 2 == 1 ? a[n/2] : (a[n/2-1]+a[n/2])/2;
    }
    static float mad(float[] values) {
        float m = median(values); float[] deviations = new float[values.length];
        for(int i=0;i<values.length;i++) deviations[i]=Math.abs(values[i]-m);
        return median(deviations);
    }
}
