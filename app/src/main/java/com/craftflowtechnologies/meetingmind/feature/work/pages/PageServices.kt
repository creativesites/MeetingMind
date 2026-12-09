package com.craftflowtechnologies.meetingmind.feature.work.pages

import com.craftflowtechnologies.meetingmind.ai.work.PageComposer
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.WorkModels
import com.craftflowtechnologies.meetingmind.core.work.pages.BindingResolver
import com.craftflowtechnologies.meetingmind.core.work.pages.ProjectPageRepository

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
