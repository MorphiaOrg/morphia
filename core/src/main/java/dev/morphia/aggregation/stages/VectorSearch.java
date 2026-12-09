package dev.morphia.aggregation.stages;

import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.Experiment;
import dev.morphia.annotations.internal.MorphiaExperimental;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.internal.DriverFeature;
import dev.morphia.query.filters.Filter;

import org.bson.BinaryVector;

/**
 * Performs an approximate (ANN) or exact (ENN) nearest neighbor search on a vector field covered by a MongoDB Vector Search index. It
 * must be the first stage of its pipeline. Each result's similarity is available as its {@code vectorSearchScore} metadata.
 * <p>
 * Give the query either as a vector, with {@link #queryVector(double...)} or {@link #queryVector(BinaryVector)}, or, for a field
 * indexed with automated embedding, as text with {@link #query(String)}.
 * <p>
 * The stage needs a deployment with MongoDB Vector Search: MongoDB Atlas, or a self-managed server with search nodes (mongot).
 *
 * @aggregation.stage $vectorSearch
 * @mongodb.server.release 6.0.11
 * @morphia.experimental
 * @since 3.0
 */
@MorphiaExperimental(Experiment.ATLAS_SEARCH)
public class VectorSearch extends Stage {
    private final String index;
    private final String path;
    private final int limit;
    @Nullable
    private double[] queryVector;
    @Nullable
    private BinaryVector binaryQueryVector;
    @Nullable
    private String queryText;
    @Nullable
    private String model;
    @Nullable
    private Integer numCandidates;
    @Nullable
    private Boolean exact;
    @Nullable
    private Filter[] filters;
    @Nullable
    private Filter[] parentFilters;
    @Nullable
    private NestedScoreMode nestedScoreMode;
    @Nullable
    private Boolean returnStoredSource;
    @Nullable
    private String searchNodePreference;

    /**
     * @param index the index name
     * @param path  the vector field
     * @param limit the number of results
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected VectorSearch(String index, String path, int limit) {
        super("$vectorSearch");
        this.index = index;
        this.path = path;
        this.limit = limit;
    }

    /**
     * Creates a vector search stage. Set the query with {@link #queryVector(double...)}, {@link #queryVector(BinaryVector)} or
     * {@link #query(String)}.
     *
     * @param index the name of the MongoDB Vector Search index to use
     * @param path  the indexed vector field to search, by its name in the database
     * @param limit the number of documents to return
     * @return the new stage
     * @aggregation.stage $vectorSearch
     * @mongodb.server.release 6.0.11
     * @since 3.0
     */
    public static VectorSearch vectorSearch(String index, String path, int limit) {
        return new VectorSearch(index, path, limit);
    }

    /**
     * Sets the query vector as an array of numbers. Its size must match the dimensions of the index's vector field.
     *
     * @param vector the query vector
     * @return this
     */
    public VectorSearch queryVector(double... vector) {
        this.queryVector = vector.clone();
        this.binaryQueryVector = null;
        this.queryText = null;
        return this;
    }

    /**
     * Sets the query vector as a BSON binary vector ({@code float32}, {@code int8} or {@code packed_bit}).
     *
     * @param vector the query vector
     * @return this
     */
    public VectorSearch queryVector(BinaryVector vector) {
        DriverFeature.BINARY_VECTOR.check();
        this.binaryQueryVector = vector;
        this.queryVector = null;
        this.queryText = null;
        return this;
    }

    /**
     * Sets the query as text, for a field whose index embeds its values automatically. The server embeds the text with the
     * {@link #model(String) model} given, or the index's.
     *
     * @param text the query text
     * @return this
     */
    public VectorSearch query(String text) {
        this.queryText = text;
        this.queryVector = null;
        this.binaryQueryVector = null;
        return this;
    }

    /**
     * Sets the embedding model for a {@link #query(String) text query}. The server rejects a model with a query vector.
     *
     * @param model the model's name, such as {@code voyage-4}
     * @return this
     */
    public VectorSearch model(String model) {
        this.model = model;
        return this;
    }

