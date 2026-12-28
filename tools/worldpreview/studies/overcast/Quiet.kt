package preview

import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.QuietScene

private fun q(name: String, pose: Pose, share: Float, far: Pair<Float, Float>? = null) =
    Shot("quiet-$name", QuietScene(pose, far), cardShare = share, then = { w ->
        for ((n, p) in listOf("bed" to v(-1.75f, .6f, .55f), "bench" to v(1.95f, .85f, -1.95f), "water" to v(1.85f, .25f, .9f), "lantern" to v(.85f, .9f, -1.05f), "house" to v(-4.7f, 2f, -8f), "deck" to v(4.8f, 1.2f, -8.5f), "garden" to v(0f, .6f, .6f)))
            println("@$name $n " + w.stage.camera.project(p, 780f, 1560f))
    })

fun quietShots(): List<Shot> = listOf(
    q("arrive", Pose(0f, .7f, -.9f, 12.4f, .43f, 0f, .88f), .16f, 16f to 44f),
    q("tend", Pose(-1.55f, .4f, .65f, 5.4f, .66f, .34f, .8f), .34f),
    q("bench", Pose(1.7f, .55f, -.9f, 6.2f, .34f, -.42f, .82f), .34f),
    q("map", Pose(0f, 0f, -3.4f, 29f, .9f, 0f, .7f), .1f, 36f to 80f),
)
