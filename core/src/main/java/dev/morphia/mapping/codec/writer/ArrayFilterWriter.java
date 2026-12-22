package dev.morphia.mapping.codec.writer;

import java.util.Date;

import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.config.MorphiaConfig;

import org.bson.types.Code;

/**
 * Writes an array filter as a query is written, so conditions on one field are combined. Its type tells a filter, however deeply nested,
 * that it's in an array filter.
 *
 * @morphia.internal
 * @hidden
 * @since 2.4.22
 */
@MorphiaInternal
public class ArrayFilterWriter extends DocumentWriter {
    /**
     * @param config the config
     */
    public ArrayFilterWriter(MorphiaConfig config) {
        super(config);
    }

    @Override
    public void writeDateTime(long value) {
        // the exact instant: a local time in the hour a clock is set back is ambiguous
        state().value(new Date(value));
    }

    @Override
    public void writeJavaScript(String code) {
        // as a string, it would compare with strings
        state().value(new Code(code));
    }

    @Override
    public void writeJavaScript(String name, String code) {
        writeName(name);
        writeJavaScript(code);
    }
}
