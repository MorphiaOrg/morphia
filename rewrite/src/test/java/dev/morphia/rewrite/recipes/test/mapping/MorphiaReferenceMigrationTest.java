package dev.morphia.rewrite.recipes.test.mapping;

import dev.morphia.rewrite.recipes.mapping.MorphiaReferenceMigration;
import dev.morphia.rewrite.recipes.test.MorphiaRewriteTest;

import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.openrewrite.Recipe;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.TypeValidation;

import static org.openrewrite.java.Assertions.java;

class MorphiaReferenceMigrationTest extends MorphiaRewriteTest {
    @NotNull
    @Override
    protected Recipe getRecipe() {
        return new MorphiaReferenceMigration();
    }

    @Override
    public void defaults(RecipeSpec spec) {
        super.defaults(spec);
        // the unwrapped declarations keep MorphiaReference's type, which 3.0 doesn't have
        spec.afterTypeValidationOptions(TypeValidation.none());
    }

    @Test
    void unwrapsFieldsParametersAndCalls() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.Datastore;
                        import dev.morphia.annotations.Entity;
                        import dev.morphia.mapping.experimental.MorphiaReference;

                        import java.util.List;

                        @Entity
                        public class Book {
                            private MorphiaReference<Author> author;
                            private MorphiaReference<List<Author>> editors;

                            public Author getAuthor() {
                                return author.get();
                            }

                            public void setAuthor(Datastore datastore, Author author) {
                                this.author = MorphiaReference.wrap(datastore, author);
                            }

                            public MorphiaReference<List<Author>> getEditors() {
                                return editors;
                            }

                            public void setEditors(MorphiaReference<List<Author>> editors) {
                                this.editors = editors;
                            }
                        }
                        """,
                //language=java
                """
                        import dev.morphia.Datastore;
                        import dev.morphia.annotations.Entity;
                        import dev.morphia.annotations.Reference;

                        import java.util.List;

                        @Entity
                        public class Book {
                            @Reference(idOnly = true, lazy = true)
                            private Author author;
                            @Reference(idOnly = true, lazy = true)
                            private List<Author> editors;

                            public Author getAuthor() {
                                return author;
                            }

                            public void setAuthor(Datastore datastore, Author author) {
                                this.author = author;
                            }

                            public List<Author> getEditors() {
                                return editors;
                            }

                            public void setEditors(List<Author> editors) {
                                this.editors = editors;
                            }
                        }
                        """),
                java(
                        //language=java
                        """
                                import dev.morphia.annotations.Entity;

