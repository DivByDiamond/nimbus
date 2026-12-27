plugins {
    `java-library`
}

// Game-free logic of Nimbus: weather, wind, fog and the cloud field. No Minecraft, loader or GL imports belong here.
// The version-specific mod projects compile these sources together with their own adapters.
val mc = providers.gradleProperty("mc").orElse("1.21.1").get()
// 1.20.1 runs on Java 17; every newer target keeps the Java 21 floor of the core module.
val coreJava = if (mc == "1.20.1") 17 else 21

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(coreJava))
}

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(coreJava)
}

tasks.test {
    useJUnitPlatform()
}
