tasks.register("build") {
    group = "build"
    description = "Builds every module for the selected Minecraft version"
    dependsOn(subprojects.map { "${it.path}:build" })
}
