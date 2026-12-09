package dev.morphia.internal;

import dev.morphia.annotations.internal.MorphiaInternal;

import org.semver4j.Semver;

import static java.lang.String.format;

/**
 * Features that need a newer driver than the oldest one Morphia supports. Once that minimum reaches a feature's version, remove its
 * constant: the compiler then flags every gate, in main and test code, that can go.
 *
 * @hidden
 * @morphia.internal
 * @since 3.0
 */
@MorphiaInternal
public enum DriverFeature {
    /**
     * {@code TimeoutMode} on find and aggregation options.
     */
    TIMEOUT_MODE("timeout modes", "5.2.0"),

    /**
     * {@code BinaryVector} query vectors in {@code $vectorSearch}.
     */
    BINARY_VECTOR("binary query vectors", "5.3.0"),

    /**
     * Arbitrary {@code aggregate} command fields through {@code AggregationOptions.commandOption}.
     */
    COMMAND_OPTION("aggregation command options", "5.17.0");

    private final String description;
    private final Semver minimum;

    DriverFeature(String description, String minimum) {
        this.description = description;
        this.minimum = Semver.parse(minimum);
    }

    /**
     * @return the oldest driver version that supports this feature
     */
    public Semver minimum() {
        return minimum;
    }

    /**
     * @return true if the driver in use supports this feature
     */
    public boolean supported() {
        return MorphiaInternals.getDriverVersion().isGreaterThanOrEqualTo(minimum);
    }

    /**
     * @throws UnsupportedOperationException if the driver in use is older than this feature needs
     */
    public void check() {
        if (!supported()) {
            throw new UnsupportedOperationException(format("Using %s requires driver %s or newer but found %s", description, minimum,
                    MorphiaInternals.getDriverVersion()));
        }
    }
}
