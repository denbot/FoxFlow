plugins {
    `java-gradle-plugin`
}

java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

gradlePlugin {
    plugins {
        create("featureSuites") {
            id = "bot.den.feature-suites"
            implementationClass = "bot.den.gradle.FeatureSuitesPlugin"
        }
    }
}
