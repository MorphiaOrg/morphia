package dev.morphia.query;

import java.util.Map;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import com.mongodb.CursorType;
import com.mongodb.ExplainVerbosity;
import com.mongodb.ReadConcern;
import com.mongodb.ReadPreference;
import com.mongodb.client.MongoCursor;
import com.mongodb.client.cursor.TimeoutMode;
import com.mongodb.client.model.Collation;
import com.mongodb.lang.Nullable;

import dev.morphia.annotations.internal.MorphiaInternal;

import org.bson.BsonValue;
import org.bson.Document;

/**
 * @param <T> the type
 * @morphia.internal
 * @hidden
 */
@MorphiaInternal
public class FindImpl<T> implements Find<T> {
    private final MorphiaQuery<T> query;
    private final FindOptions options;
    @Nullable
    private FindOptions lastOptions;

    FindImpl(MorphiaQuery<T> query, FindOptions options) {
        this.query = query;
        this.options = options;
    }

    /**
     * @return the options this find runs with
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public FindOptions options() {
        return options;
    }

    /**
     * @return the query this find runs
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public MorphiaQuery<T> query() {
        return query;
    }

    @Override
    public Map<String, Object> explain() {
        return query.explainable(options).explain();
    }

    @Override
    public Map<String, Object> explain(ExplainVerbosity verbosity) {
        return query.explainable(options).explain(verbosity);
    }

    @Override
    public String getLoggedQuery() {
        return query.getLoggedQuery(lastOptions);
    }

    @Override
    public T first() {
        try (MongoCursor<T> it = run(options.copy().limit(1))) {
            return it.tryNext();
        }
    }

    @Override
    public MorphiaCursor<T> iterator() {
        return run(options);
    }

    private MorphiaCursor<T> run(FindOptions options) {
        lastOptions = options;
        return query.iterator(options);
    }

    @Override
    public Stream<T> stream() {
        Spliterator<T> spliterator = Spliterators.spliteratorUnknownSize(iterator(), 0);
        return StreamSupport.stream(spliterator, false);
    }

    @Override
    public Projection<T> projection() {
        return options.projection(this);
    }

    @Override
    public Find<T> allowDiskUse(Boolean allowDiskUse) {
        options.allowDiskUse(allowDiskUse);
        return this;
    }

    @Override
    public Find<T> batchSize(int batchSize) {
        options.batchSize(batchSize);
        return this;
    }

    @Override
    public Find<T> collation(Collation collation) {
        options.collation(collation);
        return this;
    }

    @Override
    public Find<T> comment(String comment) {
        options.comment(comment);
        return this;
    }

    @Override
    public Find<T> comment(BsonValue comment) {
        options.comment(comment);
        return this;
    }

    @Override
    public Find<T> cursorType(CursorType cursorType) {
        options.cursorType(cursorType);
        return this;
    }

    @Override
    public Find<T> hint(Document hint) {
        options.hint(hint);
        return this;
    }

    @Override
    public Find<T> hint(String hint) {
        options.hintString(hint);
        return this;
    }

    @Override
    public Find<T> hintString(String hint) {
        options.hintString(hint);
        return this;
    }

    @Override
    public Find<T> let(Document variables) {
        options.let(variables);
        return this;
    }

    @Override
    public Find<T> limit(int limit) {
        options.limit(limit);
        return this;
    }

    @Override
    public Find<T> logQuery() {
        options.logQuery();
        return this;
    }

    @Override
    public Find<T> max(Document max) {
        options.max(max);
        return this;
    }

    @Override
    public Find<T> maxAwaitTime(long maxAwaitTime, TimeUnit timeUnit) {
        options.maxAwaitTime(maxAwaitTime, timeUnit);
        return this;
    }

    @Override
    public Find<T> maxTime(long maxTime, TimeUnit timeUnit) {
        options.maxTime(maxTime, timeUnit);
        return this;
    }

    @Override
    public Find<T> min(Document min) {
        options.min(min);
        return this;
    }

    @Override
    public Find<T> noCursorTimeout(boolean noCursorTimeout) {
        options.noCursorTimeout(noCursorTimeout);
        return this;
    }

    @Override
    public Find<T> partial(boolean partial) {
        options.partial(partial);
        return this;
    }

    @Override
    public Find<T> readConcern(ReadConcern readConcern) {
        options.readConcern(readConcern);
        return this;
    }

    @Override
    public Find<T> readPreference(ReadPreference readPreference) {
        options.readPreference(readPreference);
        return this;
    }

    @Override
    public Find<T> returnKey(boolean returnKey) {
        options.returnKey(returnKey);
        return this;
    }

    @Override
    public Find<T> showRecordId(boolean showRecordId) {
        options.showRecordId(showRecordId);
        return this;
    }

    @Override
    public Find<T> skip(int skip) {
        options.skip(skip);
        return this;
    }

    @Override
    public Find<T> sort(Sort... sorts) {
        options.sort(sorts);
        return this;
    }

    @Override
    public Find<T> sort(Document sort) {
        options.sort(sort);
        return this;
    }

    @Override
    public Find<T> sort(Meta meta) {
        options.sort(meta);
        return this;
    }

    @Override
    public Find<T> sort(Meta meta, Sort... sorts) {
        options.sort(meta, sorts);
        return this;
    }

    @Override
    public Find<T> timeoutMode(TimeoutMode timeoutMode) {
        options.timeoutMode(timeoutMode);
        return this;
    }
}
