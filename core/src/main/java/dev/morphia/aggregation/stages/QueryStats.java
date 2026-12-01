package dev.morphia.aggregation.stages;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;

/**
 * Returns runtime statistics for the query shapes the deployment has recorded. The stage must be the first stage of a
 * database-level aggregation ({@code aggregate: 1}) run against the {@code admin} database rather than one run against a
 * collection.
 *
 * @aggregation.stage $queryStats
 * @mongodb.server.release 7.1
 * @since 3.0
 */
public class QueryStats extends Stage {
    private String algorithm;
    private byte[] hmacKey;

    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected QueryStats() {
        super("$queryStats");
    }

    /**
     * Creates a new stage that returns the recorded query statistics without transforming their identifiers.
     *
     * @return the new stage
     * @aggregation.stage $queryStats
     * @mongodb.server.release 7.1
     * @since 3.0
     */
    public static QueryStats queryStats() {
        return new QueryStats();
    }

    /**
     * Hashes the field names, collection names and other identifiers in the returned query shapes.
     *
     * @param algorithm the hash algorithm. The server supports only {@code "hmac-sha-256"}.
     * @param hmacKey   the key the algorithm uses. The server receives it as binary data of subtype 8 (sensitive).
     * @return this
     */
    public QueryStats transformIdentifiers(String algorithm, byte[] hmacKey) {
        this.algorithm = algorithm;
        this.hmacKey = hmacKey.clone();
        return this;
    }

    /**
     * @return the hash algorithm, or null if identifiers are not transformed
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    @Nullable
    public String algorithm() {
        return algorithm;
    }

    /**
     * @return the hash key, or null if identifiers are not transformed
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    @Nullable
    public byte[] hmacKey() {
        return hmacKey != null ? hmacKey.clone() : null;
    }
}
