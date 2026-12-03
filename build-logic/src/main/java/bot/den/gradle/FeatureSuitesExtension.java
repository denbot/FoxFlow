package bot.den.gradle;

import org.gradle.api.DomainObjectSet;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.artifacts.ConfigurationContainer;
import org.gradle.api.plugins.jvm.JvmTestSuite;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.testing.base.TestingExtension;

import javax.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public class FeatureSuitesExtension {
    private final Project project;
    private final List<String> features = new ArrayList<>();
    private final List<Predicate<Set<String>>> rules = new ArrayList<>();
    private final DomainObjectSet<FeatureSuite> suites;
    private boolean generated = false;

    @Inject
    public FeatureSuitesExtension(Project project) {
        this.project = project;
        this.suites = project.getObjects().domainObjectSet(FeatureSuite.class);
    }

    /**
     * The generated suites. Use {@code suites.all { }} to configure each one; it also applies to suites generated
     * after the call.
     */
    public DomainObjectSet<FeatureSuite> getSuites() {
        return suites;
    }

    /**
     * Declares a feature. Its sources live in {@code src/main<name>} and {@code src/test<name>}, and its dependencies go in the
     * {@code feature<name>Implementation} configuration, which is created immediately.
     */
    public void feature(String name) {
        checkNotGenerated("feature");
        if (features.contains(name)) {
            throw new GradleException("Feature '" + name + "' is already declared");
        }
        features.add(name);
        project.getConfigurations().dependencyScope(featureImplementation(name));
    }

    /** Exactly one of the given features must be active in every suite. */
    public void exactlyOneOf(String... names) {
        checkNotGenerated("exactlyOneOf");
        List<String> group = List.of(names);
        group.forEach(this::checkDeclared);
        rules.add(active -> group.stream().filter(active::contains).count() == 1);
    }

    /** Whenever {@code feature} is active, every one of {@code required} must be active too. */
    public void requires(String feature, String... required) {
        checkNotGenerated("requires");
        checkDeclared(feature);
        List<String> group = List.of(required);
        group.forEach(this::checkDeclared);
        rules.add(active -> !active.contains(feature) || active.containsAll(group));
    }

    /** Creates one test suite per combination of features that passes every rule. */
    public void generate() {
        checkNotGenerated("generate");
        generated = true;

        List<List<String>> combinations = validCombinations();
        if (combinations.isEmpty()) {
            throw new GradleException("No combination of features " + features + " satisfies the rules");
        }

        SourceSetContainer sourceSets = project.getExtensions().getByType(SourceSetContainer.class);
        SourceSet main = sourceSets.getByName(SourceSet.MAIN_SOURCE_SET_NAME);
        SourceSet test = sourceSets.getByName(SourceSet.TEST_SOURCE_SET_NAME);

        // The shared main and test sources are compiled by each suite instead
        main.getJava().setSrcDirs(List.of());
        main.getResources().setSrcDirs(List.of());
        test.getJava().setSrcDirs(List.of());
        test.getResources().setSrcDirs(List.of());

        TestingExtension testing = project.getExtensions().getByType(TestingExtension.class);
        ConfigurationContainer configurations = project.getConfigurations();

        for (List<String> combination : combinations) {
            String name = String.join("_", combination);
            String suiteName = "test" + name;

            // main<name>: src/main + src/main<Feature>, compiled normally (annotation processors included)
            SourceSet mainSources = sourceSets.create("main" + name, sources -> {
                sources.getJava().setSrcDirs(sourceDirs("main", combination, "java"));
                sources.getResources().setSrcDirs(sourceDirs("main", combination, "resources"));
            });
            extend(configurations, mainSources.getImplementationConfigurationName(), main.getImplementationConfigurationName());
            extend(configurations, mainSources.getCompileOnlyConfigurationName(), main.getCompileOnlyConfigurationName());
            extend(configurations, mainSources.getRuntimeOnlyConfigurationName(), main.getRuntimeOnlyConfigurationName());
            extend(configurations, mainSources.getAnnotationProcessorConfigurationName(), main.getAnnotationProcessorConfigurationName());
            for (String feature : combination) {
                extend(configurations, mainSources.getImplementationConfigurationName(), featureImplementation(feature));
            }

            // test<name>: src/test + src/test<Feature>, compiled against main<name>
            JvmTestSuite testSuite = testing.getSuites().create(suiteName, JvmTestSuite.class, suite -> {
                SourceSet sources = suite.getSources();
                sources.getJava().setSrcDirs(sourceDirs("test", combination, "java"));
                sources.getResources().setSrcDirs(sourceDirs("test", combination, "resources"));
                sources.setCompileClasspath(sources.getCompileClasspath().plus(mainSources.getOutput()));
                sources.setRuntimeClasspath(sources.getRuntimeClasspath().plus(mainSources.getOutput()));

                suite.getTargets().configureEach(target -> target.getTestTask().configure(task ->
                        task.setDescription("Runs the tests against: " + String.join(", ", combination) + ".")));
            });

            SourceSet testSources = testSuite.getSources();
            extend(configurations, testSources.getImplementationConfigurationName(), test.getImplementationConfigurationName());
            extend(configurations, testSources.getImplementationConfigurationName(), mainSources.getImplementationConfigurationName());
            extend(configurations, testSources.getRuntimeOnlyConfigurationName(), test.getRuntimeOnlyConfigurationName());
            extend(configurations, testSources.getRuntimeOnlyConfigurationName(), mainSources.getRuntimeOnlyConfigurationName());

            project.getTasks().named("test").configure(task -> task.dependsOn(suiteName));

            suites.add(new FeatureSuite(name, combination, mainSources, testSuite));
        }
    }

    private static void extend(ConfigurationContainer configurations, String configuration, String parent) {
        configurations.named(configuration).configure(c -> c.extendsFrom(configurations.getByName(parent)));
    }

    private List<List<String>> validCombinations() {
        List<List<String>> result = new ArrayList<>();
        for (int mask = 1; mask < (1 << features.size()); mask++) {
            List<String> combination = new ArrayList<>();
            for (int i = 0; i < features.size(); i++) {
                if ((mask & (1 << i)) != 0) {
                    combination.add(features.get(i));
                }
            }
            Set<String> active = Set.copyOf(combination);
            if (rules.stream().allMatch(rule -> rule.test(active))) {
                result.add(List.copyOf(combination));
            }
        }
        return result;
    }

    private static List<String> sourceDirs(String prefix, List<String> combination, String type) {
        List<String> dirs = new ArrayList<>();
        dirs.add("src/" + prefix + "/" + type);
        for (String feature : combination) {
            dirs.add("src/" + prefix + feature + "/" + type);
        }
        return dirs;
    }

    private static String featureImplementation(String feature) {
        return "feature" + feature + "Implementation";
    }

    private void checkDeclared(String feature) {
        if (!features.contains(feature)) {
            throw new GradleException("Feature '" + feature + "' has not been declared");
        }
    }

    private void checkNotGenerated(String method) {
        if (generated) {
            throw new GradleException("featureSuites." + method + "() cannot be called after generate()");
        }
    }
}
