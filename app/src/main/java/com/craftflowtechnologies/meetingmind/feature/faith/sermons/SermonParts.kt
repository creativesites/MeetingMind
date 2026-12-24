package com.craftflowtechnologies.meetingmind.feature.faith.sermons

import com.craftflowtechnologies.meetingmind.ai.scene.Scene
import com.craftflowtechnologies.meetingmind.ai.scene.SceneMap
import com.craftflowtechnologies.meetingmind.ai.scene.SemanticActivity
import com.craftflowtechnologies.meetingmind.core.faith.SermonRecord
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.ChurchScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.ChurchWindow

/** The colour of each part of a service: in the window's band, the page's band and the list. */
fun partColour(activity: SemanticActivity): Int = when (activity) {
    SemanticActivity.SONG -> 0xd9a52b
    SemanticActivity.PRAYER -> 0x7b74d8
    SemanticActivity.SCRIPTURE -> 0x2f8f6b
    SemanticActivity.SERMON -> 0x5b54a0
    SemanticActivity.TESTIMONY -> 0xd96a3b
    SemanticActivity.ANNOUNCEMENT, SemanticActivity.OFFERING -> 0x9a93a8
    SemanticActivity.DISCUSSION, SemanticActivity.QA -> 0x3b6fb6
    SemanticActivity.RESPONSE, SemanticActivity.PRESENTATION, SemanticActivity.OTHER -> 0x49a6b8
}

/** What a part is called on a sermon's page: the message is the message, whatever the room. */
fun partName(activity: SemanticActivity): String = when (activity) {
    SemanticActivity.SERMON -> "Message"
    SemanticActivity.SONG -> "Singing"
    SemanticActivity.SCRIPTURE -> "Reading"
    else -> activity.label
}

/** The kinds a person can choose between when a part was taken for the wrong thing. */
val SERVICE_KINDS = listOf(
    SemanticActivity.SONG, SemanticActivity.PRAYER, SemanticActivity.SCRIPTURE, SemanticActivity.SERMON, SemanticActivity.TESTIMONY,
    SemanticActivity.DISCUSSION, SemanticActivity.ANNOUNCEMENT, SemanticActivity.OFFERING, SemanticActivity.OTHER
)

/** Parts shorter than this are left out of bands, which can't draw them anyway. */
fun bandShares(map: SceneMap?): List<Pair<Int, Float>> {
    val scenes = map?.scenes.orEmpty()
    val total = scenes.sumOf { it.durationMs }.takeIf { it > 0 } ?: return emptyList()
    return scenes.map { partColour(it.activity) to it.durationMs.toFloat() / total }
}

/** True when the app wasn't sure what a part was, and nobody has said since. */
fun unsure(scene: Scene): Boolean = scene.labelledBy != Scene.BY_PERSON && scene.confidence < UNSURE_BELOW
private const val UNSURE_BELOW = .55

/** The map after the person says what the part starting at [startMs] was. */
fun SceneMap.saying(startMs: Long, activity: SemanticActivity): SceneMap = copy(
    scenes = scenes.map { s ->
        if (s.startMs != startMs) s
        else s.copy(activity = activity, labelledBy = Scene.BY_PERSON, confidence = 1.0, label = s.label.takeIf { s.activity == activity }, songTitle = s.songTitle.takeIf { activity == SemanticActivity.SONG })
    }
)

fun SermonRecord.window(): ChurchWindow =
    ChurchWindow(entry.noteId, entry.title, entry.noteId.hashCode() and 0xffff, bandShares(scenes))

fun churchScene(records: List<SermonRecord>) = ChurchScene(records.take(ChurchScene.SHOWN).map { it.window() })
