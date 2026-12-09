package dev.morphia.test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import com.mongodb.MongoServerException;
import com.mongodb.client.FindIterable;
import com.mongodb.client.MongoDatabase;
import com.mongodb.lang.Nullable;

import dev.morphia.UpdateOptions;
import dev.morphia.aggregation.Aggregation;
import dev.morphia.aggregation.AggregationImpl;
import dev.morphia.aggregation.stages.Stage;
import dev.morphia.mapping.codec.writer.DocumentWriter;
import dev.morphia.query.FindOptions;
import dev.morphia.query.MorphiaQuery;
import dev.morphia.query.Operations;
import dev.morphia.query.Query;
import dev.morphia.query.updates.UpdateOperator;
import dev.morphia.test.FormRules.Rule;
import dev.morphia.test.FormRules.Shape;

import org.bson.BsonArray;
import org.bson.BsonBoolean;
import org.bson.BsonDocument;
import org.bson.BsonObjectId;
import org.bson.BsonString;
import org.bson.BsonValue;
import org.bson.Document;
import org.bson.codecs.Codec;
import org.bson.codecs.EncoderContext;
import org.bson.codecs.configuration.CodecRegistry;
import org.bson.json.JsonMode;
import org.bson.json.JsonWriterSettings;
import org.bson.types.ObjectId;
import org.semver4j.Semver;

import static dev.morphia.aggregation.AggregationOptions.aggregationOptions;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Runs an {@link OperatorCase} and checks three things separately:
 * <ol>
 * <li><b>serialization</b>: the BSON Morphia emits equals the scenario's documented action, strictly (BSON types and
 * key order);</li>
 * <li><b>behavior</b>: the documented action, sent through the driver, and the Morphia operation run against two
 * identically seeded databases and leave the same results and collections;</li>
 * <li><b>published expectation</b>: both results equal the documented results, or satisfy what the printed results
 * prove ({@link PrintedResults}).</li>
 * </ol>
 * Serialization is compared after the scenario's declared form rules ({@link FormRules}) are applied to both sides.
 * Arrays named in {@code comparison.unorderedArrays}, by pointer within each result, are compared as multisets in the
 * behavior and published checks. Fields named in {@code comparison.ignore} are removed from both results before the
 * published comparison only. On a server older than {@code requirements.minimumServer} only serialization is checked,
 * and the case is then skipped. A check the scenario lists under {@code skipped}, with its reason, is not run. With
 * {@code comparison.acceptOnly}, for results the server can't reproduce, its behavior and published checks are skipped,
 * and Morphia's command still runs against its data: the server must accept it. This runner supports
 * aggregations with exact or printed expected results
 * and no tolerances, and a dataset only when the scenario skips its behavior check; a scenario that needs either fails rather
 * than being checked loosely. Documented indexes are created on both databases after they are seeded. A write (an
 * update, or a pipeline that writes with {@code $merge} or {@code $out}) can carry {@code action.read}, the find the
 * page runs afterwards to show its effect: both sides run that find after the write, and its results replace the
 * action's own in the behavior and published checks. A {@code prelude} lists the earlier writes the page runs before
 * the action (an update, a pipeline or an insert, as documented): once both databases are seeded and indexed, the driver
 * runs each, in order, on Morphia's, and the reference's collections then get the documents they hold, so the action
 * starts from the state the page's results assume and both sides start from the same one, even where a write assigns
 * ids or random values.
 */
public class OperatorCaseRunner {
    // Canonical extended JSON, so a failure shows BSON types: relaxed JSON prints an Int64 like an Int32.
    private static final JsonWriterSettings JSON = JsonWriterSettings.builder().outputMode(JsonMode.EXTENDED).indent(true).build();

    /** The stages an update pipeline may hold. */
    private static final Set<String> UPDATE_STAGES = Set.of("$addFields", "$set", "$project", "$unset", "$replaceRoot",
            "$replaceWith");

    /** The stages whose argument can name another database, with {@code db} or a {@code {db, coll}} namespace. */
    private static final Set<String> NAMESPACED = Set.of("$out", "$merge", "$lookup", "$graphLookup", "$unionWith");

    private final TestBase test;

    public OperatorCaseRunner(TestBase test) {
        this.test = test;
    }

    public void aggregate(OperatorCase operatorCase, Function<Aggregation<Document>, Aggregation<Document>> dsl) {
        aggregate(operatorCase, dsl, null);
    }

    /**
     * Runs an aggregation case whose page passes {@code let}: Morphia's aggregation takes {@code let} through
     * {@link dev.morphia.aggregation.AggregationOptions#let}, compared with the scenario's {@code options}, and the
     * reference runs the documented pipeline with the documented {@code let}.
     */
    public void aggregate(OperatorCase operatorCase, Function<Aggregation<Document>, Aggregation<Document>> dsl,
            @Nullable Document let) {
        run(operatorCase, "aggregate", Shape.PIPELINE, (action, collection) -> {
            var options = aggregationOptions().collection(collection);
            BsonDocument sent = new BsonDocument();
            if (let != null) {
                options.let(let);
                sent.put("let", let.toBsonDocument(BsonDocument.class, test.getDs().getCodecRegistry()));
            }
            Aggregation<Document> aggregation = dsl.apply(test.getDs().aggregate(options));
            List<BsonDocument> pipeline = action.getArray("pipeline").getValues().stream().map(BsonValue::asDocument).toList();
            BsonDocument documentedOptions = action.getDocument("options", new BsonDocument());
            return new Execution(bson(((AggregationImpl<Document>) aggregation).pipeline()), sent,
                    reference -> {
                        var aggregate = reference.getCollection(collection, BsonDocument.class).aggregate(pipeline);
                        if (documentedOptions.containsKey("let")) {
                            aggregate = aggregate.let(documentedOptions.getDocument("let"));
                        }
                        return new ArrayList<>(aggregate.into(new ArrayList<>()));
                    },
                    () -> bson(aggregation.toList()).getValues());
        });
    }

