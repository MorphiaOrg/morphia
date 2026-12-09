package dev.morphia.test;

import org.semver4j.Semver;

/**
 * Server versions that tests gate on. Once the oldest server the build tests against reaches a version, remove its constant: the
 * compiler then flags every gate that can go.
 */
public enum ServerVersion {
    V5_0("5.0.0"),
    V5_1("5.1.0"),
    V5_2("5.2.0"),
    V5_3("5.3.0"),
    V6_0("6.0.0"),
    V6_0_3("6.0.3"),
    V7_0("7.0.0"),
    V7_1("7.1.0"),
    V8_0("8.0.0"),
    V8_0_10("8.0.10"),
    V8_1("8.1.0"),
    V8_2("8.2.0"),
    V8_3("8.3.0"),
    V9_0("9.0.0");

    private final Semver version;

    ServerVersion(String version) {
        this.version = Semver.parse(version);
    }

    /**
     * @return the version
     */
    public Semver version() {
        return version;
    }
}
