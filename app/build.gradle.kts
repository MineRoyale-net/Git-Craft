plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
}

group = "org.yuemi"
version = "1.1.5"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
    implementation("org.eclipse.jgit:org.eclipse.jgit:7.8.0.202609011348-r")
    implementation("com.h2database:h2:2.5.252")
    implementation("org.bstats:bstats-bukkit:3.2.1")
    testImplementation(libs.junit)
}

// Disable default JAR task
tasks.jar {
    enabled = false
}

// Configure shadowJar
tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    archiveBaseName.set("Git-Craft")
    archiveClassifier.set("")
    archiveVersion.set("")
    relocate("org.bstats", "org.yuemi.libs.bstats")
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
}

// Make build depend on shadowJar
tasks.named("build") {
    dependsOn("shadowJar")
}
