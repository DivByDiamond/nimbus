import java.util.Properties
import org.gradle.api.tasks.bundling.AbstractArchiveTask
import net.neoforged.moddevgradle.legacyforge.dsl.LegacyForgeExtension
import net.neoforged.moddevgradle.legacyforge.dsl.MixinExtension

plugins {
    `java-library`
    id("net.neoforged.moddev.legacyforge") version "2.0.148"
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
val forgeVersion = vp.getProperty("forge")
val forgeVersionRange = vp.getProperty("forge_version_range")
val mcVersionRange = vp.getProperty("minecraft_version_range")
val loaderVersionRange = vp.getProperty("loader_version_range")
val javaVersion = vp.getProperty("java_version").toInt()
// Source folders layered over src/main, most specific first: the version itself, then the groups it belongs to.
val layers = listOf(mc) + vp.getProperty("overlays", "").split(",").filter { it.isNotBlank() }

group = providers.gradleProperty("mod_group_id").get()
version = modVersion
base.archivesName.set("$modId-$modVersion+mc$mc-forge")

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion))
    withSourcesJar()
}

repositories {
    mavenCentral()
    maven("https://api.modrinth.com/maven") { content { includeGroup("maven.modrinth") } }
    maven("https://maven.minecraftforge.net/")
    maven("https://repo.spongepowered.org/repository/maven-public/")
}

extensions.configure<LegacyForgeExtension>("legacyForge") {
    setVersion(forgeVersion)
    mods {
        register(modId) {
            sourceSet(sourceSets.main.get())
        }
    }
    runs {
        register("client") {
            client()
            gameDirectory = rootProject.layout.projectDirectory.dir(
                providers.gradleProperty("runDir").getOrElse("run"))
            // Dev tests: -PquickPlay="World name" opens that singleplayer world straight away.
            val quickPlay = providers.gradleProperty("quickPlay").orNull
            if (quickPlay != null) {
                programArgument("--quickPlaySingleplayer")
                programArgument(quickPlay)
            }
            val runArgs = providers.gradleProperty("runArgs").orNull
            if (runArgs != null) {
                runArgs.split(" ").filter { it.isNotBlank() }.forEach { programArgument(it) }
            }
        }
        register("server") {
            server()
            programArgument("--nogui")
        }
        configureEach {
            systemProperty("forge.logging.markers", "REGISTRIES")
            logLevel = org.slf4j.event.Level.DEBUG
        }
    }
}

dependencies {
    compileOnly("maven.modrinth:distanthorizons:${providers.gradleProperty("dh_api_version").get()}") { isTransitive = false }
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
}

extensions.configure<MixinExtension>("mixin") {
    add(sourceSets.main.get(), "nimbus.refmap.json")
    config("nimbus.mixins.json")
}

val mergeJava = tasks.register<Sync>("mergeJava") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    layers.forEach { from(layout.projectDirectory.dir("src/$it/java")) }
    from(layout.projectDirectory.dir("src/main/java"))
    layers.forEach { from(rootProject.layout.projectDirectory.dir("common/src/$it/java")) }
    from(rootProject.layout.projectDirectory.dir("common/src/main/java"))
    from(rootProject.layout.projectDirectory.dir("core/src/main/java"))
    into(layout.buildDirectory.dir("generated/merged/java"))
}

val templateProps = mapOf(
    "minecraft_version" to mc,
    "minecraft_version_range" to mcVersionRange,
    "forge_version" to forgeVersion,
    "forge_version_range" to forgeVersionRange,
    "loader_version_range" to loaderVersionRange,
    "mod_id" to modId,
    "mod_name" to modName,
    "mod_license" to modLicense,
    "mod_version" to modVersion,
    "mod_authors" to modAuthors,
    "mod_description" to modDescription,
)

val generateModMetadata = tasks.register<ProcessResources>("generateModMetadata") {
    inputs.properties(templateProps)
    expand(templateProps)
    from(layout.projectDirectory.dir("src/main/templates"))
    into(layout.buildDirectory.dir("generated/sources/modMetadata"))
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
    layers.forEach { from(layout.projectDirectory.dir("src/$it/resources")) }
    from(layout.projectDirectory.dir("src/main/resources"))
    layers.forEach { from(rootProject.layout.projectDirectory.dir("common/src/$it/resources")) }
    from(rootProject.layout.projectDirectory.dir("common/src/main/resources"))
    from(generateModMetadata)
    from(rootProject.file("assets/icon.png"))
}

tasks.jar {
    manifest.attributes(
        "Implementation-Title" to modName,
        "Implementation-Version" to modVersion,
        "MixinConfigs" to "nimbus.mixins.json",
    )
}

tasks.withType<AbstractArchiveTask>().configureEach {
    archiveVersion.set("")
}
