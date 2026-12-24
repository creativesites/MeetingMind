package com.craftflowtechnologies.meetingmind.feature.work.pages

import com.craftflowtechnologies.meetingmind.ai.work.PageComposer
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.WorkModels
import com.craftflowtechnologies.meetingmind.core.work.pages.BindingResolver
import com.craftflowtechnologies.meetingmind.core.work.pages.ProjectPageRepository
import kotlinx.coroutines.flow.first

/** The project-page pieces the screens use: the saved pages, the live resolver and the composer. */
class ProjectPageServices(
    database: MeetMindDatabase,
    workModels: WorkModels,
    onModelFinished: suspend () -> Unit
) {
    val repository = ProjectPageRepository(database.projectPageDao())
    val resolver = BindingResolver(database)
    val composer = PageComposer(database, workModels, resolver, onModelFinished = onModelFinished)
}

/** Why a page came out as the standard layout, kept until its screen has shown it once. */
object PageComposeNotes {
    private val notes = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun put(pageId: String, why: String?) {
        if (why != null) notes[pageId] = why
    }

    fun take(pageId: String): String? = notes.remove(pageId)
}

/** What a filed paste does to the pages of the projects it touched. Pure, so the rule is tested without the app. */
object PasteAndPages {
    /** A project with no page gets its first one once it has this many tasks and items to show. */
    const val ENOUGH_TO_SHOW = 3
    const val MAX_PROJECTS = 3

    fun shouldMakeFirstPage(existingPages: Int, tasksAndItems: Int): Boolean = existingPages == 0 && tasksAndItems >= ENOUGH_TO_SHOW

    /**
     * Brings the pages of [projectIds] up to date. The figures on a page are always live; this
     * rewrites the words of pages that have words, and makes a first page for a project that has
     * none and now has enough to show. Returns how many pages were written.
     */
    suspend fun run(
        projectIds: Set<String>,
        repository: ProjectPageRepository,
        composer: PageComposer,
        mayRefreshWords: Boolean,
        tasksAndItems: suspend (projectId: String) -> Int
    ): Int {
        var written = 0
        for (projectId in projectIds.take(MAX_PROJECTS)) {
            val pages = repository.pagesFor(projectId)
            if (pages.isEmpty()) {
                if (!shouldMakeFirstPage(0, tasksAndItems(projectId))) continue
                val composed = composer.compose(projectId, com.craftflowtechnologies.meetingmind.core.work.pages.PageAudience.ME, fullAccess = true) ?: continue
                // A first page is only made on its own when Zuri wrote it. The standard layout waits for the person to ask.
                if (!composed.usedCloud) continue
                repository.save(composed.page)
                written++
            } else if (mayRefreshWords) {
                for (page in pages) {
                    val after = composer.refreshWords(page, fullAccess = true)
                    if (after != page) {
                        repository.save(after)
                        written++
                    }
                }
            }
        }
        return written
    }
}

object PageServices {
    fun of(context: android.content.Context): ProjectPageServices {
        val app = context.applicationContext
        val prefs = com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(app)
        val models = com.craftflowtechnologies.meetingmind.core.work.DeviceWorkModels(
            app,
            com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage(app),
            com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi.transport(app)
        ) { prefs.preferencesFlow.first().processingProfile }
        return ProjectPageServices(MeetMindDatabase.getInstance(app), models) {}
    }

    /** After a paste is filed: see [PasteAndPages.run]. */
    suspend fun afterPaste(app: android.app.Application, projectIds: Set<String>): Int {
        val db = MeetMindDatabase.getInstance(app)
        val services = of(app)
        val unlimited = com.craftflowtechnologies.meetingmind.ai.work.DropAllowance.unlimited(
            canDeepSynthesis = com.craftflowtechnologies.meetingmind.core.billing.FeatureGate.can(com.craftflowtechnologies.meetingmind.core.billing.Capability.DEEP_SYNTHESIS),
            closedTesting = com.craftflowtechnologies.meetingmind.core.billing.TieringModeStore.current(app) == com.craftflowtechnologies.meetingmind.core.billing.TieringMode.CLOSED_TESTING
        )
        return PasteAndPages.run(
            projectIds = projectIds,
            repository = services.repository,
            composer = services.composer,
            mayRefreshWords = com.craftflowtechnologies.meetingmind.core.work.pages.PageGate.mayRefreshWords(unlimited),
            tasksAndItems = { id ->
                db.workDao().tasksIn(id).count { it.doneAt == null } + db.itemDao().allLive().count { it.projectId == id }
            }
        )
    }
}
