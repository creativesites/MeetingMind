plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.compose)
  alias(libs.plugins.ksp)
  alias(libs.plugins.room)
}

/**
 * The app's real database class, cut down to what both phones share: its list of tables and queries,
 * read from the Android file so the two can't drift apart. The Android-only half (opening the file with
 * a Context, and 35 migrations a new iPhone install never runs) is left behind.
 */
fun sharedDatabase(android: String): String {
  val shared = android.substringBefore("    companion object {")
  check(shared != android) { "MeetMindDatabase.kt no longer has a companion object to cut at" }
  val version = Regex("const val VERSION\\s*=\\s*(\\d+)").find(android)?.groupValues?.get(1) ?: error("No VERSION in MeetMindDatabase.kt")
  return shared
    .lines().filterNot { it in setOf("import android.content.Context", "import androidx.room.Room", "import androidx.sqlite.db.SupportSQLiteDatabase", "import androidx.room.migration.Migration") }
    .joinToString("\n")
    .replace("import androidx.room.Database\n", "import androidx.room.ConstructedBy\nimport androidx.room.Database\nimport androidx.room.RoomDatabaseConstructor\n")
    .replace("abstract class MeetMindDatabase", "@ConstructedBy(MeetMindDatabaseConstructor::class)\nabstract class MeetMindDatabase") +
    "    companion object {\n        const val VERSION = $version\n    }\n}\n\n" +
    "@Suppress(\"KotlinNoActualForExpect\")\n" +
    "expect object MeetMindDatabaseConstructor : RoomDatabaseConstructor<MeetMindDatabase> {\n    override fun initialize(): MeetMindDatabase\n}\n"
}

/**
 * The real app's Kotlin, read from ../app at build time and never edited there. `reused-files.txt`
 * lists each file. The only change made to the copies is added imports, for names that need none on
 * Android: Java's `System` and `Math`, `"%.1f".format(x)`, and Kotlin's `Jvm…` annotations.
 */
val androidSources = rootDir.resolve("../app/src/main/java/com/craftflowtechnologies/meetingmind")
val reuseAndroidSources by tasks.registering {
  val manifest = file("reused-files.txt")
  val root = androidSources
  val names = providers.fileContents(layout.projectDirectory.file("reused-files.txt")).asText
    .map { text -> text.lines().map { it.substringBefore('#').trim() }.filter { it.isNotEmpty() } }
  val out = layout.buildDirectory.dir("reusedFromAndroid")
  inputs.file(manifest)
  val databaseFile = root.resolve("core/database/MeetMindDatabase.kt")
  inputs.file(databaseFile)
  inputs.files(names.map { list -> list.map { root.resolve(it) } }).withPathSensitivity(PathSensitivity.RELATIVE)
  outputs.dir(out)
  doLast {
    val target = out.get().asFile
    target.deleteRecursively()
    var lines = 0
    names.get().forEach { name ->
      val source = root.resolve(name)
      check(source.isFile) { "reused-files.txt names a file the Android app no longer has: $name" }
      var text = source.readText()
      lines += text.lines().size
      val imports = listOf("System", "Math").filter { Regex("(?<![\\w.])$it\\.\\w").containsMatchIn(text) }.map { "trial.shim.$it" } +
        listOf("trial.shim.format").filter { Regex("\"\\.format\\(").containsMatchIn(text) } +
        listOf("JvmOverloads", "JvmStatic", "JvmField", "JvmName", "JvmInline").filter { "@$it" in text }.map { "kotlin.jvm.$it" }
      if (imports.isNotEmpty()) {
        val packageLine = Regex("(?m)^package .*$").find(text)!!.value
        text = text.replaceFirst(packageLine, packageLine + imports.joinToString("") { "\nimport $it" })
      }
      target.resolve(name).apply { parentFile.mkdirs(); writeText(text) }
    }
    target.resolve("core/database/MeetMindDatabase.kt").writeText(sharedDatabase(databaseFile.readText()))
    logger.lifecycle("Reused ${names.get().size} Android files, $lines lines")
  }
}

kotlin {
  listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
    target.binaries.framework {
      baseName = "Shared"
      isStatic = true
    }
  }

  sourceSets {
    commonMain {
      kotlin.srcDir(reuseAndroidSources)
      dependencies {
        implementation(libs.compose.runtime)
        implementation(libs.compose.foundation)
        implementation(libs.compose.ui)
        implementation(libs.compose.material3)
        implementation(libs.compose.icons)
        implementation(libs.lifecycle.compose)
        implementation(libs.room.runtime)
        implementation(libs.sqlite.bundled)
        implementation(libs.coroutines.core)
        implementation(libs.serialization.json)
        implementation(libs.kotlinx.io)
        implementation(libs.ktor.client.core)
      }
    }
    iosMain.dependencies { implementation(libs.ktor.client.darwin) }
    commonTest.dependencies {
      implementation(kotlin("test"))
      implementation(libs.coroutines.test)
      implementation(libs.ktor.client.mock)
    }
  }
}

room { schemaDirectory(layout.buildDirectory.dir("schemas").get().asFile.path) }

dependencies {
  add("kspIosArm64", libs.room.compiler)
  add("kspIosSimulatorArm64", libs.room.compiler)
}
