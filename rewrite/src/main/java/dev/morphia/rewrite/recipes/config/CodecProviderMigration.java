package dev.morphia.rewrite.recipes.config;

import java.util.List;

import dev.morphia.rewrite.recipes.MultiMethodMatcher;

import org.jetbrains.annotations.NotNull;
import org.openrewrite.Cursor;
import org.openrewrite.ExecutionContext;
import org.openrewrite.NlsRewrite.Description;
import org.openrewrite.NlsRewrite.DisplayName;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.tree.J.MethodInvocation;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.JavaType.Method;

import static dev.morphia.rewrite.recipes.RewriteUtils.isKotlin;
import static dev.morphia.rewrite.recipes.RewriteUtils.methodMatcher;
import static dev.morphia.rewrite.recipes.RewriteUtils.template;

/**
 * An OpenRewrite recipe that replaces {@code codecProvider(provider)}, which took a single provider, with
 * {@code codecProviders(List.of(provider))}.
 */
public class CodecProviderMigration extends Recipe {
    /** Creates a new instance. */
    public CodecProviderMigration() {
    }

    private static final String CODEC_PROVIDER = "org.bson.codecs.configuration.CodecProvider";

    // the builder's calls too: MorphiaConfigMigration keeps them as they are, typed on MapperOptions.Builder, which its
    // ChangeType then renames to MorphiaConfig.Builder
    private static final MethodMatcher CODEC_PROVIDER_SETTER = new MultiMethodMatcher(
            methodMatcher("dev.morphia.config.MorphiaConfig", "codecProvider(%s)".formatted(CODEC_PROVIDER)),
            methodMatcher("dev.morphia.config.MorphiaConfig.Builder", "codecProvider(%s)".formatted(CODEC_PROVIDER)),
            methodMatcher("dev.morphia.mapping.MapperOptions.Builder", "codecProvider(%s)".formatted(CODEC_PROVIDER)));

    @NotNull
    @Override
    public @DisplayName String getDisplayName() {
        return "Replace codecProvider(CodecProvider) with codecProviders(List)";
    }

    @NotNull
    @Override
    public @Description String getDescription() {
        return "Wraps the provider passed to the removed codecProvider(CodecProvider) in a list and passes it to codecProviders.";
    }

    @NotNull
    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return new JavaIsoVisitor<>() {
            @Override
            public MethodInvocation visitMethodInvocation(MethodInvocation method, ExecutionContext executionContext) {
                MethodInvocation invocation = super.visitMethodInvocation(method, executionContext);
                if (!CODEC_PROVIDER_SETTER.matches(invocation)) {
                    return invocation;
                }
                MethodInvocation updated = template(getCursor(), "listOf(#{any()})", "List.of(#{any()})", List.class.getName())
                        .apply(new Cursor(getCursor().getParentOrThrow(), invocation),
                                invocation.getCoordinates().replaceArguments(),
                                invocation.getArguments().get(0));
                if (!isKotlin(getCursor())) {
                    maybeAddImport(List.class.getName(), false);
                }
                Method type = invocation.getMethodType();
                if (type == null) {
                    return updated.withName(updated.getName().withSimpleName("codecProviders"));
                }
                Method newType = type.withName("codecProviders")
                        .withParameterTypes(List.of(JavaType.buildType(List.class.getName())))
                        .withParameterNames(List.of("value"));
                return updated
                        .withName(updated.getName().withSimpleName("codecProviders").withType(newType))
                        .withMethodType(newType);
            }
        };
    }
}
