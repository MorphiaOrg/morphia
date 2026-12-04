package util.operators;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;

/**
 * Generates the operator reference data the docs render as the operator tables, from the operator tags in core's
 * javadoc. The file is written where core's javadoc configuration picks it up, so it ships in the javadoc jar the docs
 * build already downloads.
 */
@Mojo(name = "operator-data", defaultPhase = LifecyclePhase.PROCESS_RESOURCES, threadSafe = true)
public class OperatorData extends AbstractMojo {
    /** The property the git-commit-id plugin's {@code revision} goal sets to the full commit id. */
    static final String COMMIT_PROPERTY = "git.commit.id";

    @Parameter(defaultValue = "${project}", required = true, readonly = true)
    private MavenProject project;

    @Parameter(defaultValue = "${project.build.sourceDirectory}", required = true)
    private File sourceDirectory;

    @Parameter(defaultValue = "${maven.multiModuleProjectDirectory}", required = true)
    private File rootDirectory;

    @Parameter(defaultValue = "${maven.multiModuleProjectDirectory}/audits/catalog/scenario-plan.json", required = true)
    private File scenarioPlan;

    @Parameter(defaultValue = "${project.build.directory}/generated-javadoc/resources/operators.json", required = true)
    private File outputFile;

    /** Creates a new Mojo instance. */
    public OperatorData() {
    }

    @Override
    public void execute() throws MojoExecutionException {
        String commit = project.getProperties().getProperty(COMMIT_PROPERTY, "").trim();
        if (commit.isEmpty()) {
            throw new MojoExecutionException(COMMIT_PROPERTY + " isn't set: the operator data links tests at the commit being "
                    + "built, so run the git-commit-id plugin's revision goal first, from a git checkout");
        }
        try (InputStream overrides = getClass().getResourceAsStream("operator-overrides.json")) {
            SourceScanner scanner = new SourceScanner();
            List<TagUse> uses = scanner.scan(sourceDirectory.toPath());
            OperatorCatalog catalog = new OperatorCatalog(scenarioPlan.toPath(), overrides, rootDirectory.toPath());
            String content = catalog.build(uses, project.getVersion(), commit);

            List<String> errors = new ArrayList<>(scanner.errors());
            errors.addAll(catalog.errors());
            if (!errors.isEmpty()) {
                throw new MojoExecutionException("The operator reference data has problems:\n  " + String.join("\n  ", errors));
            }
            OperatorCatalog.write(content, outputFile.toPath());
            getLog().info("Wrote " + outputFile);
        } catch (IOException e) {
            throw new MojoExecutionException("Could not generate the operator reference data", e);
        }
    }
}
