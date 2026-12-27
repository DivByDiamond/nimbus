pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://maven.neoforged.net/releases")
        maven("https://maven.fabricmc.net/")
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "nimbus"

val mc = providers.gradleProperty("mc").orNull ?: "1.21.1"
val versionFile = file("gradle/versions/$mc.properties")
require(versionFile.isFile) { "Unknown Minecraft version '$mc': no gradle/versions/$mc.properties" }
val versionProps = java.util.Properties().apply { versionFile.inputStream().use { load(it) } }

include("core", "common", "fabric")
if (!versionProps.getProperty("neoforge", "").isBlank()) {
    include("neoforge")
}
if (!versionProps.getProperty("forge", "").isBlank()) {
    include("forge")
}