    /**
     * Sets the number of nearest neighbors to consider in an approximate search. It can't be less than the limit or more than 10000.
     *
     * @param numCandidates the number of candidates
     * @return this
     */
    public VectorSearch numCandidates(int numCandidates) {
        this.numCandidates = numCandidates;
        return this;
    }

    /**
     * Sets whether to run an exact nearest neighbor (ENN) search instead of an approximate one (ANN). The server's default is
     * {@code false}.
     *
     * @param exact true for an exact search
     * @return this
     */
    public VectorSearch exact(boolean exact) {
        this.exact = exact;
        return this;
    }

    /**
     * Sets the filters that select the documents to search, on fields the index covers as filter fields.
     *
     * @param filters the filters
     * @return this
     */
    public VectorSearch filter(Filter... filters) {
        this.filters = filters;
        return this;
    }

    /**
     * Sets the filters on top level fields when the index searches nested documents ({@code nestedRoot}).
     *
     * @param filters the filters
     * @return this
     */
    public VectorSearch parentFilter(Filter... filters) {
        this.parentFilters = filters;
        return this;
    }

    /**
     * Sets how documents whose nested arrays hold several matching vectors are scored.
     *
     * @param scoreMode the score mode
     * @return this
     */
    public VectorSearch nestedScoreMode(NestedScoreMode scoreMode) {
        this.nestedScoreMode = scoreMode;
        return this;
    }

    /**
     * Sets whether to return only the fields the index stores, without looking up the full documents. The server's default is
     * {@code false}.
     *
     * @param returnStoredSource true to return only stored fields
     * @return this
     */
    public VectorSearch returnStoredSource(boolean returnStoredSource) {
        this.returnStoredSource = returnStoredSource;
        return this;
    }

    /**
     * Routes the query to the same search node as other queries with the same key.
     *
     * @param key the routing key
     * @return this
     */
    public VectorSearch searchNodePreference(String key) {
        this.searchNodePreference = key;
        return this;
    }

    /**
     * @return the index name
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public String index() {
        return index;
    }

    /**
     * @return the vector field
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public String path() {
        return path;
    }

    /**
     * @return the number of results
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public int limit() {
        return limit;
    }

    /**
     * @return the query vector as numbers
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public double[] queryVector() {
        return queryVector;
    }

    /**
     * @return the query vector as a binary vector
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public BinaryVector binaryQueryVector() {
        return binaryQueryVector;
    }

    /**
     * @return the query text
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public String queryText() {
        return queryText;
    }

    /**
     * @return the embedding model
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public String model() {
        return model;
    }

    /**
     * @return the number of candidates
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public Integer numCandidates() {
        return numCandidates;
    }

    /**
     * @return whether to run an exact search
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public Boolean exact() {
        return exact;
    }

    /**
     * @return the filters
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public Filter[] filters() {
        return filters;
    }

    /**
     * @return the parent filters
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public Filter[] parentFilters() {
        return parentFilters;
    }

    /**
     * @return the nested score mode
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public NestedScoreMode nestedScoreMode() {
        return nestedScoreMode;
    }

    /**
     * @return whether to return only stored fields
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public Boolean returnStoredSource() {
        return returnStoredSource;
    }

    /**
     * @return the search node routing key
     * @hidden
     * @morphia.internal
     */
    @Nullable
    @MorphiaInternal
    public String searchNodePreference() {
        return searchNodePreference;
    }

    /**
     * How a document whose nested arrays hold several matching vectors is scored.
     *
     * @morphia.experimental
     * @since 3.0
     */
    @MorphiaExperimental(Experiment.ATLAS_SEARCH)
    public enum NestedScoreMode {
        /**
         * The highest score of the nested elements
         */
        MAX,
        /**
         * The average score of the nested elements
         */
        AVG
    }
}
