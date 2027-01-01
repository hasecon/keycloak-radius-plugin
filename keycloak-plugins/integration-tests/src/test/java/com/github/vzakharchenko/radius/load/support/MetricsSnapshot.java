package com.github.vzakharchenko.radius.load.support;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The metrics endpoint of Keycloak at one moment, in the Prometheus text format: one sample a
 * line, {@code name{label="value",...} number}.
 */
public final class MetricsSnapshot {

    private final Map<String, Double> samples = new LinkedHashMap<>();

    private MetricsSnapshot() {
    }

    public static MetricsSnapshot parse(String text) {
        MetricsSnapshot snapshot = new MetricsSnapshot();
        for (String line : text.split("\n")) {
            int space = line.lastIndexOf(' ');
            if (line.isBlank() || line.charAt(0) == '#' || space < 0) {
                continue;
            }
            try {
                snapshot.samples.put(line.substring(0, space).trim(),
                        Double.parseDouble(line.substring(space + 1).trim()));
            } catch (NumberFormatException e) {
                // a line that is no sample; nothing of the plugin looks like that
            }
        }
        return snapshot;
    }

    /**
     * @param name   the name of the samples, for example keycloak_radius_responses_total
     * @param labels what the labels must contain, each as {@code name="value"}
     * @return the sum of the samples with that name and those labels; 0 if there is none
     */
    public double sum(String name, String... labels) {
        double total = 0;
        for (Map.Entry<String, Double> sample : samples.entrySet()) {
            if (matches(sample.getKey(), name, labels)) {
                total += sample.getValue();
            }
        }
        return total;
    }

    /** @return true if the endpoint has a sample with that name */
    public boolean has(String name) {
        return samples.keySet().stream().anyMatch(key -> matches(key, name));
    }

    private static boolean matches(String key, String name, String... labels) {
        int brace = key.indexOf('{');
        String keyName = brace < 0 ? key : key.substring(0, brace);
        if (!keyName.equals(name)) {
            return false;
        }
        for (String label : labels) {
            if (!key.contains(label)) {
                return false;
            }
        }
        return true;
    }
}
