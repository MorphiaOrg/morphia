package dev.morphia.mapping.codec.writer;

import dev.morphia.mapping.codec.writer.DocumentState.MergingDocument;

import org.bson.Document;

class RootState extends WriteState {

    private Document seed;
    private DocumentState documentState;

    RootState(DocumentWriter writer) {
        super(writer, null);
    }

    RootState(DocumentWriter writer, Document seed) {
        super(writer, null);
        this.seed = seed;
    }

    public Document getDocument() {
        if (isQuery()) {
            // a query's seed: merged like its filters, so a filter on a field the seed uses doesn't replace it: #4914
            MergingDocument document = new MergingDocument(true);
            seed.forEach(document::put);
            documentState.value().forEach(document::put);
            return new Document(document);
        }
        Document document = new Document();
        if (seed != null) {
            document.putAll(seed);
        }
        document.putAll(documentState.value());

        return document;
    }

    /**
     * @return true if this writer builds a query, which MorphiaQuery marks by passing a MergingDocument as the seed
     */
    boolean isQuery() {
        return seed instanceof MergingDocument;
    }

    @Override
    public String toString() {
        return documentState == null
                ? "<<undefined>>"
                : documentState.toString();
    }

    @Override
    protected String state() {
        return "root";
    }

    @Override
    WriteState document() {
        documentState = new DocumentState(getWriter(), this);
        return documentState;
    }

    @Override
    void done() {
    }
}
