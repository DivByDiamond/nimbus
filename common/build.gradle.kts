import java.util.Properties
import org.gradle.api.tasks.bundling.AbstractArchiveTask
import net.fabricmc.loom.api.LoomGradleExtensionAPI

buildscript {
    repositories {
        maven("https://maven.fabricmc.net/")
        mavenCentral()
        gradlePluginPortal()
    }
    dependencies {
        classpath("net.fabricmc:fabric-loom:1.17.21")
    }
}

plugins {
    `java-library`
}

val modId = providers.gradleProperty("mod_id").get()
val modVersion = providers.gradleProperty("mod_version").get()
val mc = providers.gradleProperty("mc").orElse("1.21.1").get()
val vp = Properties().apply {
    rootProject.file("gradle/versions/$mc.properties").inputStream().use { load(it) }
}
val fabricLoader = vp.getProperty("fabric_loader")
val javaVersion = vp.getProperty("java_version").toInt()
val modernFabric = vp.getProperty("fabric_plugin") == "net.fabricmc.fabric-loom"
// Source folders layered over src/main, most specific first: the version itself, then the groups it belongs to.
val layers = listOf(mc) + vp.getProperty("overlays", "").split(",").filter { it.isNotBlank() }

apply(plugin = if (modernFabric) "net.fabricmc.fabric-loom" else "fabric-loom")

group = providers.gradleProperty("mod_group_id").get()
version = modVersion
base.archivesName.set("$modId-$modVersion+mc$mc-common")

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion))
}

repositories {
    mavenCentral()
    maven("https://api.modrinth.com/maven") { content { includeGroup("maven.modrinth") } }
    maven("https://maven.fabricmc.net/")
}

dependencies {
    add("implementation", project(":core"))
    add("minecraft", "com.mojang:minecraft:$mc")
    if (!modernFabric) {
        add("mappings", project.extensions.getByType(LoomGradleExtensionAPI::class.java).officialMojangMappings())
    }
    add("compileOnly", "net.fabricmc:fabric-loader:$fabricLoader")
    add("compileOnly", "org.jetbrains:annotations:24.1.0")
    add("compileOnly", "maven.modrinth:distanthorizons:${providers.gradleProperty("dh_api_version").get()}") { isTransitive = false }
    add("compileOnly", "net.fabricmc:sponge-mixin:0.16.4+mixin.0.8.7")
    add("testImplementation", platform("org.junit:junit-bom:5.11.4"))
    add("testImplementation", "org.junit.jupiter:junit-jupiter")
    add("testRuntimeOnly", "org.junit.platform:junit-platform-launcher")
}

val mergeJava = tasks.register<Sync>("mergeJava") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    layers.forEach { from(layout.projectDirectory.dir("src/$it/java")) }
    from(layout.projectDirectory.dir("src/main/java"))
    into(layout.buildDirectory.dir("generated/merged/java"))
}

sourceSets.main {
    java.setSrcDirs(emptyList<String>())
    java.srcDir(layout.buildDirectory.dir("generated/merged/java"))
    resources.setSrcDirs(emptyList<String>())
    layers.forEach { resources.srcDir(layout.projectDirectory.dir("src/$it/resources")) }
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
