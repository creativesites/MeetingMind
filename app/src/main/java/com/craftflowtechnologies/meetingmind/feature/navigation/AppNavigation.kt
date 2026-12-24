package com.craftflowtechnologies.meetingmind.feature.navigation

import com.craftflowtechnologies.meetingmind.core.notes.NoteOpenView

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    /** Navigate here to record; [RECORDING_PATTERN] is the registered route. */
    const val RECORDING = "recording"
    const val RECORDING_PATTERN = "recording?noteId={noteId}&type={type}&title={title}&speakers={speakers}"
    const val NOTES = "notes"
    const val NOTEBOOK = "notebook/{notebookId}"
    const val NOTES_ARCHIVE = "notes_archive"
    const val NOTES_TRASH = "notes_trash"
    const val DATA_BACKUP = "data_backup"
    const val NOTE = "note/{noteId}?media={media}&view={view}"
    const val IMPORT = "import"
    /** A video's note, read in different ways and asked about. */
    const val VIDEO_NOTE = "video_note/{noteId}"
    fun videoNoteRoute(noteId: String) = "video_note/$noteId"
    const val PROCESSING = "processing/{meetingId}/{audioPath}/{durationMs}"
    const val MEETING_DETAIL = "meeting_detail/{meetingId}?startAtMs={startAtMs}"
    const val SEARCH = "search"
    const val MODELS = "models"
    /** Your phone's AI, optionally opened at one job ("HEAR", "SPEAKERS", "THINK"). Registered with this pattern; plain [MODELS] matches it too. */
    const val PHONE_AI = "models?job={job}"
    fun phoneAi(job: com.craftflowtechnologies.meetingmind.core.setup.SetupPart? = null) = MODELS + (job?.let { "?job=${it.name}" } ?: "")
    const val SETTINGS = "settings"
    /** Settings opened at one group (from a vertical's menu), e.g. "faith". Plain [SETTINGS] stays the hub. */
    const val SETTINGS_GROUP = "settings_group/{group}"
    fun settingsGroupRoute(group: String) = "settings_group/$group"
    const val INTEGRATIONS = "integrations"
    const val RECIPES = "recipes"
    /**
     * Plans. [trigger] is a PaywallTrigger name; it labels where the person came from. [feature], a PaywallFeature
     * name, makes the paywall lead with a preview of the feature they reached for.
     */
    const val PAYWALL = "paywall?trigger={trigger}&feature={feature}"
    fun paywallRoute(trigger: String = "SETTINGS", feature: String? = null) =
        if (feature == null) "paywall?trigger=$trigger" else "paywall?trigger=$trigger&feature=$feature"
    const val LEARN = "learn"
    /** Personal: "Your garden". */
    const val PERSONAL = "personal"
    /** Personal's island from above (feature/world). */
    const val PERSONAL_WORLD = "personal/world"
    const val PERSONAL_PRACTICES = "personal/practices"
    const val PERSONAL_SKY = "personal/sky"
    const val PERSONAL_SEEDS = "personal/seeds"
    const val PERSONAL_SEED_PLANT = "personal/seed_plant"
    const val PERSONAL_SEED_SAY = "personal/seed_say"
    const val PERSONAL_SEED = "personal/seed/{noteId}"
    fun seedRoute(noteId: String) = "personal/seed/" + android.net.Uri.encode(noteId)
    /** The lantern: answering the day's question out loud. No question means today's. */
    const val PERSONAL_JOURNAL = "personal/journal?q={q}&write={write}"
    /** [write] goes straight to a blank page; without it, or a question, the book opens first. */
    fun journalRoute(question: String? = null, write: Boolean = false): String {
        val args = listOfNotNull(question?.let { "q=" + android.net.Uri.encode(it) }, "write=true".takeIf { write })
        return "personal/journal" + if (args.isEmpty()) "" else "?" + args.joinToString("&")
    }
    const val PERSONAL_JOURNAL_PAGES = "personal/journal_pages"
    // The journal: home, speak a page, one page, the whole book, ask it, and its helpers.
    const val PERSONAL_JOURNAL_HOME = "personal/journal_home"
    const val PERSONAL_JOURNAL_SPEAK = "personal/journal_speak?q={q}"
    fun journalSpeakRoute(question: String? = null) = "personal/journal_speak" + (question?.let { "?q=" + android.net.Uri.encode(it) } ?: "")
    const val PERSONAL_JOURNAL_PAGE = "personal/journal_page/{noteId}"
    fun journalPageRoute(noteId: String) = "personal/journal_page/" + android.net.Uri.encode(noteId)
    const val PERSONAL_JOURNAL_BOOK = "personal/journal_book"
    const val PERSONAL_JOURNAL_ASK = "personal/journal_ask"
    const val PERSONAL_JOURNAL_SHELF = "personal/journal_shelf"
    const val PERSONAL_JOURNAL_MEMORY = "personal/journal_memory"
    const val PERSONAL_JOURNAL_SEAL = "personal/journal_seal/{noteId}"
    fun journalSealRoute(noteId: String) = "personal/journal_seal/" + android.net.Uri.encode(noteId)
    /** One book on the shelf: a year's volume, or a book for one thing. */
    const val PERSONAL_JOURNAL_VOLUME = "personal/journal_volume?year={year}&book={book}"
    fun journalVolumeRoute(year: Int? = null, book: String? = null) =
        "personal/journal_volume?year=${year ?: -1}" + (book?.let { "&book=" + android.net.Uri.encode(it) } ?: "")
    const val PERSONAL_JOURNAL_HELPERS = "personal/journal_helpers"
    const val LANTERN = "personal/lantern?q={q}"
    fun lanternRoute(question: String? = null) = "personal/lantern" + (question?.let { "?q=" + android.net.Uri.encode(it) } ?: "")
    const val LEARNING_SESSION = "learning_session/{noteId}"
    fun learningSessionRoute(noteId: String) = "learning_session/$noteId"
    /** A practice round: every due card, one lesson, one course (notebook id) or one concept ("Quiz me on this"). */
    const val LEARN_PRACTICE = "learn_practice?sessionId={sessionId}&activityId={activityId}&course={course}&concept={concept}&style={style}"
    /** [style] is a practice style's param (worked, explain, past, recall): a filter on the round's activity type. */
    fun learnPracticeRoute(
        sessionId: String? = null, activityId: String? = null, courseId: String? = null, conceptId: String? = null, style: String? = null
    ) = "learn_practice" + listOfNotNull(
        sessionId?.let { "sessionId=$it" }, activityId?.let { "activityId=$it" },
        courseId?.let { "course=$it" }, conceptId?.let { "concept=$it" }, style?.let { "style=$it" }
    ).joinToString("&", prefix = "?").takeIf { it.length > 1 }.orEmpty()
    /** One course (a Learning notebook): how well it is known, practise it, its lectures. */
    const val LEARN_COURSE = "learn_course/{courseId}"
    fun learnCourseRoute(courseId: String) = "learn_course/$courseId"
    /** "Explain it aloud" for one concept of a lecture: speak it, then see what was covered. */
    const val LEARN_EXPLAIN = "learn_explain/{sessionId}/{conceptId}"
    fun learnExplainRoute(sessionId: String, conceptId: String) = "learn_explain/$sessionId/$conceptId"
    /** A lecture's replay with read-along. */
    const val LEARN_LISTEN = "learning_listen/{noteId}"
    fun learnListenRoute(noteId: String) = "learning_listen/$noteId"
    const val LEARN_EXAM = "learn_exam?goalId={goalId}&courseId={courseId}"
    fun learnExamRoute(goalId: String? = null, courseId: String? = null) =
        "learn_exam" + listOfNotNull(goalId?.let { "goalId=$it" }, courseId?.let { "courseId=$it" }).joinToString("&", prefix = "?").takeIf { goalId != null || courseId != null }.orEmpty()
    const val FAITH = "faith"
    const val TESTIMONIES = "faith_testimonies"
    /** Faith as a little valley (feature/world). */
    const val FAITH_WORLD = "faith/world"
    const val FELLOWSHIP = "fellowship"
    const val CIRCLE_DETAIL = "fellowship_circle/{circleId}"
    const val CIRCLE_CREATE = "circle_create?space={space}"
    fun circleCreateRoute(space: String? = null) = "circle_create" + (space?.let { "?space=$it" } ?: "")
    fun circleDetailRoute(circleId: String) = "fellowship_circle/$circleId"
    const val FAITH_JOURNEY = "faith_journey"
    const val FAITH_SCRIPTURE = "faith_scripture"
    const val BIBLE = "bible?ref={ref}&search={search}"
    /** The one Bible place: Continue, Today's reading, how I feel, plans, study journal (ONE_PLACE §3). */
    const val BIBLE_HOME = "bible_home"
    /** A guided session on a passage. [kind] is a SessionKind key, or "walk" to choose SOAP or Verse by verse first. */
    const val BIBLE_SESSION = "bible_session?ref={ref}&kind={kind}&need={need}&plan={plan}&day={day}"
    const val BIBLE_JOURNAL = "bible_journal"
    const val DEVOTIONAL = "devotional?play={play}&note={note}"
    fun devotionalRoute(play: String? = null) = "devotional" + (play?.let { "?play=$it" } ?: "")
    /** A saved devotional, opened as it was — never rewritten. */
    fun pastDevotionalRoute(noteId: String) = "devotional?note=$noteId"
    const val DEVOTIONAL_ARCHIVE = "devotional_archive"
    /** Study beside a note: a sermon's timeline and transcript, or a Bible passage. */
    const val STUDY = "study/{noteId}?meeting={meeting}&ref={ref}"
    fun studyRoute(noteId: String, meetingId: String? = null, passageId: String? = null) =
        "study/$noteId" + listOfNotNull(meetingId?.let { "meeting=$it" }, passageId?.let { "ref=$it" }).joinToString("&", prefix = "?").takeIf { meetingId != null || passageId != null }.orEmpty()
    const val STORIES = "stories?start={start}"
    const val SHARE = "share"
    const val PLANS = "reading_plans"
    /** Sermons as a church (feature/faith/sermons), and one sermon's page. */
    const val SERMONS = "faith/sermons"
    const val STILL = "faith/still"
    const val VERSE = "faith/verse"
    const val FAITH_STUDY = "faith/study"
    const val FAITH_MAKE = "faith/make"
    const val PRAY_WAYS = "faith/pray/ways"
    const val PRAYER_GARDEN = "faith/pray/garden"
    const val FAITH_WRITE = "faith/write"
    const val LOOK_BACK = "faith/lookback"
    const val PRAYER_REMINDERS = "faith/pray/reminders"
    const val SERMON_PAGE = "faith/sermon/{noteId}"
    fun sermonPageRoute(noteId: String) = "faith/sermon/$noteId"
    const val PRAYER_LIST = "prayer_list"
    const val TASKS = "tasks"
    /** Tasks opened straight onto one task or one list (Work, reminders, links). Back goes to Tasks home. */
    const val TASKS_OPEN = "tasks/open?task={task}&list={list}"
    fun tasksOpenRoute(taskId: String? = null, listId: String? = null) =
        "tasks/open" + listOfNotNull(taskId?.let { "task=$it" }, listId?.let { "list=$it" }).joinToString("&", prefix = "?").takeIf { taskId != null || listId != null }.orEmpty()
    /** Plan my day, straight away. */
    const val TASKS_PLAN = "tasks/plan"
    const val APPEARANCE = "appearance"
    const val LANGUAGE = "language"
    const val PRAY = "pray?mode={mode}"
    const val SETUP = "setup"
    // Work (docs/PLAN_PROFESSIONAL.md §6–7).
    const val WORK = "work"
    /** Work as a list: the page the town's "List view" opens. */
    const val WORK_LIST = "work_list"
    /** A project's page in the town, built from its notes. */
    const val PROJECT_PICTURE = "town/project/{projectId}"
    fun projectPictureRoute(projectId: String) = "town/project/${android.net.Uri.encode(projectId)}"
    /** One Personal page per capability (feature/personal/garden/GardenPlace.kt), opened from the garden and the menu. */
    const val GARDEN_PLACE = "garden/{place}"
    fun gardenPlaceRoute(place: String) = "garden/$place"
    const val WORK_ALL = "work_all?tab={tab}"
    const val WORK_PERSON = "work_person/{personId}"
    const val PROJECT = "project/{projectId}"
    const val WRAP_UP = "wrapup/{meetingId}?compose={compose}"
    const val WORK_SETTINGS = "work_settings"
    /** The Scheduler: book a meeting from a request. [project] (optional) draws the agenda from that project. */
    const val SCHEDULER = "scheduler?project={project}"
    fun schedulerRoute(projectId: String? = null) = "scheduler" + (projectId?.let { "?project=" + android.net.Uri.encode(it) } ?: "")
    /** The Work Inbox: things shared into the app, waiting to be filed. */
    const val WORK_INBOX = "work_inbox"
    /** The Inbox opened from the Add page: [projectId] keeps what is added in that project; [start] is "voice" or "file". */
    const val WORK_INBOX_ADD = "work_inbox/add?project={project}&start={start}"
    fun workInboxAdd(projectId: String?, start: String) =
        "work_inbox/add?start=$start" + (projectId?.let { "&project=" + android.net.Uri.encode(it) } ?: "")
    /** Drop it in: split pasted or shared text into pieces, review, file. */
    const val DROP_IT_IN = "work_drop?project={project}"

    /** The paste screen, read against [projectId] when one is given. */
    fun dropItIn(projectId: String? = null): String = if (projectId == null) "work_drop" else "work_drop?project=$projectId"
    /** A document read on the phone (PDF or scan) from the Work Inbox, optionally opened at a page. */
    const val DOCUMENT = "work/document/{itemId}?page={page}"
    fun documentRoute(itemId: String, page: Int? = null) = "work/document/$itemId" + (page?.let { "?page=$it" } ?: "")
    /** Imports a file already in the app (an inbox audio item) as a recording. */
    const val IMPORT_FILE = "import_file/{path}?type={type}"
    /** [type] is an optional RecordingType name to pre-select (the YouTube link sheet sets it). */
    fun importFileRoute(path: String, type: String? = null) =
        "import_file/" + java.net.URLEncoder.encode(path, "UTF-8") + (type?.let { "?type=$it" } ?: "")
    /** One context page for a person, an organisation or a project (D5.2). */
    const val CONTEXT = "context/{type}/{id}"
    /** An Intelligence Brief: [kind] is a BriefKind name, and the id is the meeting, organisation, project or person ("-" for the weekly one). */
    const val WEEKLY_REVIEW = "work/review"
    /** The Friday wrap (Insights): the week's numbers and the Friday sweep. */
    const val FRIDAY_WRAP = "work/friday"
    const val BRIEF = "brief/{kind}/{id}"
    fun brief(kind: com.craftflowtechnologies.meetingmind.core.work.BriefKind, id: String = "-") = "brief/${kind.name}/${android.net.Uri.encode(id)}"
    fun context(type: com.craftflowtechnologies.meetingmind.core.work.ContextType, id: String) = "context/${type.name}/$id"
    fun workAllRoute(tab: String) = "work_all?tab=$tab"
    fun workPersonRoute(personId: String) = "work_person/$personId"
    fun projectRoute(projectId: String) = "project/$projectId"
    /** Make a page for a project: who it is for, then the composed page (S8). */
    const val PROJECT_PAGE_NEW = "project/{projectId}/pages/new"
    fun projectPageNewRoute(projectId: String) = "project/${android.net.Uri.encode(projectId)}/pages/new"
    /** One saved page of a project (S8). */
    const val PROJECT_PAGE = "project/{projectId}/pages/{pageId}"
    fun projectPageRoute(projectId: String, pageId: String) = "project/${android.net.Uri.encode(projectId)}/pages/${android.net.Uri.encode(pageId)}"
    /** [compose] opens the follow-up composer straight away (Follow-ups to send). */
    fun wrapUpRoute(meetingId: String, compose: Boolean = false) = "wrapup/$meetingId" + if (compose) "?compose=true" else ""
    fun prayRoute(mode: String? = null) = "pray" + (mode?.let { "?mode=$it" } ?: "")

    fun storiesRoute(start: String? = null) = "stories" + (start?.let { "?start=$it" } ?: "")

    /** Sentinel used when [MEETING_DETAIL]'s optional startAtMs query arg is absent — NavType.LongType has no nullable variant. */
    const val NO_START_AT_MS = -1L


    /** Records into an existing note ("Record here"). */
    fun recordIntoNoteRoute(noteId: String) = "recording?noteId=$noteId"

    /** Opens the recorder with [type] already picked. */
    fun recordTypeRoute(type: com.craftflowtechnologies.meetingmind.core.model.RecordingType) = "recording?type=${type.name}"

    /** The recorder with [type] and [title] filled in, for an event with no note yet ("Starting now — record?"). */
    fun recordTitledRoute(type: com.craftflowtechnologies.meetingmind.core.model.RecordingType, title: String) =
        "recording?type=${type.name}&title=${android.net.Uri.encode(title)}"

    /** Records into [noteId] with its type, title and speaker count filled in (a calendar event). */
    fun recordEventRoute(noteId: String, type: com.craftflowtechnologies.meetingmind.core.model.RecordingType, title: String, speakers: Int?) =
        "recording?noteId=$noteId&type=${type.name}&title=${android.net.Uri.encode(title)}" +
            (speakers?.let { "&speakers=$it" } ?: "")

    /** The Bible reader, at [reference] (a USFM passage id such as "JHN.3.16") or where it was left. */
    fun bibleRoute(reference: String? = null, search: Boolean = false) =
        "bible?search=$search" + (reference?.let { "&ref=$it" } ?: "")

    /** A guided session on [passageId] (a USFM passage id such as "JHN.3.16"). [need] is a Need key; [plan]/[day] mark a plan day read when finished. */
    fun bibleSessionRoute(passageId: String, kind: String, need: String? = null, plan: String? = null, day: Int? = null) =
        "bible_session?ref=$passageId&kind=$kind" + (need?.let { "&need=$it" } ?: "") + (plan?.let { "&plan=$it" } ?: "") + (day?.let { "&day=$it" } ?: "")

    fun notebookRoute(notebookId: String) = "notebook/$notebookId"

    /**
     * [openMediaPicker] opens the photo picker as the note appears (Create → Photo or video). [view] picks the view
     * the note opens on; null keeps the person's saved choice and leaves the route without a `view` argument.
     */
    fun noteRoute(noteId: String, openMediaPicker: Boolean = false, view: NoteOpenView? = null): String =
        "note/$noteId?media=$openMediaPicker" + (view?.let { "&view=${it.name}" } ?: "")

    /**
     * Stands in for a missing or blank audio path. The NavHost can only match a non-empty path
     * segment, so an empty one would make the navigation itself throw. No absolute path can equal it.
     */
    const val NO_AUDIO_PATH_SEGMENT = "none"

    fun processingRoute(meetingId: String, audioPath: String, durationMs: Long): String {
        val segment = if (audioPath.isBlank()) NO_AUDIO_PATH_SEGMENT else java.net.URLEncoder.encode(audioPath, "UTF-8")
        return "processing/$meetingId/$segment/$durationMs"
    }

    /** The audio path a processing route carries, back in its own form; "" when none was recorded. */
    fun processingAudioPath(segment: String): String =
        if (segment == NO_AUDIO_PATH_SEGMENT) "" else runCatching { java.net.URLDecoder.decode(segment, "UTF-8") }.getOrDefault(segment)

    /** [startAtMs] deep-links straight to a specific transcript moment — e.g. from a search
     * result — instead of just opening the recording at its Overview tab. */
    fun meetingDetailRoute(meetingId: String, startAtMs: Long? = null): String {
        return if (startAtMs != null) "meeting_detail/$meetingId?startAtMs=$startAtMs" else "meeting_detail/$meetingId"
    }
}