    /**
     * Runs a query case: the documented filter runs through the driver, and Morphia's query as {@code dsl} builds it.
     */
    public void find(OperatorCase operatorCase, Function<Query<Document>, Query<Document>> dsl) {
        find(operatorCase, dsl, new FindOptions());
    }

    /**
     * Runs a query case whose page documents a projection or cursor modifiers: Morphia's projection is
     * {@code options}', compared with the page's after the filter, and its sort, skip and limit are compared with the
     * scenario's {@code options}. The reference runs the documented find with the same modifiers.
     */
    public void find(OperatorCase operatorCase, Function<Query<Document>, Query<Document>> dsl, FindOptions options) {
        run(operatorCase, "find", Shape.FIND, (action, collection) -> {
            FindOptions found = new FindOptions().copy(options).collection(collection);
            Query<Document> query = dsl.apply(test.getDs().find(Document.class, found).disableValidation());
            BsonDocument filter = action.getDocument("filter");
            BsonDocument projection = action.getDocument("projection", null);
            List<Document> emitted = new ArrayList<>(List.of(((MorphiaQuery<Document>) query).toDocument()));
            found.projection().disableValidation(true);
            Document mapped = found.projection().map(test.getMapper(), Document.class);
            if (mapped != null || projection != null) {
                emitted.add(mapped != null ? mapped : new Document());
            }
            BsonDocument documentedOptions = action.getDocument("options", new BsonDocument());
            return new Execution(bson(emitted), findOptions(found),
                    reference -> {
                        var find = reference.getCollection(collection, BsonDocument.class).find(filter).projection(projection);
                        if (documentedOptions.containsKey("sort")) {
                            find = find.sort(documentedOptions.getDocument("sort"));
                        }
                        if (documentedOptions.containsKey("skip")) {
                            find = find.skip(documentedOptions.getNumber("skip").intValue());
                        }
                        if (documentedOptions.containsKey("limit")) {
                            find = find.limit(documentedOptions.getNumber("limit").intValue());
                        }
                        return new ArrayList<>(find.into(new ArrayList<>()));
                    },
                    () -> {
                        try (var cursor = query.iterator()) {
                            return bson(cursor.toList()).getValues();
                        }
                    });
        });
    }

    /**
     * Runs an update case: the results are what the page's own read returns after the update, when the scenario
     * carries one, and otherwise the documents its filter matches afterwards. Every collection is compared as well.
     */
    public void update(OperatorCase operatorCase, Function<Query<Document>, Query<Document>> dsl, UpdateOperator... operators) {
        update(operatorCase, dsl, new UpdateOptions(), operators);
    }

    /**
     * Runs an update case whose page passes options: Morphia's {@code arrayFilters} and {@code upsert} are
     * {@code options}', compared with the scenario's {@code options}, and the reference runs the documented update with
     * them. The case's {@code multi} is set on a copy of {@code options}.
     */
    public void update(OperatorCase operatorCase, Function<Query<Document>, Query<Document>> dsl, UpdateOptions options,
            UpdateOperator... operators) {
        run(operatorCase, "update", Shape.UPDATE, (action, collection) -> {
            Query<Document> query = dsl
                    .apply(test.getDs().find(Document.class, new FindOptions().collection(collection)).disableValidation());
            Document updates = new Operations(test.getDs(), null, List.of(operators), false).toDocument(test.getDs());
            BsonDocument filter = action.getDocument("filter");
            boolean multi = action.getBoolean("multi").getValue();
            BsonDocument documentedOptions = action.getDocument("options", new BsonDocument());
            var referenceOptions = new com.mongodb.client.model.UpdateOptions()
                    .upsert(documentedOptions.getBoolean("upsert", BsonBoolean.FALSE).getValue());
            if (documentedOptions.containsKey("arrayFilters")) {
                referenceOptions.arrayFilters(new ArrayList<>(documentedOptions.getArray("arrayFilters").getValues().stream()
                        .map(BsonValue::asDocument).toList()));
            }
            // The page's read, when it shows one, gives the results; the filter isn't queried again.
            boolean read = action.containsKey("read");
            return new Execution(bson(List.of(((MorphiaQuery<Document>) query).toDocument(), updates)), updateOptions(options),
                    reference -> {
                        // Read only when it runs: until a spelling matches, the action's update may be a pipeline.
                        BsonDocument update = action.getDocument("update");
                        var target = reference.getCollection(collection, BsonDocument.class);
                        if (multi) {
                            target.updateMany(filter, update, referenceOptions);
                        } else {
                            target.updateOne(filter, update, referenceOptions);
                        }
                        return read ? List.of() : new ArrayList<>(target.find(filter).into(new ArrayList<>()));
                    },
                    () -> {
                        query.update(copy(options).multi(multi), operators);
                        if (read) {
                            return List.of();
                        }
                        try (var cursor = query.iterator()) {
                            return bson(cursor.toList()).getValues();
                        }
                    });
        });
    }

