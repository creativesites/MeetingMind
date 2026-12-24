package com.craftflowtechnologies.meetingmind.core.work.stats

import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.itemDirection
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZoneId

/**
 * Reads Room and maps the rows into the plain inputs of this package. Reads only; nothing is written.
 * Every call loads a fresh [StatsSnapshot], so pass one snapshot to several calculators when a screen
 * needs more than one figure.
 *
 * Owner mapping: a task or item with no person, or whose person is the app's own user, is [YOU_LABEL]
 * (owner id null). Projects are notebooks of kind PROJECT that are not in the Trash or archived.
 */
class WorkStatsRepository(
    private val database: MeetMindDatabase,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val clock: () -> Long = System::currentTimeMillis
) {
    suspend fun snapshot(now: Long = clock()): StatsSnapshot = withContext(Dispatchers.IO) {
        val people = database.peopleDao().getAll()
        val selfIds = people.filter { it.isSelf }.map { it.id }.toSet()
        val personNames = people.filter { !it.isSelf }.associate { it.id to it.name }
        fun ownerOf(personId: String?): String? = personId?.takeUnless { it in selfIds }

        val projects = database.notebookDao().getAll()
            .filter { it.kind == "PROJECT" && it.deletedAt == null && it.archivedAt == null }
            .map { nb ->
                val props = runCatching { org.json.JSONObject(nb.propertiesJson) }.getOrNull()
                StatProject(
                    id = nb.id,
                    name = nb.name,
                    status = props?.optString("status").orEmpty().ifBlank { "Active" },
                    confidential = props?.optBoolean("confidential", false) == true,
                    createdAt = nb.createdAt
                )
            }

        val projectOf = database.workDao().taskProjects().associate { it.taskId to it.projectId }
        val tasks = database.taskDao().exportAll()
            .filter { it.deletedAt == null }
            .map { t ->
                StatTask(
                    id = t.id,
                    projectId = projectOf[t.id],
                    title = t.title,
                    ownerId = ownerOf(t.personId),
                    createdAt = t.createdAt,
                    doneAt = t.doneAt,
                    dueAt = t.dueAt
                )
            }

        val items = database.itemDao().allLive().map { i ->
            StatItem(
                id = i.id,
                kind = i.itemKind,
                status = i.itemStatus,
                text = i.text,
                projectId = i.projectId,
                ownerId = ownerOf(i.ownerPersonId),
                direction = i.itemDirection,
                severity = i.severity,
                createdAt = i.createdAt,
                dueAt = i.dueAt,
                supersedesId = i.supersedesId,
                taskId = i.taskId
            )
        }

        val meetings = database.workDao().allMeetings()
            .filter { it.status == "READY" }
            .map { StatMeeting(it.id, it.createdAt, it.durationMs) }

        StatsSnapshot(now, zone, projects, tasks, items, meetings, personNames)
    }

    suspend fun projectStats(now: Long = clock()): List<ProjectStats> = projectStatsOf(snapshot(now))

    suspend fun projectStats(projectId: String, now: Long = clock()): ProjectStats? =
        projectStatsOf(snapshot(now)).firstOrNull { it.projectId == projectId }

    suspend fun skyline(now: Long = clock()): List<SkylineTower> = Skyline.towers(projectStats(now))

    suspend fun momentum(now: Long = clock()): Momentum = momentumOf(snapshot(now))

    suspend fun streak(now: Long = clock()): Streak = streakOf(snapshot(now))

    suspend fun bytes(busy: List<BusyInterval>, now: Long = clock()): List<WorkByte> {
        val s = snapshot(now)
        return BytesBuilder.build(now, zone, projectStatsOf(s), s.tasks, s.items, busy)
    }

    suspend fun weekWrap(trackedMinutes: Int? = null, now: Long = clock()): WeekWrap {
        val s = snapshot(now)
        return WeekWrapBuilder.build(now, zone, s.projects, s.tasks, s.items, s.meetings, trackedMinutes)
    }

    private fun projectStatsOf(s: StatsSnapshot): List<ProjectStats> =
        s.projects.map { ProjectStatsCalculator.compute(s.now, s.zone, it, s.tasks, s.items, s.personNames) }

    private fun momentumOf(s: StatsSnapshot): Momentum = MomentumCalculator.compute(
        today = StatsTime.date(s.now, s.zone),
        zone = s.zone,
        doneAt = s.tasks.mapNotNull { it.doneAt },
        decidedAt = s.items.filter { it.kind == ItemKind.DECISION }.map { it.createdAt }
    )

    private fun streakOf(s: StatsSnapshot): Streak {
        val active = (s.tasks.mapNotNull { it.doneAt } + s.items.filter { it.kind == ItemKind.DECISION }.map { it.createdAt })
            .map { StatsTime.date(it, s.zone) }
            .toSet()
        return StreakCalculator.compute(StatsTime.date(s.now, s.zone), active)
    }
}
