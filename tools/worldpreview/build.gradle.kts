plugins {
    kotlin("jvm") version "2.2.10"
    application
}

val lwjgl = "3.3.4"
val natives = System.getProperty("os.name").lowercase().let {
    when {
        it.startsWith("mac") -> if (System.getProperty("os.arch").startsWith("aarch64")) "natives-macos-arm64" else "natives-macos"
        it.startsWith("windows") -> "natives-windows"
        else -> "natives-linux"
    }
}

dependencies {
    for (module in listOf("lwjgl", "lwjgl-glfw", "lwjgl-opengl")) {
        implementation("org.lwjgl:$module:$lwjgl")
        runtimeOnly("org.lwjgl:$module:$lwjgl:$natives")
    }
}

// The platform-free parts of the app's world, compiled straight from where they live.
val world = file("../../app/src/main/java/com/craftflowtechnologies/meetingmind/feature/world")
kotlin.sourceSets.main {
    kotlin.srcDirs("src/preview/kotlin", world)
    kotlin.exclude("**/android/**", "**/ui/**")
}

application {
    mainClass.set("preview.MainKt")
    if (System.getProperty("os.name").lowercase().startsWith("mac")) applicationDefaultJvmArgs = listOf("-XstartOnFirstThread")
}

tasks.named<JavaExec>("run") {
    workingDir = projectDir
}
