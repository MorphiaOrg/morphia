package dev.morphia.rewrite.recipes.test.mapping.kotlin;

import dev.morphia.rewrite.recipes.mapping.MorphiaReferenceMigration;
import dev.morphia.rewrite.recipes.test.KotlinRewriteTest;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.openrewrite.Recipe;

import static org.openrewrite.kotlin.Assertions.kotlin;

/**
 * In Kotlin the recipe only marks each use of {@code MorphiaReference}.
 */
class KotlinMorphiaReferenceMigrationTest extends KotlinRewriteTest {
    private static final String MARK = "/*~~(MorphiaReference was removed in 3.0: use the referenced type with "
            + "@Reference(idOnly = true, lazy = true) on the property instead)~~>*/";

    @NotNull
    @Override
    protected Recipe getRecipe() {
        return new MorphiaReferenceMigration();
    }

    @Test
    void unwrapsFieldsParametersAndCalls() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.Datastore
                        import dev.morphia.mapping.experimental.MorphiaReference

                        class Book {
                            var author: MorphiaReference<String>? = null

                            fun author(): String? = author?.get()

                            fun author(datastore: Datastore, value: String) {
                                author = MorphiaReference.wrap(datastore, value)
                            }
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.Datastore
                        import dev.morphia.mapping.experimental.MorphiaReference

                        class Book {
                            var author: %sMorphiaReference<String>? = null

                            fun author(): String? = %sauthor?.get()

                            fun author(datastore: Datastore, value: String) {
                                author = %sMorphiaReference.wrap(datastore, value)
                            }
                        }
                        """.formatted(MARK, MARK, MARK)));
    }

    @Test
    void unwrapsAStaticallyImportedWrap() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.Datastore
                        import dev.morphia.mapping.experimental.MorphiaReference.wrap

                        class Library {
                            fun of(datastore: Datastore, value: String) = wrap(datastore, value)
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.Datastore
                        import dev.morphia.mapping.experimental.MorphiaReference.wrap

                        class Library {
                            fun of(datastore: Datastore, value: String) = %swrap(datastore, value)
                        }
                        """.formatted(MARK)));
    }

    @Test
    void marksWhatItCannotMigrate() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.mapping.experimental.MorphiaReference

                        class Holder {
                            var references: List<MorphiaReference<String>> = listOf()

                            fun loaded(reference: MorphiaReference<String>) = reference.isResolved
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.mapping.experimental.MorphiaReference

                        class Holder {
                            var references: List<%sMorphiaReference<String>> = listOf()

                            fun loaded(reference: %sMorphiaReference<String>) = reference.isResolved
                        }
                        """.formatted(MARK, MARK)));
    }

    @Test
    void choosesTheAnnotationForTheReferencedType() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.mapping.experimental.MorphiaReference

                        interface Shape

                        class Holder {
                            var shape: MorphiaReference<Shape>? = null
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.mapping.experimental.MorphiaReference

                        interface Shape

                        class Holder {
                            var shape: %sMorphiaReference<Shape>? = null
                        }
                        """.formatted(MARK)));
    }

    @Test
    void marksCallsItCannotUnwrap() {
        rewriteRun(kotlin(
                //language=kotlin
                """
                        import dev.morphia.mapping.experimental.MorphiaReference

                        class Library(private val author: MorphiaReference<String>) {
                            fun loader(): () -> String = author::get
                        }
                        """,
                //language=kotlin
                """
                        import dev.morphia.mapping.experimental.MorphiaReference

                        class Library(private val author: %sMorphiaReference<String>) {
                            fun loader(): () -> String = /*~~(MorphiaReference was removed in 3.0: replace this method reference, since the property now holds the referenced entity itself)~~>*/author::get
                        }
                        """
                        .formatted(MARK)));
    }
}
