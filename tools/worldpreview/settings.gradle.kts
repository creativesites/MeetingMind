// A small desktop build of its own: it draws the app's playable world to PNGs on a computer.
// Run ./run.sh. It is not part of the app build.
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}
rootProject.name = "worldpreview"