    /**
     * Runs an update case whose page updates with a pipeline: Morphia's stages, through
     * {@link Query#update(UpdateOptions, Stage, Stage...)}, are compared with the scenario's {@code update} array, and the
     * reference runs the documented pipeline. Otherwise it runs as an update with operators does.
     */
    public void update(OperatorCase operatorCase, Function<Query<Document>, Query<Document>> dsl, UpdateOptions options,
            Stage first, Stage... stages) {
        run(operatorCase, "update", Shape.UPDATE, (action, collection) -> {
            Query<Document> query = dsl
                    .apply(test.getDs().find(Document.class, new FindOptions().collection(collection)).disableValidation());
            BsonArray updates = new BsonArray();
            Stream.concat(Stream.of(first), Arrays.stream(stages)).forEach(stage -> {
                DocumentWriter writer = new DocumentWriter(test.getMapper().getConfig());
                @SuppressWarnings("unchecked")
                Codec<Stage> codec = (Codec<Stage>) test.getDs().getCodecRegistry().get(stage.getClass());
                codec.encode(writer, stage, EncoderContext.builder().build());
                updates.add(writer.getDocument().toBsonDocument(BsonDocument.class, test.getDs().getCodecRegistry()));
            });
            BsonDocument filter = action.getDocument("filter");
            boolean multi = action.getBoolean("multi").getValue();
            BsonDocument documentedOptions = action.getDocument("options", new BsonDocument());
            var referenceOptions = new com.mongodb.client.model.UpdateOptions()
                    .upsert(documentedOptions.getBoolean("upsert", BsonBoolean.FALSE).getValue());
            if (documentedOptions.containsKey("arrayFilters")) {
                referenceOptions.arrayFilters(new ArrayList<>(documentedOptions.getArray("arrayFilters").getValues().stream()
                        .map(BsonValue::asDocument).toList()));
            }
            boolean read = action.containsKey("read");
            BsonArray emitted = new BsonArray();
            emitted.add(bson(List.of(((MorphiaQuery<Document>) query).toDocument())).get(0));
            emitted.add(updates);
            return new Execution(emitted, updateOptions(options),
                    reference -> {
                        // Read only when it runs: until a spelling matches, the action's update may be a document.
                        List<BsonDocument> pipeline = action.getArray("update").getValues().stream().map(BsonValue::asDocument)
                                .toList();
                        var target = reference.getCollection(collection, BsonDocument.class);
                        if (multi) {
                            target.updateMany(filter, pipeline, referenceOptions);
                        } else {
                            target.updateOne(filter, pipeline, referenceOptions);
                        }
                        return read ? List.of() : new ArrayList<>(target.find(filter).into(new ArrayList<>()));
                    },
                    () -> {
                        query.update(copy(options).multi(multi), first, stages);
                        if (read) {
                            return List.of();
                        }
                        try (var cursor = query.iterator()) {
                            return bson(cursor.toList()).getValues();
                        }
                    });
        });
    }

    /** {@code options}' array filters and upsert, so a run never changes the caller's instance. */
    private static UpdateOptions copy(UpdateOptions options) {
        UpdateOptions copy = new UpdateOptions().upsert(options.isUpsert());
        if (options.getArrayFilters() != null) {
            copy.arrayFilters(new ArrayList<>(options.getArrayFilters()));
        }
        return copy;
    }

    /** The {@code arrayFilters} and {@code upsert} Morphia's {@code options} send, as a scenario's {@code options} spells them. */
    private BsonDocument updateOptions(UpdateOptions options) {
        BsonDocument sent = new BsonDocument();
        if (options.getArrayFilters() != null) {
            CodecRegistry registry = test.getDs().getCodecRegistry();
            sent.put("arrayFilters", new BsonArray(options.getArrayFilters().stream()
                    .map(filter -> (BsonValue) filter.toBsonDocument(BsonDocument.class, registry)).toList()));
        }
        if (options.isUpsert()) {
            sent.put("upsert", BsonBoolean.TRUE);
        }
        return sent;
    }

    /** The documents the page's read after a write returns from {@code database}. */
    private static List<BsonValue> read(MongoDatabase database, BsonDocument read) {
        var find = database.getCollection(read.getString("collection").getValue(), BsonDocument.class)
                .find(read.getDocument("filter"));
        if (read.containsKey("projection")) {
            find = find.projection(read.getDocument("projection"));
        }
        if (read.containsKey("sort")) {
            find = find.sort(read.getDocument("sort"));
        }
        return new ArrayList<>(find.into(new ArrayList<>()));
    }

    /** What one kind of action contributes to a run: Morphia's command, and each side's results. */
    private record Execution(BsonArray emitted, BsonDocument options, Function<MongoDatabase, List<BsonValue>> reference,
            Supplier<List<BsonValue>> morphia) {
        Execution(BsonArray emitted, Function<MongoDatabase, List<BsonValue>> reference, Supplier<List<BsonValue>> morphia) {
            this(emitted, new BsonDocument(), reference, morphia);
        }
    }

