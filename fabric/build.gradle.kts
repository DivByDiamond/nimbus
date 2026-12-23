import java.util.Properties
import org.gradle.api.tasks.bundling.AbstractArchiveTask

plugins {
    `java-library`
    id("fabric-loom") version "1.17.21"
}

val modId = providers.gradleProperty("mod_id").get()
val modName = providers.gradleProperty("mod_name").get()
val modVersion = providers.gradleProperty("mod_version").get()
val modLicense = providers.gradleProperty("mod_license").get()
val modAuthors = providers.gradleProperty("mod_authors").get()
val modDescription = providers.gradleProperty("mod_description").get()
val mc = providers.gradleProperty("mc").orElse("1.21.1").get()
val vp = Properties().apply {
    rootProject.file("gradle/versions/$mc.properties").inputStream().use { load(it) }
}
val fabricLoader = vp.getProperty("fabric_loader")
val fabricApi = vp.getProperty("fabric_api")
val fabricMcRange = vp.getProperty("fabric_mc_range")
val javaVersion = vp.getProperty("java_version").toInt()

group = providers.gradleProperty("mod_group_id").get()
version = modVersion
base.archivesName.set("$modId-$modVersion+mc$mc-fabric")

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion))
    withSourcesJar()
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
}

loom {
    runs {
        named("client") {
            // One shared, ignored game folder for every loader and version, with a ready test world.
            runDir("../run")
        }
    }
    mods {
        register(modId) {
            sourceSet(sourceSets.main.get())
        }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$mc")
    mappings(loom.officialMojangMappings())
    modImplementation("net.fabricmc:fabric-loader:$fabricLoader")
    modImplementation("net.fabricmc.fabric-api:fabric-api:$fabricApi")
}

val mergeJava = tasks.register<Sync>("mergeJava") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(layout.projectDirectory.dir("src/$mc/java"))
    from(layout.projectDirectory.dir("src/main/java"))
    from(rootProject.layout.projectDirectory.dir("common/src/$mc/java"))
    from(rootProject.layout.projectDirectory.dir("common/src/main/java"))
    from(rootProject.layout.projectDirectory.dir("core/src/main/java"))
    into(layout.buildDirectory.dir("generated/merged/java"))
}

val templateProps = mapOf(
    "mod_id" to modId,
    "mod_name" to modName,
    "mod_version" to modVersion,
    "mod_license" to modLicense,
    "mod_authors" to modAuthors,
    "mod_description" to modDescription,
    "fabric_loader" to fabricLoader,
    "fabric_mc_range" to fabricMcRange,
    "java_version" to javaVersion.toString(),
)

val generateFabricMetadata = tasks.register<ProcessResources>("generateFabricMetadata") {
    inputs.properties(templateProps)
    expand(templateProps)
    from(layout.projectDirectory.dir("src/main/templates"))
    into(layout.buildDirectory.dir("generated/fabricMetadata"))
}

sourceSets.main {
    java.setSrcDirs(emptyList<String>())
    java.srcDir(layout.buildDirectory.dir("generated/merged/java"))
    resources.setSrcDirs(emptyList<String>())
}

tasks.named<JavaCompile>("compileJava") {
    dependsOn(mergeJava)
    options.encoding = "UTF-8"
    options.release.set(javaVersion)
}

tasks.named("sourcesJar") { dependsOn(mergeJava) }

tasks.processResources {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(layout.projectDirectory.dir("src/$mc/resources"))
    from(layout.projectDirectory.dir("src/main/resources"))
    from(rootProject.layout.projectDirectory.dir("common/src/$mc/resources"))
    from(rootProject.layout.projectDirectory.dir("common/src/main/resources"))
    from(generateFabricMetadata)
    from(rootProject.file("assets/icon.png"))
}

tasks.withType<AbstractArchiveTask>().configureEach {
    archiveVersion.set("")
}
