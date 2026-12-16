plugins { java }
allprojects {
    group = "org.powertodium"
    version = "0.2.0-SNAPSHOT"
    repositories {
        mavenCentral()
        maven("https://repo.opencollab.dev/maven-snapshots/")
    }
}
subprojects {
    apply(plugin = "java")
    extensions.configure<JavaPluginExtension> {
        toolchain { languageVersion.set(JavaLanguageVersion.of(25)) }
    }
    tasks.withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(25)
    }
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
    dependencies { "testImplementation"("org.junit.jupiter:junit-jupiter:5.12.2") }
}
