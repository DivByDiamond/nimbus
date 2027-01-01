import java.util.Properties
import org.gradle.api.tasks.bundling.AbstractArchiveTask

plugins {
    `java-library`
    id("net.neoforged.moddev") version "2.0.148"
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
val neoVersion = vp.getProperty("neoforge")
val neoVersionRange = vp.getProperty("neo_version_range")
val mcVersionRange = vp.getProperty("minecraft_version_range")
val loaderVersionRange = vp.getProperty("loader_version_range")
val javaVersion = vp.getProperty("java_version").toInt()
// Source folders layered over src/main, most specific first: the version itself, then the groups it belongs to.
val layers = listOf(mc) + vp.getProperty("overlays", "").split(",").filter { it.isNotBlank() }

group = providers.gradleProperty("mod_group_id").get()
version = modVersion
base.archivesName.set("$modId-$modVersion+mc$mc-neoforge")

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion))
    withSourcesJar()
}

val legacyNeoForge = mc == "1.20.5"

neoForge {
    version = neoVersion
    mods {
        register(modId) {
            sourceSet(sourceSets.main.get())
        }
    }
    runs {
        register("client") {
            client()
            gameDirectory = rootProject.layout.projectDirectory.dir(providers.gradleProperty("runDir").getOrElse("run"))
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
            systemProperty("neoforge.enabledGameTestNamespaces", modId)
        }
        register("server") {
            server()
            programArgument("--nogui")
            systemProperty("neoforge.enabledGameTestNamespaces", modId)
        }
        register("gameTestServer") {
            type = "gameTestServer"
            systemProperty("neoforge.enabledGameTestNamespaces", modId)
        }
        configureEach {
            systemProperty("forge.logging.markers", "REGISTRIES")
            logLevel = org.slf4j.event.Level.DEBUG
        }
    }
}

repositories {
    maven("https://api.modrinth.com/maven") { content { includeGroup("maven.modrinth") } }
}

dependencies {
    compileOnly("maven.modrinth:distanthorizons:${providers.gradleProperty("dh_api_version").get()}") { isTransitive = false }
    if (legacyNeoForge) {
        // NeoForge 20.5 predates Gradle module metadata; supply the variants ModDevGradle looks for.
        components {
            withModule("net.neoforged:neoforge") {
                allVariants {
                    withCapabilities {
                        addCapability("net.neoforged", "neoforge-moddev-bundle", neoVersion)
                        addCapability("net.neoforged", "neoforge-dependencies", neoVersion)
                        addCapability("net.neoforged", "neoforge-moddev-config", neoVersion)
                        addCapability("net.neoforged", "neoforge-moddev-module-path", neoVersion)
                    }
                    withFiles {
                        removeAllFiles()
                        addFile("neoforge-20.5.21-beta-userdev.jar")
                    }
                }
                withVariant("sources") {
                    withDependencies { clear() }
                    withFiles {
                        removeAllFiles()
                        addFile("neoforge-20.5.21-beta-sources.jar")
                    }
                }
            }
            withModule("net.neoforged:neoform") {
                allVariants {
                    withCapabilities {
                        addCapability("net.neoforged", "neoform-dependencies", "1.20.5-20240423.152201")
                    }
                    withFiles {
                        removeAllFiles()
                        addFile("neoform-1.20.5-20240423.152201.zip")
                    }
                }
            }
        }
    }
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
    "neo_version" to neoVersion,
    "neo_version_range" to neoVersionRange,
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
    )
}

tasks.withType<AbstractArchiveTask>().configureEach {
    archiveVersion.set("")
}
