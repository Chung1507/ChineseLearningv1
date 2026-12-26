package com.chineselearning.grading;

import tools.jackson.databind.JsonNode;

public final class Handwriting {
    private static final int SAMPLES = 16;
    private static final double MAX_MEAN_ERROR = 0.12;
    private static final double MAX_ENDPOINT_ERROR = 0.19;

    private Handwriting() {}

    public static boolean valid(JsonNode strokes) {
        if (!strokes.isArray() || strokes.size() > 32) return false;
        for (var stroke : strokes) {
            if (!stroke.isArray() || stroke.isEmpty() || stroke.size() > 256) return false;
            for (var point : stroke) {
                if (!point.isArray() || point.size() != 2) return false;
                for (var dimension : point) {
                    if (!dimension.isNumber() || !Double.isFinite(dimension.asDouble())
                            || dimension.asDouble() < 0 || dimension.asDouble() > 1) return false;
                }
            }
        }
        return true;
    }

    static boolean matches(JsonNode expected, JsonNode actual) {
        if (!valid(actual) || expected.size() != actual.size()) return false;
        for (int i = 0; i < expected.size(); i++) {
            var target = sample(expected.get(i));
            var drawing = sample(actual.get(i));
            double error = 0;
            for (int j = 0; j < SAMPLES; j++) {
                double distance = distance(target[j], drawing[j]);
                if ((j == 0 || j == SAMPLES - 1) && distance > MAX_ENDPOINT_ERROR) return false;
                error += distance;
            }
            if (error / SAMPLES > MAX_MEAN_ERROR) return false;
        }
        return true;
    }

    private static double[][] sample(JsonNode stroke) {
        int count = stroke.size();
        double[][] points = new double[count][2];
        double[] lengths = new double[count];
        for (int i = 0; i < count; i++) {
            points[i][0] = stroke.get(i).get(0).asDouble();
            points[i][1] = stroke.get(i).get(1).asDouble();
            if (i > 0) lengths[i] = lengths[i - 1] + distance(points[i], points[i - 1]);
        }
        double[][] samples = new double[SAMPLES][2];
        int index = 1;
        for (int i = 0; i < SAMPLES; i++) {
            double length = lengths[count - 1] * i / (SAMPLES - 1);
            while (index < count && lengths[index] <= length) index++;
            if (index == count) {
                samples[i] = points[count - 1];
            } else {
                double ratio = (length - lengths[index - 1]) / (lengths[index] - lengths[index - 1]);
                for (int axis = 0; axis < 2; axis++) {
                    samples[i][axis] = points[index - 1][axis] + ratio * (points[index][axis] - points[index - 1][axis]);
                }
            }
        }
        return samples;
    }

    private static double distance(double[] first, double[] second) {
        return Math.hypot(first[0] - second[0], first[1] - second[1]);
    }
}
