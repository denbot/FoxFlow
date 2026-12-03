package bot.den.gradle;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.plugins.JavaPlugin;

/**
 * Adds the {@code featureSuites} extension. Declare features and the rules between them, then call
 * {@code generate()} to create one test suite per valid combination of features.
 */
public class FeatureSuitesPlugin implements Plugin<Project> {
    @Override
    public void apply(Project project) {
        project.getPluginManager().apply(JavaPlugin.class);
        project.getExtensions().create("featureSuites", FeatureSuitesExtension.class, project);
    }
}
