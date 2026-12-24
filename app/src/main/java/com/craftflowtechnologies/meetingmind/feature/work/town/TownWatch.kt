package com.craftflowtechnologies.meetingmind.feature.work.town

import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.WorkModels
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository

/** Around a filed paste: remember each project, then read its new notes and record what changed. */
object TownWatch {
    const val MAX_PROJECTS = 3

    suspend fun watch(database: MeetMindDatabase, models: WorkModels, projectIds: Set<String>): suspend () -> Unit {
        val repository = ProjectPictureRepository(database)
        val before = projectIds.take(MAX_PROJECTS).mapNotNull { repository.state(it) }
        return {
            for (state in before) {
                repository.refresh(state.project.id, models.route(sensitive = state.locked).takeIf { it.cloud }?.model)
                repository.noteChange(state)
            }
        }
    }
}
