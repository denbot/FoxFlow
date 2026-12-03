package bot.den.gradle;

import org.gradle.api.plugins.jvm.JvmTestSuite;
import org.gradle.api.tasks.SourceSet;

import java.util.List;

/**
 * One generated test suite: a valid combination of features.
 */
public class FeatureSuite {
    private final String name;
    private final List<String> features;
    private final SourceSet mainSourceSet;
    private final JvmTestSuite testSuite;

    FeatureSuite(String name, List<String> features, SourceSet mainSourceSet, JvmTestSuite testSuite) {
        this.name = name;
        this.features = features;
        this.mainSourceSet = mainSourceSet;
        this.testSuite = testSuite;
    }

    /** The joined feature names, e.g. {@code None_WPILib}. The source sets are {@code main<name>} and {@code test<name>}. */
    public String getName() {
        return name;
    }

    /** The active features, in declaration order. */
    public List<String> getFeatures() {
        return features;
    }

    public SourceSet getMainSourceSet() {
        return mainSourceSet;
    }

    public JvmTestSuite getTestSuite() {
        return testSuite;
    }

    public SourceSet getTestSourceSet() {
        return testSuite.getSources();
    }
}
