package preview

import com.craftflowtechnologies.meetingmind.feature.world.scene.work.*

private val atlas = HouseItem("atlas", "Atlas booking app", 4, 7, Health.LATE, 0x5b5bd6, news = 3, clash = true)
private val harbour = HouseItem("harbour", "Harbour Café site", 5, 6, Health.GOOD, 0x1f9d8b, news = 1)
private val north = HouseItem("north", "Northside audit", 2, 5, Health.RISK, 0xe8833a)
private val payroll = HouseItem("payroll", "Payroll", 1, 4, Health.GOOD, 0xc2417a, locked = true)
private val houses = listOf(atlas, harbour, north, payroll)

private val people = listOf(PersonSpot("priya", "Priya Shah", 0x7c5ac8, 1), PersonSpot("sam", "Sam Ortiz", 0x2f8f6b, 2), PersonSpot("lena", "Lena Park", 0xc9744f), PersonSpot("tom", "Tom Hale", 0x2f6f9f))
private val parcels = listOf(ParcelItem("a", 0x5b5bd6, true), ParcelItem("b", 0x1f9d8b), ParcelItem("c", 0xe8833a), ParcelItem("d", 0x5b5bd6))

private fun page(name: String, scene: WorkScene, minute: Int = 11 * 60, then: (com.craftflowtechnologies.meetingmind.feature.world.scene.WorldController) -> Unit = {}) =
    Shot("work-$name", scene, minute = minute, cardShare = 0f, height = 620, then = then)

fun workShots(): List<Shot> = listOf(
    page("town", TownWorld(houses, "14:00 in 40 min", 3)),
    page("town-night", TownWorld(houses, "09:00 tomorrow", 3), minute = 22 * 60),
    page("projects", ProjectsWorld(houses)),
    page("project", ProjectWorld(atlas, ClashSign("14 Oct", "21 Oct"))),
    page("project-settled", ProjectWorld(atlas, ClashSign("14 Oct", "21 Oct", 1))),
    page("project-locked", ProjectWorld(payroll.copy(done = 0, total = 0))),
    page("empty", EmptyWorld()),
    page("promises", PromisesWorld(parcels, parcels.take(2))),
    page("promise", PromiseWorld(parcels[0], done = false, title = "Send the revised quote")),
    page("promise-done", PromiseWorld(parcels[0], done = true, title = "Send the revised quote")),
    page("meetings", MeetingsWorld(listOf(MeetingSpot("a", "Today 14:00", true), MeetingSpot("b", "Tue 10:00"), MeetingSpot("c", "Thu 16:00")))),
    page("prepare", PrepareWorld(3, people.take(2))),
    page("wrapup", WrapUpWorld(2, 1, 1, 3)),
    page("add", AddWorld(reading = false)),
    page("add-reading", AddWorld(reading = true)),
    page("add-review", AddWorld(reading = false, found = 5)),
    page("inbox", InboxWorld(3)),
    page("library", LibraryWorld(listOf("Atlas booking app" to 0x5b5bd6, "Harbour Café site" to 0x1f9d8b, "Northside audit" to 0xe8833a))),
    page("note", NoteWorld(true)),
    page("people", PeopleWorld(people)),
    page("person", PersonWorld(people[1], listOf(0x5b5bd6), listOf(0x1f9d8b, 0x5b5bd6, 0xe8833a))),
    page("decisions", DecisionsWorld(listOf(false, false, true, true))),
    page("ask", AskWorld()),
    page("brief", BriefWorld("Atlas")),
    page("week", WeekWorld(listOf(3, 5, 2, 4, 1))),
    page("schedule", ScheduleWorld(4, 1)),
    page("share", ShareWorld("Atlas booking app")),
    page("settings", SettingsWorld())
)
