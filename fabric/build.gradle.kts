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
val modMenu = vp.getProperty("modmenu")
val javaVersion = vp.getProperty("java_version").toInt()
val modernFabric = vp.getProperty("fabric_plugin") == "net.fabricmc.fabric-loom"
// Source folders layered over src/main, most specific first: the version itself, then the groups it belongs to.
val layers = listOf(mc) + vp.getProperty("overlays", "").split(",").filter { it.isNotBlank() }

apply(plugin = if (modernFabric) "net.fabricmc.fabric-loom" else "fabric-loom")

group = providers.gradleProperty("mod_group_id").get()
version = modVersion
base.archivesName.set("$modId-$modVersion+mc$mc-fabric")

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(javaVersion))
    withSourcesJar()
}

repositories {
    mavenCentral()
    maven("https://api.modrinth.com/maven") { content { includeGroup("maven.modrinth") } }
    maven("https://maven.fabricmc.net/")
    maven("https://maven.terraformersmc.com/releases/")
}

extensions.configure<LoomGradleExtensionAPI>("loom") {
    runs {
        named("client") {
            // One shared, ignored game folder for every loader and version, with a ready test world.
            runDir(providers.gradleProperty("runDir").getOrElse("../run"))
            // Dev tests: -PquickPlay="World name" opens that singleplayer world straight away.
            val quickPlay = providers.gradleProperty("quickPlay").orNull
            if (quickPlay != null) {
                programArgs("--quickPlaySingleplayer", quickPlay)
            }
            val runArgs = providers.gradleProperty("runArgs").orNull
            if (runArgs != null) {
                programArgs(*runArgs.split(" ").filter { it.isNotBlank() }.toTypedArray())
            }
        }
    }
    mods {
        register(modId) {
            sourceSet(sourceSets.main.get())
        }
    }
}

dependencies {
    add("minecraft", "com.mojang:minecraft:$mc")
    add("compileOnly", "maven.modrinth:distanthorizons:${providers.gradleProperty("dh_api_version").get()}") { isTransitive = false }
    // Optional ModMenu integration: only the entrypoint compiles against it and Fabric loads it when ModMenu exists.
    if (!modernFabric) {
        add("mappings", project.extensions.getByType(LoomGradleExtensionAPI::class.java).officialMojangMappings())
        add("modImplementation", "net.fabricmc:fabric-loader:$fabricLoader")
        add("modImplementation", "net.fabricmc.fabric-api:fabric-api:$fabricApi")
        add("modCompileOnly", "com.terraformersmc:modmenu:$modMenu") {
            isTransitive = false
        }
    } else {
        // 26.x is unobfuscated: the game jar already uses its runtime names.
        add("implementation", "net.fabricmc:fabric-loader:$fabricLoader")
        add("implementation", "net.fabricmc.fabric-api:fabric-api:$fabricApi")
        add("compileOnly", "com.terraformersmc:modmenu:$modMenu") {
            isTransitive = false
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
    layers.forEach { from(layout.projectDirectory.dir("src/$it/resources")) }
    from(layout.projectDirectory.dir("src/main/resources"))
    layers.forEach { from(rootProject.layout.projectDirectory.dir("common/src/$it/resources")) }
    from(rootProject.layout.projectDirectory.dir("common/src/main/resources"))
    from(generateFabricMetadata)
    from(rootProject.file("assets/icon.png"))
}

tasks.withType<AbstractArchiveTask>().configureEach {
    archiveVersion.set("")
}
