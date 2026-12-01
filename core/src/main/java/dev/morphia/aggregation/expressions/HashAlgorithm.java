package dev.morphia.aggregation.expressions;

/**
 * The hash functions {@code $hash} and {@code $hexHash} can apply.
 *
 * @since 3.0
 */
public enum HashAlgorithm {
    /**
     * MD5. It isn't cryptographically secure, and FIPS mode disables it.
     */
    MD5("md5"),
    /**
     * SHA-256
     */
    SHA256("sha256"),
    /**
     * xxHash64, a fast, non-cryptographic hash
     */
    XXH64("xxh64");

    private final String algorithmName;

    HashAlgorithm(String algorithmName) {
        this.algorithmName = algorithmName;
    }

    /**
     * @return the name the server knows this algorithm by
     */
    public String algorithmName() {
        return algorithmName;
    }
}