    /**
     * The sort, skip and limit Morphia's {@code options} give the driver's find, as a scenario's {@code options} spells
     * them: what {@link FindOptions#apply} sets on the cursor, so a field mapping or a {@code $meta} sort shows as sent.
     */
    private BsonDocument findOptions(FindOptions options) {
        Document sent = new Document();
        @SuppressWarnings("unchecked")
        FindIterable<Document> cursor = (FindIterable<Document>) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] { FindIterable.class }, (proxy, method, arguments) -> {
                    switch (method.getName()) {
                        case "sort" -> {
                            if (arguments[0] != null) {
                                sent.put("sort", arguments[0]);
                            }
                        }
                        case "skip", "limit" -> {
                            if ((Integer) arguments[0] != 0) {
                                sent.put(method.getName(), arguments[0]);
                            }
                        }
                        default -> {
                        }
                    }
                    return method.getReturnType().isInstance(proxy) ? proxy : null;
                });
        FindOptions copy = options.copy();
        // Its documents are plain Documents, as the query's are.
        copy.disableValidation(true);
        copy.apply(cursor, test.getMapper(), Document.class);
        // The documented order: the sort, then the skip, then the limit.
        Document ordered = new Document();
        for (String name : List.of("sort", "skip", "limit")) {
            if (sent.containsKey(name)) {
                ordered.put(name, sent.get(name));
            }
        }
        return ordered.toBsonDocument(BsonDocument.class, test.getDs().getCodecRegistry());
    }

    /** The documented command of each action kind, in the order its shape reads it. */
    private static BsonArray documented(BsonDocument action) {
        return switch (action.getString("kind").getValue()) {
            case "aggregate" -> action.getArray("pipeline");
            case "find" -> action.containsKey("projection")
                    ? new BsonArray(List.of(action.getDocument("filter"), action.getDocument("projection")))
                    : new BsonArray(List.of(action.getDocument("filter")));
            default -> new BsonArray(List.of(action.getDocument("filter"), action.get("update")));
        };
    }

    private void run(OperatorCase operatorCase, String kind, Shape shape,
            BiFunction<BsonDocument, String, Execution> plan) {
        BsonDocument scenario = operatorCase.scenario();
        supported(operatorCase, scenario);
        BsonDocument action = scenario.getDocument("action");
        if (!action.getString("kind").getValue().equals(kind)) {
            fail(operatorCase.resource() + ": its action is not " + kind);
        }
        String collection = action.getString("collection").getValue();
        boolean ordered = scenario.getDocument("comparison").getString("order").getValue().equals("ORDERED");
        BsonValue minimumServer = scenario.getDocument("requirements").get("minimumServer");
        // An older server can't run the case, but what Morphia emits doesn't depend on the server, so it is still checked.
        boolean runnable = minimumServer.isNull()
                || test.serverIsAtLeastVersion(Semver.parse(minimumServer.asString().getValue()));
        BsonDocument skipped = scenario.getDocument("skipped", new BsonDocument());
        Set<String> ignore = new TreeSet<>();
        scenario.getDocument("comparison").getArray("ignore").forEach(field -> ignore.add(field.asString().getValue()));
        Set<String> unordered = new TreeSet<>();
        scenario.getDocument("comparison").getArray("unorderedArrays", new BsonArray())
                .forEach(path -> unordered.add(path.asString().getValue()));

        MongoDatabase morphia = test.getDatabase();
        MongoDatabase reference = test.getDatabase(referenceName(morphia.getName()));
        reference.drop();
        try {
            // Ids the documented data leaves to the server are assigned once, so both databases hold the same
            // documents and the parity checks stay strict.
            if (runnable) {
                BsonDocument seeded = withIds(scenario.getDocument("collections"));
                seed(morphia, seeded);
                seed(reference, seeded);
                index(morphia, scenario.getArray("indexes"));
                index(reference, scenario.getArray("indexes"));
                BsonArray prelude = scenario.getArray("prelude", new BsonArray());
                if (!prelude.isEmpty()) {
                    // Run once and copied, so the ids and values a write generates are the same on both sides.
                    prelude(morphia, prelude);
                    copy(morphia, reference);
                }
            }

            Execution execution = plan.apply(action, collection);
            // Morphia's own command runs even when its serialization isn't compared, so it is held to the same rule. A
            // scenario that only asks the server to accept it runs it once, so there are no two runs to share a database.
            if (kind.equals("aggregate") && !acceptsOnly(scenario)
                    && execution.emitted().getValues().stream().anyMatch(OperatorCaseRunner::namesADatabase)) {
                fail(operatorCase.resource() + ": Morphia's pipeline names another database: " + json(execution.emitted()));
            }
            BsonArray documented = documented(action);
            // Both sides take the declared rules; the documented command itself is what runs.
            Set<Rule> rules = EnumSet.noneOf(Rule.class);
            scenario.getDocument("comparison").getArray("rules")
                    .forEach(rule -> rules.add(Rule.valueOf(rule.asString().getValue())));
            // A page may document equivalent spellings of the action; Morphia's must equal one of them, and the reference
            // then runs that one.
            List<BsonDocument> spellings = new ArrayList<>(List.of(action));
            action.getArray("alternatives", new BsonArray()).forEach(alternative -> {
                BsonDocument spelling = action.clone();
                spelling.remove("alternatives");
                spelling.putAll(alternative.asDocument());
                spellings.add(spelling);
            });
            BsonArray emitted = execution.emitted();
            BsonDocument matched = spellings.stream()
                    .filter(spelling -> StrictBson.equal(new BsonArray(FormRules.canonical(documented(spelling).getValues(), shape, rules)),
                            new BsonArray(FormRules.canonical(emitted.getValues(), shape, rules))))
                    .findFirst().orElse(null);
            if (!skipped.containsKey("serialization") && matched == null) {
                fail(operatorCase.resource() + ": serialization differs\ndocumented: " + json(documented) + "\nmorphia:    "
                        + json(execution.emitted()));
            }
            // The command's options (a find's sort, skip and limit, an update's arrayFilters and upsert, an aggregate's let)
            // are the action's, whichever spelling matched; an update's array filters take the declared rules as its filter
            // does.
            BsonDocument documentedOptions = action.getDocument("options", new BsonDocument());
            if (!skipped.containsKey("serialization") && !StrictBson.equal(FormRules.options(documentedOptions, rules),
                    FormRules.options(execution.options(), rules))) {
                fail(operatorCase.resource() + ": options differ\ndocumented: " + json(List.of(documentedOptions))
                        + "\nmorphia:    " + json(List.of(execution.options())));
            }
            if (!runnable) {
                // Serialization passed; the run needs a newer server, so the case stops here as skipped.
                test.checkMinServerVersion(Semver.parse(minimumServer.asString().getValue()));
            }
            if (matched != null && matched != action) {
                execution = plan.apply(matched, collection);
            }
            // The action is not run (a sample dataset, or results the server can't reproduce); the scenario names why.
            if (skipped.containsKey("behavior")) {
                if (runnable && (skipsOnlyForItsDataset(scenario) || acceptsOnly(scenario))) {
                    // Without its sample dataset the results prove nothing, but Morphia's command still runs, against the
                    // empty collection: the server parses and checks all of it, and the command goes out the way an
                    // application's would, where the serialization check reads Morphia's pipeline before it's sent.
                    // A scenario that only asks the server to accept the command runs it the same way, against whatever
                    // data it seeds, which may be none. Any other reviewed behavior skip names something the run would need
                    // besides the data, so it runs nothing.
                    // A stage such as $collStats's count needs the collection to exist, empty or not.
                    if (!morphia.listCollectionNames().into(new ArrayList<>()).contains(collection)) {
                        morphia.createCollection(collection);
                    }
                    try {
                        execution.morphia().get();
                    } catch (MongoServerException e) {
                        // Only what the server answers; a client-side failure, such as a lost connection, reports as itself.
                        fail(operatorCase.resource() + ": the server rejects Morphia's command: " + e.getMessage(), e);
                    }
                }
                return;
            }

            List<BsonValue> referenceResults = execution.reference().apply(reference);
            List<BsonValue> morphiaResults = execution.morphia().get();
            // The page shows a write's effect with a find of its own; both sides run it after the write, and its
            // results are the ones compared.
            BsonDocument read = action.getDocument("read", null);
            if (read != null) {
                referenceResults = read(reference, read);
                morphiaResults = read(morphia, read);
            }
            if (!StrictBson.equal(referenceResults, morphiaResults, ordered, unordered)) {
                fail(operatorCase.resource() + ": behavior differs\nreference: " + json(referenceResults) + "\nmorphia:   "
                        + json(morphiaResults));
            }
            Set<String> collections = new TreeSet<>();
            morphia.listCollectionNames().into(collections);
            reference.listCollectionNames().into(collections);
            for (String name : collections) {
                List<BsonValue> left = contents(reference, name);
                List<BsonValue> right = contents(morphia, name);
                if (!StrictBson.equal(left, right, false)) {
                    fail(operatorCase.resource() + ": collection " + name + " differs after the action\nreference: " + json(left)
                            + "\nmorphia:   " + json(right));
                }
            }

            // Ignored fields (ids the page shows but the run generates) leave only the published comparison.
            referenceResults = without(ignore, referenceResults);
            morphiaResults = without(ignore, morphiaResults);
            BsonDocument expected = scenario.getDocument("expected");
            // A reviewed page error: the page prints results the server does not return.
            if (skipped.containsKey("published")) {
                return;
            }
            if (expected.containsKey("documents")) {
                List<BsonValue> published = without(ignore, expected.getArray("documents").getValues());
                if (!StrictBson.equal(published, morphiaResults, ordered, unordered)) {
                    fail(operatorCase.resource() + ": results differ from the documented results\ndocumented: "
                            + json(published) + "\nmorphia:    " + json(morphiaResults));
                }
                if (!StrictBson.equal(published, referenceResults, ordered, unordered)) {
                    fail(operatorCase.resource() + ": the reference results differ from the documented results\ndocumented: "
                            + json(published) + "\nreference:  " + json(referenceResults));
                }
            } else if (expected.containsKey("printed")) {
                List<BsonValue> printed = new ArrayList<>();
                for (BsonValue constraint : expected.getArray("printed")) {
                    printed.add(PrintedResults.without(ignore, constraint));
                }
                String difference = PrintedResults.difference(printed, morphiaResults, ordered, unordered);
                if (difference != null) {
                    fail(operatorCase.resource() + ": results differ from the printed results at " + difference
                            + "\nmorphia: " + json(morphiaResults));
                }
                difference = PrintedResults.difference(printed, referenceResults, ordered, unordered);
                if (difference != null) {
                    fail(operatorCase.resource() + ": the reference results differ from the printed results at "
                            + difference + "\nreference: " + json(referenceResults));
                }
            }
        } finally {
            reference.drop();
        }
    }

    private static void supported(OperatorCase operatorCase, BsonDocument scenario) {
        BsonDocument comparison = scenario.getDocument("comparison");
        List<String> unsupported = new ArrayList<>();
        // A sample dataset is not loaded, so a case that names one must skip its behavior check.
        if (!scenario.get("dataset").isNull() && !scenario.getDocument("skipped", new BsonDocument()).containsKey("behavior")) {
            unsupported.add("dataset");
        }
        for (BsonValue index : scenario.getArray("indexes")) {
            if (!index.isDocument() || !index.asDocument().isString("collection") || !index.asDocument().isDocument("keys")
                    || !Set.of("collection", "keys", "options").containsAll(index.asDocument().keySet())) {
                unsupported.add("index " + index);
            }
        }
        if (scenario.containsKey("prelude")) {
            prelude(scenario.get("prelude"), unsupported);
        }
        for (BsonValue rule : comparison.getArray("rules")) {
            if (Arrays.stream(Rule.values()).noneMatch(known -> known.name().equals(rule.asString().getValue()))) {
                unsupported.add("rule " + rule.asString().getValue());
            }
        }
        for (BsonValue field : comparison.getArray("ignore")) {
            if (!field.isString() || field.asString().getValue().contains(".")) {
                unsupported.add("ignored field " + field);
            }
        }
        for (BsonValue path : comparison.getArray("unorderedArrays", new BsonArray())) {
            if (!path.isString() || !path.asString().getValue().startsWith("/")) {
                unsupported.add("unordered array " + path);
            }
        }
        if (!Set.of("order", "rules", "ignore", "unorderedArrays", "tolerance", "acceptOnly").containsAll(comparison.keySet())) {
            unsupported.add("comparison fields " + comparison.keySet());
        }
        if (comparison.containsKey("acceptOnly") && !comparison.get("acceptOnly").equals(BsonBoolean.TRUE)) {
            unsupported.add("acceptOnly " + comparison.get("acceptOnly"));
        }
        Set<String> keys = Set.of("schemaVersion", "name", "title", "context", "source", "dataset", "collections", "indexes",
                "prelude", "action", "expected", "comparison", "requirements", "skipped");
        if (!keys.containsAll(scenario.keySet())) {
            unsupported.add("scenario fields " + scenario.keySet());
        }
        BsonDocument skipped = scenario.getDocument("skipped", new BsonDocument());
        // Without the behavior run there are no results to compare with the published ones.
        if (skipped.containsKey("behavior") && !skipped.containsKey("published")) {
            unsupported.add("skipped behavior without skipping published");
        }
        // A scenario that compares results has nothing for the server only to accept.
        if (scenario.getDocument("comparison").containsKey("acceptOnly") && !skipped.containsKey("behavior")) {
            unsupported.add("acceptOnly without skipping behavior");
        }
        if (!Set.of("serialization", "behavior", "published").containsAll(skipped.keySet())
                || skipped.values().stream().anyMatch(reason -> !reason.isString() || reason.asString().getValue().isBlank())) {
            unsupported.add("skipped " + skipped);
        }
        if (!comparison.get("tolerance").isNull()) {
            unsupported.add("tolerance");
        }
        BsonDocument expected = scenario.getDocument("expected");
        if (expected.size() != 1 || !Set.of("documents", "printed", "none").contains(expected.getFirstKey())) {
            unsupported.add("expected " + expected.keySet());
        }
        BsonDocument requirements = scenario.getDocument("requirements");
        if (!requirements.get("minimumServer").isNull() && !requirements.get("minimumServer").isString()) {
            unsupported.add("minimum server " + requirements.get("minimumServer"));
        }
        if (!requirements.getString("topology").getValue().equals("STANDALONE")) {
            unsupported.add("topology " + requirements.getString("topology").getValue());
        }
        String order = comparison.getString("order").getValue();
        if (!order.equals("ORDERED") && !order.equals("UNORDERED")) {
            unsupported.add("order " + order);
        }
        BsonDocument action = scenario.getDocument("action");
        Set<String> fields = switch (action.getString("kind", new BsonString("")).getValue()) {
            case "aggregate" -> Set.of("kind", "collection", "pipeline");
            case "find" -> action.containsKey("projection") ? Set.of("kind", "collection", "filter", "projection")
                    : Set.of("kind", "collection", "filter");
            case "update" -> Set.of("kind", "collection", "filter", "update", "multi");
            default -> Set.of();
        };
        // An alternative respells the command only; the collection and the read stay the action's.
        Set<String> spelled = switch (action.getString("kind", new BsonString("")).getValue()) {
            case "aggregate" -> Set.of("pipeline");
            case "find" -> Set.of("filter", "projection");
            case "update" -> Set.of("filter", "update");
            default -> Set.of();
        };
        for (BsonValue alternative : action.getArray("alternatives", new BsonArray())) {
            if (!alternative.isDocument() || alternative.asDocument().isEmpty()
                    || !spelled.containsAll(alternative.asDocument().keySet())
                    || alternative.asDocument().containsKey("update") && !updateValue(alternative.asDocument().get("update"))) {
                unsupported.add("alternative " + alternative);
            }
        }
        Set<String> present = new TreeSet<>(action.keySet());
        present.remove("alternatives");
        // A find's sort, skip and limit, an update's arrayFilters and upsert, or an aggregate's let, each in that order.
        if (present.remove("options")) {
            BsonValue options = action.get("options");
            List<String> names = options.isDocument() ? new ArrayList<>(options.asDocument().keySet()) : List.of();
            String kind = action.getString("kind").getValue();
            List<String> optionOrder = switch (kind) {
                case "find" -> List.of("sort", "skip", "limit");
                case "update" -> List.of("arrayFilters", "upsert");
                case "aggregate" -> List.of("let");
                default -> List.of();
            };
            if (names.isEmpty() || !optionOrder.stream().filter(names::contains).toList().equals(names)
                    || names.contains("sort") && !options.asDocument().isDocument("sort")
                    || Stream.of("skip", "limit").anyMatch(name -> names.contains(name) && !options.asDocument().isInt32(name))
                    || names.contains("arrayFilters") && (!options.asDocument().isArray("arrayFilters")
                            || options.asDocument().getArray("arrayFilters").stream().anyMatch(filter -> !filter.isDocument()))
                    || names.contains("upsert") && !options.asDocument().get("upsert").equals(BsonBoolean.TRUE)
                    || names.contains("let") && !options.asDocument().isDocument("let")) {
                unsupported.add("options " + options);
            }
        }
        // Only a write has a read after it.
        if (present.remove("read") && (action.getString("kind").getValue().equals("find")
                || !action.get("read").isDocument()
                || !Set.of("collection", "filter", "projection", "sort").containsAll(action.getDocument("read").keySet())
                || !action.getDocument("read").containsKey("collection")
                || !action.getDocument("read").containsKey("filter"))) {
            unsupported.add("read " + action.get("read"));
        }
        if (!present.equals(fields)) {
            unsupported.add("action fields " + action.keySet());
        } else if (action.getString("kind").getValue().equals("update") && !updateValue(action.get("update"))) {
            unsupported.add("update " + action.get("update"));
        } else if (action.getString("kind").getValue().equals("aggregate")) {
            List<BsonValue> pipelines = new ArrayList<>(List.of(action.getArray("pipeline")));
            // An alternative spelling runs in place of the action when it matches, so it is held to the same rule.
            for (BsonValue alternative : action.getArray("alternatives", new BsonArray())) {
                if (alternative.isDocument() && alternative.asDocument().containsKey("pipeline")) {
                    pipelines.add(alternative.asDocument().get("pipeline"));
                }
            }
            for (BsonValue pipeline : pipelines) {
                for (BsonValue stage : pipeline.isArray() ? pipeline.asArray().getValues() : List.of(pipeline)) {
                    if (namesADatabase(stage) && !acceptsOnly(scenario)) {
                        unsupported.add("a stage naming another database: " + stage.asDocument().getFirstKey());
                    }
                }
            }
        }
        schema(operatorCase, scenario, unsupported);
        if (!unsupported.isEmpty()) {
            fail(operatorCase.resource() + ": not supported by this runner: " + unsupported);
        }
    }

    /**
     * Checks a scenario's {@code prelude}: a non-empty array of writes, each an update ({@code filter}, {@code update},
     * {@code multi} and optional {@code options}), a pipeline that names no other database, or an insert of documents.
     */
    private static void prelude(BsonValue prelude, List<String> unsupported) {
        if (!prelude.isArray() || prelude.asArray().isEmpty()) {
            unsupported.add("prelude " + prelude);
            return;
        }
        for (BsonValue value : prelude.asArray()) {
            BsonDocument write = value.isDocument() ? value.asDocument() : new BsonDocument();
            String kind = write.isString("kind") ? write.getString("kind").getValue() : "";
            boolean valid = write.isString("collection") && switch (kind) {
                case "update" -> write.isDocument("filter") && write.isDocument("update") && write.isBoolean("multi")
                        && !write.getDocument("update").isEmpty()
                        && write.getDocument("update").keySet().stream().allMatch(key -> key.startsWith("$"))
                        && Set.of("kind", "collection", "filter", "update", "multi", "options").containsAll(write.keySet())
                        && (!write.containsKey("options") || updateOptions(write.get("options")));
                case "aggregate" -> write.isArray("pipeline") && write.keySet().equals(Set.of("kind", "collection", "pipeline"))
                        && write.getArray("pipeline").stream().allMatch(BsonValue::isDocument)
                        && write.getArray("pipeline").stream().noneMatch(OperatorCaseRunner::namesADatabase);
                case "insert" -> write.isArray("documents") && write.keySet().equals(Set.of("kind", "collection", "documents"))
                        && !write.getArray("documents").isEmpty()
                        && write.getArray("documents").stream().allMatch(BsonValue::isDocument);
                default -> false;
            };
            if (!valid) {
                unsupported.add("prelude write " + value);
            }
        }
    }

    /**
     * Whether {@code update} is an update document of operators, or a pipeline: a non-empty array of stages, each one of
     * the stages the server takes in an update.
     */
    private static boolean updateValue(BsonValue update) {
        if (update.isDocument()) {
            return !update.asDocument().isEmpty() && update.asDocument().keySet().stream().allMatch(key -> key.startsWith("$"));
        }
        return update.isArray() && !update.asArray().isEmpty() && update.asArray().stream()
                .allMatch(stage -> stage.isDocument() && stage.asDocument().size() == 1
                        && UPDATE_STAGES.contains(stage.asDocument().getFirstKey()));
    }

    /** Whether {@code options} are update options a prelude write may pass: {@code arrayFilters} and {@code upsert}. */
    private static boolean updateOptions(BsonValue options) {
        return options.isDocument() && !options.asDocument().isEmpty()
                && Set.of("arrayFilters", "upsert").containsAll(options.asDocument().keySet())
                && (!options.asDocument().containsKey("arrayFilters") || options.asDocument().isArray("arrayFilters")
                        && options.asDocument().getArray("arrayFilters").stream().allMatch(BsonValue::isDocument))
                && (!options.asDocument().containsKey("upsert") || options.asDocument().isBoolean("upsert"));
    }

    /** Runs each of the {@code prelude}'s writes on {@code database}, in order, through the driver. */
    private static void prelude(MongoDatabase database, BsonArray prelude) {
        for (BsonValue value : prelude) {
            BsonDocument write = value.asDocument();
            var target = database.getCollection(write.getString("collection").getValue(), BsonDocument.class);
            switch (write.getString("kind").getValue()) {
                case "update" -> {
                    BsonDocument options = write.getDocument("options", new BsonDocument());
                    var updateOptions = new com.mongodb.client.model.UpdateOptions()
                            .upsert(options.getBoolean("upsert", BsonBoolean.FALSE).getValue());
                    if (options.containsKey("arrayFilters")) {
                        updateOptions.arrayFilters(new ArrayList<>(options.getArray("arrayFilters").getValues().stream()
                                .map(BsonValue::asDocument).toList()));
                    }
                    if (write.getBoolean("multi").getValue()) {
                        target.updateMany(write.getDocument("filter"), write.getDocument("update"), updateOptions);
                    } else {
                        target.updateOne(write.getDocument("filter"), write.getDocument("update"), updateOptions);
                    }
                }
                // Iterating runs the pipeline, whatever its last stage writes.
                case "aggregate" -> target.aggregate(write.getArray("pipeline").getValues().stream()
                        .map(BsonValue::asDocument).toList()).into(new ArrayList<>());
                case "insert" -> target.insertMany(write.getArray("documents").getValues().stream()
                        .map(BsonValue::asDocument).toList());
                default -> throw new IllegalStateException("prelude write " + write);
            }
        }
    }

    /**
     * Gives each of {@code to}'s collections the documents {@code from}'s holds, keeping its indexes. A collection only
     * {@code from} has is created.
     */
    private static void copy(MongoDatabase from, MongoDatabase to) {
        Set<String> existing = to.listCollectionNames().into(new TreeSet<>());
        for (String name : from.listCollectionNames()) {
            if (name.startsWith("system.")) {
                continue;
            }
            // Even an empty one, as $out can leave, exists on both sides.
            if (!existing.contains(name)) {
                to.createCollection(name);
            }
            var target = to.getCollection(name, BsonDocument.class);
            target.deleteMany(new BsonDocument());
            List<BsonDocument> documents = from.getCollection(name, BsonDocument.class).find().into(new ArrayList<>());
            if (!documents.isEmpty()) {
                target.insertMany(documents);
            }
        }
    }

    /** The checks of the scenario schema that the run itself doesn't make. */
    private static void schema(OperatorCase operatorCase, BsonDocument scenario, List<String> unsupported) {
        String name = scenario.isString("name") ? scenario.getString("name").getValue() : "";
        if (!operatorCase.resource().equals("/dev/morphia/test/" + name + "/scenario.json")) {
            unsupported.add("name " + scenario.get("name") + " is not its folder");
        }
        if (!scenario.isString("context")
                || !Set.of("EXPRESSION", "STAGE", "FILTER", "UPDATE").contains(scenario.getString("context").getValue())) {
            unsupported.add("context " + scenario.get("context"));
        }
        // The runner's own self-tests are test inputs, not docs examples, so they carry no title or source.
        boolean selfTest = operatorCase.resource().startsWith("/dev/morphia/test/runner/");
        if (!selfTest) {
            if (!scenario.isString("title") || scenario.getString("title").getValue().isBlank()) {
                unsupported.add("title " + scenario.get("title"));
            }
            BsonValue source = scenario.get("source");
            if (!(source instanceof BsonDocument document)
                    || !document.keySet().equals(Set.of("repository", "commit", "path", "blob"))
                    || document.values().stream().anyMatch(value -> !value.isString())
                    || !document.getString("commit").getValue().matches("[0-9a-f]{40}")) {
                unsupported.add("source " + source);
            }
        }
        if (!scenario.getDocument("requirements").keySet().equals(Set.of("minimumServer", "topology"))) {
            unsupported.add("requirements fields " + scenario.getDocument("requirements").keySet());
        }
        BsonDocument expected = scenario.getDocument("expected");
        if (expected.containsKey("none") && !expected.isString("none")) {
            unsupported.add("expected none " + expected.get("none"));
        }
    }

    /**
     * Whether the scenario skips its behavior check only because it queries a sample dataset the tests don't load: its
     * behavior skip is the dataset's own reason, as the audits' extraction writes it, not a reviewed one.
     */
    static boolean skipsOnlyForItsDataset(BsonDocument scenario) {
        BsonValue dataset = scenario.get("dataset");
        if (dataset == null || dataset.isNull()) {
            return false;
        }
        BsonValue behavior = scenario.getDocument("skipped", new BsonDocument()).get("behavior");
        String reason = "the example queries the " + dataset.asString().getValue()
                + " sample dataset, which the tests do not load";
        return behavior != null && behavior.isString() && behavior.asString().getValue().equals(reason);
    }

    /**
     * The reference database's name: the case's with {@code _reference} after it, shortened to the server's 63-character
     * limit, with a digest of the whole name keeping it unique, when a long test class name would pass it.
     */
    static String referenceName(String database) {
        String name = database + "_reference";
        if (name.length() <= 63) {
            return name;
        }
        String digest = Integer.toHexString(database.hashCode());
        String suffix = "_ref_" + digest;
        return database.substring(0, 63 - suffix.length()) + suffix;
    }

    /**
     * Whether the scenario compares no results, and only asks the server to accept Morphia's command: its results are
     * ones the server can't reproduce, such as a random sample's. Its behavior and published checks are skipped, with
     * their reasons.
     */
    static boolean acceptsOnly(BsonDocument scenario) {
        return BsonBoolean.TRUE.equals(scenario.getDocument("comparison").get("acceptOnly"))
                && scenario.getDocument("skipped", new BsonDocument()).containsKey("behavior");
    }

    /**
     * Whether a stage reads or writes outside the case's database ({@code $out}, {@code $merge}, {@code $lookup},
     * {@code $graphLookup} or {@code $unionWith} with a {@code db}), which would make the two behavior runs share
     * state.
     */
    static boolean namesADatabase(BsonValue value) {
        if (value instanceof BsonDocument document) {
            for (var entry : document.entrySet()) {
                // A literal is data, not a stage.
                if (entry.getKey().equals("$literal")) {
                    continue;
                }
                if (NAMESPACED.contains(entry.getKey()) && entry.getValue() instanceof BsonDocument argument
                        && (argument.containsKey("db") || hasDb(argument.get("into")) || hasDb(argument.get("from")))) {
                    return true;
                }
                if (namesADatabase(entry.getValue())) {
                    return true;
                }
            }
            return false;
        }
        if (value instanceof BsonArray array) {
            return array.getValues().stream().anyMatch(OperatorCaseRunner::namesADatabase);
        }
        return false;
    }

    private static boolean hasDb(@Nullable BsonValue namespace) {
        return namespace instanceof BsonDocument document && document.containsKey("db");
    }

    private void seed(MongoDatabase database, BsonDocument collections) {
        collections.forEach((name, rows) -> {
            var target = database.getCollection(name, BsonDocument.class);
            target.drop();
            if (!rows.asArray().isEmpty()) {
                target.insertMany(rows.asArray().getValues().stream().map(BsonValue::asDocument).toList());
            }
        });
    }

    /**
     * Creates the documented indexes through {@code createIndexes}, so every option the page passes reaches the server
     * as written. An index without a name gets the shell's default, its keys and values joined by underscores.
     */
    private static void index(MongoDatabase database, BsonArray indexes) {
        for (BsonValue value : indexes) {
            BsonDocument index = value.asDocument();
            BsonDocument keys = index.getDocument("keys");
            BsonDocument spec = new BsonDocument("key", keys);
            BsonDocument options = index.getDocument("options", new BsonDocument());
            if (!options.containsKey("name")) {
                List<String> parts = new ArrayList<>();
                keys.forEach((field, order) -> {
                    parts.add(field);
                    parts.add(order.isString() ? order.asString().getValue() : String.valueOf(order.asNumber().intValue()));
                });
                spec.put("name", new BsonString(String.join("_", parts)));
            }
            spec.putAll(options);
            database.runCommand(new BsonDocument("createIndexes", index.getString("collection"))
                    .append("indexes", new BsonArray(List.of(spec))));
        }
    }

    /** {@code collections} with an {@code _id} given to each document that has none. */
    private static BsonDocument withIds(BsonDocument collections) {
        BsonDocument result = new BsonDocument();
        collections.forEach((name, rows) -> {
            BsonArray copy = new BsonArray();
            for (BsonValue row : rows.asArray()) {
                BsonDocument document = row.asDocument();
                if (document.containsKey("_id")) {
                    copy.add(document);
                } else {
                    BsonDocument identified = new BsonDocument("_id", new BsonObjectId(new ObjectId()));
                    identified.putAll(document);
                    copy.add(identified);
                }
            }
            result.put(name, copy);
        });
        return result;
    }

    private static List<BsonValue> contents(MongoDatabase database, String name) {
        return new ArrayList<>(database.getCollection(name, BsonDocument.class).find().into(new ArrayList<>()));
    }

    private BsonArray bson(List<Document> documents) {
        CodecRegistry registry = test.getDs().getCodecRegistry();
        return new Document("v", documents).toBsonDocument(BsonDocument.class, registry).getArray("v");
    }

    /** {@code values} with the top-level {@code fields} removed from each document. */
    private static List<BsonValue> without(Set<String> fields, List<? extends BsonValue> values) {
        List<BsonValue> result = new ArrayList<>();
        for (BsonValue value : values) {
            if (value instanceof BsonDocument document && !fields.isEmpty()) {
                BsonDocument copy = document.clone();
                fields.forEach(copy::remove);
                result.add(copy);
            } else {
                result.add(value);
            }
        }
        return result;
    }

    private static String json(List<? extends BsonValue> values) {
        return new BsonDocument("v", new BsonArray(new ArrayList<>(values))).toJson(JSON);
    }
}
