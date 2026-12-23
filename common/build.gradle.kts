import java.util.Properties
import org.gradle.api.tasks.bundling.AbstractArchiveTask

plugins {
    `java-library`
    id("fabric-loom") version "1.17.21"
}

val modId = providers.gradleProperty("mod_id").get()
val modVersion = providers.gradleProperty("mod_version").get()
val mc = providers.gradleProperty("mc").orElse("1.21.1").get()
val vp = Properties().apply {
    rootProject.file("gradle/versions/$mc.properties").inputStream().use { load(it) }
}
val fabricLoader = vp.getProperty("fabric_loader")
val javaVersion = vp.getProperty("java_version").toInt()

group = providers.gradleProperty("mod_group_id").get()
version = modVersion
base.archivesName.set("$modId-$modVersion+mc$mc-common")

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion))
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
}

dependencies {
    implementation(project(":core"))
    minecraft("com.mojang:minecraft:$mc")
    mappings(loom.officialMojangMappings())
    compileOnly("net.fabricmc:fabric-loader:$fabricLoader")
    compileOnly("org.jetbrains:annotations:24.1.0")
    compileOnly("net.fabricmc:sponge-mixin:0.16.4+mixin.0.8.7")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val mergeJava = tasks.register<Sync>("mergeJava") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(layout.projectDirectory.dir("src/$mc/java"))
    from(layout.projectDirectory.dir("src/main/java"))
    into(layout.buildDirectory.dir("generated/merged/java"))
}

sourceSets.main {
    java.setSrcDirs(emptyList<String>())
    java.srcDir(layout.buildDirectory.dir("generated/merged/java"))
    resources.setSrcDirs(emptyList<String>())
    resources.srcDir(layout.projectDirectory.dir("src/$mc/resources"))
    resources.srcDir(layout.projectDirectory.dir("src/main/resources"))
}

tasks.named<JavaCompile>("compileJava") {
    dependsOn(mergeJava)
    options.encoding = "UTF-8"
    options.release.set(javaVersion)
}

tasks.processResources {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

tasks.test {
    useJUnitPlatform()
}

tasks.withType<AbstractArchiveTask>().configureEach {
    archiveVersion.set("")
}
