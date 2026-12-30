package dev.tigykalash.createorbital.vehicle;

import java.util.Objects;

/**
 * Minecraft-style namespaced identifier kept independent from game classes
 * so blueprint validation can run in plain JVM unit tests.
 */
public record ComponentId(String namespace, String path) {
    public ComponentId {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(path, "path");

        if (!namespace.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("Invalid component namespace: " + namespace);
        }
        if (!path.matches("[a-z0-9/._-]+")) {
            throw new IllegalArgumentException("Invalid component path: " + path);
        }
    }

    public static ComponentId parse(final String value) {
        Objects.requireNonNull(value, "value");
        final int separator = value.indexOf(':');
        if (separator <= 0 || separator != value.lastIndexOf(':') || separator == value.length() - 1) {
            throw new IllegalArgumentException("Component id must use the namespace:path format.");
        }
        return new ComponentId(value.substring(0, separator), value.substring(separator + 1));
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }
}
