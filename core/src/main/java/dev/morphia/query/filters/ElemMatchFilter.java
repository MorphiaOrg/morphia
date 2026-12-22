package dev.morphia.query.filters;

import java.util.List;

import dev.morphia.Datastore;

import org.bson.BsonWriter;
import org.bson.codecs.EncoderContext;

import static dev.morphia.aggregation.codecs.ExpressionHelper.array;
import static dev.morphia.aggregation.codecs.ExpressionHelper.document;

class ElemMatchFilter extends Filter {
    ElemMatchFilter(String field, List<Filter> query) {
        super("$elemMatch", field, query);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void encode(Datastore datastore, BsonWriter writer, EncoderContext context) {
        writer.writeStartDocument(path(datastore.getMapper()));
        if (isNot()) {
            writer.writeStartDocument("$not");
        }
        writer.writeStartDocument(getName());
        List<Filter> filters = (List<Filter>) getValue();
        if (filters != null && filters.size() > 1 && writer instanceof ArrayFilter.Writer) {
            // an array filter's writer doesn't combine conditions on one field, so each gets its own document
            array(writer, "$and", () -> filters.forEach(filter -> document(writer, () -> filter.encode(datastore, writer, context))));
        } else if (filters != null) {
            for (Filter filter : filters) {
                filter.encode(datastore, writer, context);
            }
        }
        if (isNot()) {
            writer.writeEndDocument();
        }
        writer.writeEndDocument();
        writer.writeEndDocument();
    }

}
