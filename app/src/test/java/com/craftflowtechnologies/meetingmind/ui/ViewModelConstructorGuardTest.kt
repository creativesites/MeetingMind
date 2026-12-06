package com.craftflowtechnologies.meetingmind.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Every screen that gets its ViewModel from the default `viewModel()` must have the constructor that factory
 * calls: `(Application)` for an AndroidViewModel, no arguments for a plain ViewModel. A Kotlin default argument
 * does not make one on its own (that needs `@JvmOverloads`), and the screen then crashes the moment it opens:
 * v61's Journal did ("Cannot create an instance of class … NoSuchMethodException <init>(Application)").
 */
class ViewModelConstructorGuardTest {

    private val usage = Regex(
        """:\s*([A-Z][A-Za-z0-9_]*ViewModel)\s*=\s*viewModel\(\s*\)|viewModel<([A-Z][A-Za-z0-9_]*ViewModel)>\(\s*\)"""
    )
    private val declaration = Regex("""\bclass\s+([A-Z][A-Za-z0-9_]*ViewModel)\b""")

    @Test
    fun `every view model made by the default factory has the constructor it calls`() {
        val root = File("src/main/java")
        val files = root.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        val used = files.flatMap { f -> usage.findAll(f.readText()).map { it.groupValues[1].ifEmpty { it.groupValues[2] } }.toList() }.toSet()
        val declaredIn = files.flatMap { f ->
            val text = f.readText()
            val pkg = Regex("""^package\s+([\w.]+)""", RegexOption.MULTILINE).find(text)?.groupValues?.get(1) ?: return@flatMap emptyList()
            declaration.findAll(text).map { it.groupValues[1] to "$pkg.${it.groupValues[1]}" }.toList()
        }.toMap()

        assertTrue("found no view models made by viewModel(); the pattern is out of date", used.size > 10)
        val problems = used.sorted().mapNotNull { name ->
            val fqn = declaredIn[name] ?: return@mapNotNull null // declared in a library, or nested and named differently
            val cls = runCatching { Class.forName(fqn) }.getOrNull() ?: return@mapNotNull "$fqn: class not found"
            when {
                AndroidViewModel::class.java.isAssignableFrom(cls) ->
                    if (runCatching { cls.getConstructor(Application::class.java) }.isSuccess) null
                    else "$name has no public ($name(Application)) constructor: add @JvmOverloads or a factory"
                ViewModel::class.java.isAssignableFrom(cls) ->
                    if (runCatching { cls.getConstructor() }.isSuccess) null
                    else "$name has no public no-argument constructor: add @JvmOverloads or a factory"
                else -> null
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun `every background worker has the constructor WorkManager calls`() {
        val root = File("src/main/java")
        val worker = Regex("""\bclass\s+([A-Z][A-Za-z0-9_]*)\s*\([^)]*\)\s*:\s*(?:CoroutineWorker|Worker|ListenableWorker)\(""")
        val found = root.walkTopDown().filter { it.isFile && it.extension == "kt" }.flatMap { f ->
            val text = f.readText()
            val pkg = Regex("""^package\s+([\w.]+)""", RegexOption.MULTILINE).find(text)?.groupValues?.get(1) ?: return@flatMap emptySequence()
            worker.findAll(text).map { "$pkg.${it.groupValues[1]}" }
        }.toList()
        assertTrue("found no workers; the pattern is out of date", found.size > 5)
        val problems = found.mapNotNull { fqn ->
            val cls = runCatching { Class.forName(fqn) }.getOrNull() ?: return@mapNotNull "$fqn: class not found"
            if (runCatching { cls.getConstructor(android.content.Context::class.java, androidx.work.WorkerParameters::class.java) }.isSuccess) null
            else "$fqn has no public (Context, WorkerParameters) constructor: WorkManager can't create it"
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