                                @Entity
                                public class Author {
                                }
                                """));
    }

    @Test
    void unwrapsAStaticallyImportedWrap() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.Datastore;
                        import dev.morphia.mapping.experimental.MorphiaReference;

                        import static dev.morphia.mapping.experimental.MorphiaReference.wrap;

                        public class Library {
                            public MorphiaReference<String> of(Datastore datastore, String value) {
                                return wrap(datastore, value);
                            }
                        }
                        """,
                //language=java
                """
                        import dev.morphia.Datastore;

                        public class Library {
                            public String of(Datastore datastore, String value) {
                                return value;
                            }
                        }
                        """));
    }

    @Test
    void marksWhatItCannotMigrate() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.mapping.experimental.MorphiaReference;

                        import java.util.List;

                        public class Holder {
                            private List<MorphiaReference<String>> references;
                            private MorphiaReference<String> reference;

                            public boolean loaded() {
                                return reference.isResolved();
                            }
                        }
                        """,
                //language=java
                """
                        import dev.morphia.annotations.Reference;
                        import dev.morphia.mapping.experimental.MorphiaReference;

                        import java.util.List;

                        public class Holder {
                            private List</*~~(MorphiaReference was removed in 3.0: use the referenced type with @Reference(idOnly = true, lazy = true) on the property instead)~~>*/MorphiaReference<String>> references;
                            @Reference(idOnly = true)
                            private String reference;

                            public boolean loaded() {
                                return /*~~(isResolved() was removed with MorphiaReference in 3.0: the property now holds the referenced entity itself)~~>*/reference.isResolved();
                            }
                        }
                        """));
    }

    // a lazy proxy subclasses the type from a class loader of its own, so only a public, non-final class with a public or
    // protected no-argument constructor, such as Book's Author above, keeps lazy: these package-private classes don't
    @Test
    void choosesTheAnnotationForTheReferencedType() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.mapping.experimental.MorphiaReference;

                        import java.util.Collection;
                        import java.util.List;

                        public class Holder {
                            private MorphiaReference<Shape> shape;
                            private MorphiaReference<List<Shape>> shapes;
                            private MorphiaReference<Circle> circle;
                            private MorphiaReference<Square> square;
                            private MorphiaReference<Triangle> triangle;
                            private MorphiaReference<Polygon> polygon;
                            private MorphiaReference<Collection<Square>> squares;
                        }

                        interface Shape {
                        }

                        final class Circle implements Shape {
                        }

                        class Square implements Shape {
                        }

                        class Triangle implements Shape {
                            Triangle() {
                            }
                        }

                        abstract class Polygon implements Shape {
                            Polygon(int sides) {
                            }
                        }
                        """,
                //language=java
                """
                        import dev.morphia.annotations.Reference;
                        import dev.morphia.mapping.experimental.MorphiaReference;

                        import java.util.Collection;
                        import java.util.List;

                        public class Holder {
                            @Reference(lazy = true)
                            private Shape shape;
                            @Reference(lazy = true)
                            private List<Shape> shapes;
                            @Reference(idOnly = true)
                            private Circle circle;
                            @Reference(idOnly = true)
                            private Square square;
                            @Reference(idOnly = true)
                            private Triangle triangle;
                            @Reference
                            private Polygon polygon;
                            /*~~(MorphiaReference was removed in 3.0: declare this as a List, Set or Map of the referenced type with @Reference(idOnly = true, lazy = true), which 3.0 loads; it loads any other collection as a single reference)~~>*/private MorphiaReference<Collection<Square>> squares;
                        }

                        interface Shape {
                        }

                        final class Circle implements Shape {
                        }

                        class Square implements Shape {
                        }

                        class Triangle implements Shape {
                            Triangle() {
                            }
                        }

                        abstract class Polygon implements Shape {
                            Polygon(int sides) {
                            }
                        }
                        """));
    }

    @Test
    void marksCallsItCannotUnwrap() {
        rewriteRun(java(
                //language=java
                """
                        import dev.morphia.Datastore;
                        import dev.morphia.annotations.Reference;
                        import dev.morphia.mapping.experimental.MorphiaReference;

                        import java.util.function.Supplier;

                        public class Library {
                            private MorphiaReference<Author> author;
                            @Reference
                            private MorphiaReference<Author> annotated;
                            private MorphiaReference raw;

                            public void load(boolean ready) {
                                author.get();
                                if (ready) author.get();
                                Runnable loader = () -> author.get();
                                MorphiaReference.wrap(getDatastore(), author.get());
                            }

                            public String pick(boolean first, Author a, Author b) {
                                return MorphiaReference.wrap(getDatastore(), first ? a : b).get().toString();
                            }

                            public String name() {
                                return author.get().name;
                            }

                            public Supplier<Author> loader() {
                                return author::get;
                            }

                            public void set(Author value) {
                                author = MorphiaReference.wrap(connect(), value);
                            }

                            public void replace(Author value) {
                                author = MorphiaReference.wrap(getDatastore(), value);
                            }

                            private Datastore connect() {
                                return null;
                            }

                            private Datastore getDatastore() {
                                return null;
                            }
                        }

                        class Author {
                            String name;
                        }
                        """,
                //language=java
                """
                        import dev.morphia.Datastore;
                        import dev.morphia.annotations.Reference;
                        import dev.morphia.mapping.experimental.MorphiaReference;

                        import java.util.function.Supplier;

                        public class Library {
                            @Reference(idOnly = true)
                            private Author author;
                            /*~~(MorphiaReference was removed in 3.0: set idOnly and lazy on this @Reference to keep how MorphiaReference stored and loaded it)~~>*/@Reference
                            private Author annotated;
                            /*~~(MorphiaReference was removed in 3.0: declare the referenced type with @Reference(idOnly = true, lazy = true) instead of the raw type)~~>*/private MorphiaReference raw;

                            public void load(boolean ready) {
                                /*~~(MorphiaReference was removed in 3.0: the property now holds the entity, or a proxy that loads it when one of its methods is called)~~>*/author.get();
                                if (ready) /*~~(MorphiaReference was removed in 3.0: the property now holds the entity, or a proxy that loads it when one of its methods is called)~~>*/author.get();
                                Runnable loader = () -> /*~~(MorphiaReference was removed in 3.0: the property now holds the entity, or a proxy that loads it when one of its methods is called)~~>*/author.get();
                                /*~~(MorphiaReference was removed in 3.0: assign the value itself, keeping whatever evaluating the datastore argument does)~~>*/MorphiaReference.wrap(getDatastore(), author);
                            }

                            public String pick(boolean first, Author a, Author b) {
                                return (first ? a : b).toString();
                            }

                            public String name() {
                                return /*~~(MorphiaReference was removed in 3.0: the property now holds the entity, or a proxy that loads it when one of its methods is called)~~>*/author.get().name;
                            }

                            public Supplier<Author> loader() {
                                return /*~~(MorphiaReference was removed in 3.0: replace this method reference, since the property now holds the referenced entity itself)~~>*/author::get;
                            }

                            public void set(Author value) {
                                author = /*~~(MorphiaReference was removed in 3.0: assign the value itself, keeping whatever evaluating the datastore argument does)~~>*/MorphiaReference.wrap(connect(), value);
                            }

                            public void replace(Author value) {
                                author = value;
                            }

                            private Datastore connect() {
                                return null;
                            }

                            private Datastore getDatastore() {
                                return null;
                            }
                        }

                        class Author {
                            String name;
                        }
                                                """));
    }
}
