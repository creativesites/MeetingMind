package com.craftflowtechnologies.meetingmind.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.migration.Migration

@Database(
    entities = [
        MeetingEntity::class,
        TranscriptSegmentEntity::class,
        SpeakerEntity::class,
        ActionItemEntity::class,
        DecisionEntity::class,
        QuestionEntity::class,
        FollowUpEntity::class,
        TopicEntity::class,
        EmbeddingEntity::class,
        AiModelEntity::class,
        ProcessingJobEntity::class,
        ChatMessageEntity::class,
        VocabularyEntity::class,
        AiJobEntity::class,
        NotebookEntity::class,
        NoteEntity::class,
        NoteBlockEntity::class,
        AttachmentEntity::class,
        TagEntity::class,
        NoteTagCrossRef::class,
        NoteLinkEntity::class,
        ScriptureRefEntity::class,
        ScriptureCollectionEntity::class,
        ScriptureCollectionItemEntity::class,
        NoteAiJobEntity::class,
        NoteVersionEntity::class,
        PersonEntity::class,
        TaskEntity::class,
        NotePersonCrossRef::class,
        NoteFtsEntity::class,
        TranscriptFtsEntity::class,
        ItemEntity::class,
        ItemEvidenceEntity::class,
        ItemLinkEntity::class,
        ItemEventEntity::class,
        ProjectMemberEntity::class,
        SegmentSignalEntity::class,
        BriefEntity::class,
        MemoryStoryEntity::class,
        InboxItemEntity::class,
        LearningSessionEntity::class,
        LearningConceptEntity::class,
        LearningActivityEntity::class,
        ActivityAttemptEntity::class,
        ReviewScheduleEntity::class,
        LearningGoalEntity::class,
        CreateCardEntity::class,
        RecordingMarkerEntity::class,
        LegacyNoteMarkEntity::class,
        TranscriptTranslationEntity::class,
        TaskSectionEntity::class,
        TaskLabelEntity::class,
        TaskLabelLinkEntity::class,
        TaskFtsEntity::class,
        DocumentPageEntity::class,
        DocumentPageFtsEntity::class,
        PracticeEntity::class,
        PracticeDayEntity::class,
        PersonalRoutineEntity::class,
        RoutineStepEntity::class,
        RoutineCompletionEntity::class,
        GrowthEnrollmentEntity::class,
        GrowthStepProgressEntity::class,
        PersonalDailyPlanEntity::class,
        ProjectPageEntity::class,
        NoteKnowledgeEntity::class,
        ZuriBatchEntity::class,
        ZuriNewEntity::class,
        ZuriMemoryEntity::class,
        ZuriReadEntity::class,
        NoteCleanEntity::class
    ],
    version = MeetMindDatabase.VERSION,
    exportSchema = true
)
abstract class MeetMindDatabase : RoomDatabase() {
    abstract fun meetingDao(): MeetingDao
    abstract fun transcriptTranslationDao(): TranscriptTranslationDao
    abstract fun workDao(): WorkDao
    abstract fun itemDao(): ItemDao
    abstract fun signalDao(): SignalDao
    abstract fun briefDao(): BriefDao
    abstract fun inboxDao(): InboxDao
    abstract fun documentPageDao(): DocumentPageDao
    abstract fun createCardDao(): CreateCardDao
    abstract fun memoryStoryDao(): MemoryStoryDao
    abstract fun transcriptDao(): TranscriptDao
    abstract fun speakerDao(): SpeakerDao
    abstract fun actionItemDao(): ActionItemDao
    abstract fun decisionDao(): DecisionDao
    abstract fun questionDao(): QuestionDao
    abstract fun followUpDao(): FollowUpDao
    abstract fun topicDao(): TopicDao
    abstract fun embeddingDao(): EmbeddingDao
    abstract fun aiModelDao(): AiModelDao
    abstract fun processingJobDao(): ProcessingJobDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun vocabularyDao(): VocabularyDao
    abstract fun aiJobDao(): AiJobDao
    abstract fun notebookDao(): NotebookDao
    abstract fun noteDao(): NoteDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun scriptureDao(): ScriptureDao
    abstract fun peopleDao(): PeopleDao
    abstract fun taskDao(): TaskDao
    abstract fun searchDao(): SearchDao
    abstract fun recordingMarkerDao(): RecordingMarkerDao
    abstract fun legacyNoteMarkDao(): LegacyNoteMarkDao
    abstract fun noteAiJobDao(): NoteAiJobDao
    abstract fun noteVersionDao(): NoteVersionDao
    abstract fun learningSessionDao(): LearningSessionDao
    abstract fun learningConceptDao(): LearningConceptDao
    abstract fun learningActivityDao(): LearningActivityDao
    abstract fun activityAttemptDao(): ActivityAttemptDao
    abstract fun reviewScheduleDao(): ReviewScheduleDao
    abstract fun learningGoalDao(): LearningGoalDao
    abstract fun practiceDao(): PracticeDao
    abstract fun personalGrowthDao(): PersonalGrowthDao
    abstract fun projectPageDao(): ProjectPageDao
    abstract fun noteKnowledgeDao(): NoteKnowledgeDao
    abstract fun zuriDao(): ZuriDao

    companion object {
        @Volatile
        private var INSTANCE: MeetMindDatabase? = null

        /**
         * Adds real speaker-diarization and meeting-intelligence columns/tables (Phase 2).
         * `action_items`/`decisions`/`questions` are rebuilt (never populated by any real code
         * path before this phase — [com.craftflowtechnologies.meetingmind.ai.llm.UnavailableMeetingIntelligenceEngine] was
         * always the default, so these tables are guaranteed empty; no data-preserving INSERT is
         * needed). `meetings`/`transcript_segments`/`speakers` keep their real on-device data —
         * `speakers` only gains columns, nothing is dropped or rebuilt.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE speakers ADD COLUMN speakerIndex INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE speakers ADD COLUMN confidence REAL")

                db.execSQL("DROP TABLE IF EXISTS action_items")
                db.execSQL(
                    """
                    CREATE TABLE action_items (
                        id TEXT NOT NULL PRIMARY KEY,
                        meetingId TEXT NOT NULL,
                        task TEXT NOT NULL,
                        assigneeSpeakerId TEXT,
                        assigneeName TEXT,
                        deadline TEXT,
                        confidence REAL,
                        isCompleted INTEGER NOT NULL,
                        sourceSegmentIdsJson TEXT NOT NULL DEFAULT '[]',
                        FOREIGN KEY(meetingId) REFERENCES meetings(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_action_items_meetingId ON action_items(meetingId)")

                db.execSQL("DROP TABLE IF EXISTS decisions")
                db.execSQL(
                    """
                    CREATE TABLE decisions (
                        id TEXT NOT NULL PRIMARY KEY,
                        meetingId TEXT NOT NULL,
                        text TEXT NOT NULL,
                        type TEXT NOT NULL DEFAULT 'DISCUSSION',
                        confidence REAL,
                        sourceSegmentIdsJson TEXT NOT NULL DEFAULT '[]',
                        FOREIGN KEY(meetingId) REFERENCES meetings(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_decisions_meetingId ON decisions(meetingId)")

                db.execSQL("DROP TABLE IF EXISTS questions")
                db.execSQL(
                    """
                    CREATE TABLE questions (
                        id TEXT NOT NULL PRIMARY KEY,
                        meetingId TEXT NOT NULL,
                        text TEXT NOT NULL,
                        askedBySpeakerId TEXT,
                        resolved INTEGER NOT NULL,
                        answer TEXT,
                        sourceSegmentIdsJson TEXT NOT NULL DEFAULT '[]',
                        FOREIGN KEY(meetingId) REFERENCES meetings(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_questions_meetingId ON questions(meetingId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS follow_ups (
                        id TEXT NOT NULL PRIMARY KEY,
                        meetingId TEXT NOT NULL,
                        description TEXT NOT NULL,
                        ownerSpeakerId TEXT,
                        deadline TEXT,
                        sourceSegmentIdsJson TEXT NOT NULL DEFAULT '[]',
                        FOREIGN KEY(meetingId) REFERENCES meetings(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_follow_ups_meetingId ON follow_ups(meetingId)")

                db.execSQL("ALTER TABLE ai_models ADD COLUMN contextLengthTokens INTEGER")
                db.execSQL("ALTER TABLE processing_jobs ADD COLUMN stage TEXT NOT NULL DEFAULT 'IDLE'")
            }
        }

        /**
         * Adds the Recording Type / custom AI focus context fields (Phase 3A) — existing meetings
         * default to GENERAL (no fabricated type is inferred for past recordings).
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE meetings ADD COLUMN recordingType TEXT NOT NULL DEFAULT 'GENERAL'")
                db.execSQL("ALTER TABLE meetings ADD COLUMN customContext TEXT")
            }
        }

        /**
         * Adds real transcript-editing support (Phase 3B): [TranscriptSegmentEntity.isUserEdited]
         * marks a segment a person has hand-corrected, defaulting to false for every existing
         * segment — nothing already transcribed is retroactively (and wrongly) flagged as edited.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transcript_segments ADD COLUMN isUserEdited INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * Adds real speaker-count context (Phase 4): what the user actually told MeetingMind about
         * expected speakers, captured at recording/import time or via the before-processing prompt,
         * so it can be reused instead of asked for twice and so the pipeline can skip diarization
         * entirely for a confirmed single-speaker recording. Nullable with no default — existing
         * meetings correctly have no stated preference, never a fabricated one.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE meetings ADD COLUMN speakerCountPreference INTEGER")
            }
        }

        /**
         * Adds [TranscriptSegmentEntity.cleanedText] (Intelligence Orchestration Layer, Stage B):
         * the cached output of [com.craftflowtechnologies.meetingmind.ai.pipeline.TranscriptCleanupEngine], kept separate
         * from the real ASR/user-edited [TranscriptSegmentEntity.text] it was derived from. Nullable
         * with no default — every existing segment correctly has no cached cleanup yet rather than
         * a fabricated one; it's computed lazily on next processing.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transcript_segments ADD COLUMN cleanedText TEXT")
            }
        }

        /**
         * Adds [TranscriptSegmentEntity.sourceSegmentIdsJson] (Intelligence Orchestration Layer,
         * Stage B follow-up: transcript structure fix): the raw ASR fragment id(s) a persisted
         * paragraph was merged from, so provenance survives even though individual raw fragments
         * are never persisted as their own rows. Defaults every existing row to `'[]'` — an honest
         * "unknown, this paragraph predates provenance tracking" rather than a fabricated guess.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transcript_segments ADD COLUMN sourceSegmentIdsJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        /**
         * Adds [TranscriptSegmentEntity.wordsJson] (Recording page redesign, phase 5): real
         * per-word timestamps from sherpa-onnx's `OfflineRecognizerResult.tokens`/`.timestamps`
         * (both genuinely present — see ai/asr/SherpaParakeetSpeechRecognizer), enabling tap-to-
         * seek at word granularity. Defaults every existing row to `'[]'` — an honest "this
         * segment predates word-level timing" rather than a fabricated guess. Deliberately not a
         * confidence field: sherpa-onnx's result type has no score/confidence at all, verified
         * against the actual v1.13.6 Kotlin API, so this phase does not attempt one.
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transcript_segments ADD COLUMN wordsJson TEXT NOT NULL DEFAULT '[]'")
            }
        }

        /**
         * Adds [ChatMessageEntity.readSegmentCount] (Recording page redesign, phase 7): how many
         * transcript segments were actually retrieved as context for an Ask AI answer — the
         * "read N of M segments" honesty line. Also the phase that fixed
         * [com.craftflowtechnologies.meetingmind.core.domain.AskMeetingUseCase] always passing an empty retrieval list.
         * Defaults every existing row to 0 — an honest "unknown, this answer predates retrieval
         * tracking" rather than a fabricated count.
         */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN readSegmentCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * Adds the `vocabulary` table (Phase 15 §4): learned surfaceForm -> canonicalForm
         * corrections, first populated from Replace All. A brand-new table, so nothing to
         * preserve — every existing install correctly starts with zero learned terms rather than
         * a fabricated seed list.
         */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vocabulary (
                        id TEXT NOT NULL PRIMARY KEY,
                        surfaceForm TEXT NOT NULL,
                        canonicalForm TEXT NOT NULL,
                        type TEXT NOT NULL,
                        confidence REAL NOT NULL,
                        source TEXT NOT NULL,
                        frequency INTEGER NOT NULL,
                        lastConfirmedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_vocabulary_surfaceForm ON vocabulary(surfaceForm)")
            }
        }

        /**
         * Adds the `ai_jobs` table (Phase 15 §5): persisted background AI Tools runs, so a job
         * survives process death instead of being tied to a ViewModel's `viewModelScope`. A
         * brand-new table — nothing to preserve.
         */
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS ai_jobs (
                        id TEXT NOT NULL PRIMARY KEY,
                        meetingId TEXT NOT NULL,
                        toolType TEXT NOT NULL,
                        status TEXT NOT NULL,
                        progressPercent INTEGER NOT NULL DEFAULT 0,
                        progressStep TEXT NOT NULL DEFAULT '',
                        inputPayloadJson TEXT NOT NULL DEFAULT '{}',
                        resultPayloadJson TEXT,
                        errorMessage TEXT,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        retryCount INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(meetingId) REFERENCES meetings(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_ai_jobs_meetingId ON ai_jobs(meetingId)")
            }
        }

        /**
         * Records how each meeting was actually processed (canonical-transcript overhaul).
         *
         * Every column is added with a default, so existing meetings migrate untouched and stay
         * fully readable: an older transcript reports `processingVersion = 0`, which is how a
         * later build can tell that it predates the word-centric pipeline and was therefore
         * produced by the code path that fragmented sentences — without having to guess from its
         * contents.
         *
         * No table is added for words or speaker turns. Words are already persisted inside
         * `transcript_segments.wordsJson`, which the overhaul extended to round-trip word ids,
         * speakers, attribution confidence and source engine; speaker turns are derivable from
         * those words. A second copy of the same data, with no reader, would be a schema to keep
         * in sync for nothing.
         */
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE meetings ADD COLUMN processingProfile TEXT NOT NULL DEFAULT 'OFFLINE'")
                db.execSQL("ALTER TABLE meetings ADD COLUMN transcriptionEngine TEXT")
                db.execSQL("ALTER TABLE meetings ADD COLUMN transcriptionModelId TEXT")
                db.execSQL("ALTER TABLE meetings ADD COLUMN processingVersion INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE meetings ADD COLUMN qualityMetricsJson TEXT")
            }
        }

        /** The notebook every migrated recording's note is filed in. */
        const val DEFAULT_NOTEBOOK_ID = "notebook_my_notes"

        /**
         * Adds the notes schema (docs/PLAN_V1.md §2) and gives every existing recording a note.
         *
         * Nothing is moved or dropped. Each recording gets a note with the same title, type and
         * dates, holding a single RECORDING block that points back at it, and the recording is
         * linked to its note through the new `meetings.noteId`. All of it lands in a "My Notes"
         * notebook so the library is never empty after an upgrade.
         *
         * The CREATE statements must match the entities in NoteEntities.kt exactly; Room checks
         * on open, and `NoteSchemaTest` checks in CI.
         */
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                NOTES_SCHEMA_SQL.forEach { db.execSQL(it) }

                db.execSQL("ALTER TABLE meetings ADD COLUMN noteId TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_meetings_noteId ON meetings(noteId)")

                val now = System.currentTimeMillis()
                db.execSQL(
                    "INSERT OR IGNORE INTO notebooks (id, name, space, colorHex, icon, createdAt, updatedAt, archivedAt, sortOrder) " +
                        "VALUES (?, 'My Notes', 'PERSONAL', NULL, NULL, ?, ?, NULL, 0)",
                    arrayOf<Any>(DEFAULT_NOTEBOOK_ID, now, now)
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO notes (id, title, workflow, notebookId, createdAt, updatedAt, eventDate,
                        pinned, isPrivate, status, answeredAt, metadataJson, archivedAt, plainText)
                    SELECT 'note_' || id, title, recordingType, ?, createdAt, updatedAt, createdAt,
                        0, CASE WHEN recordingType = 'JOURNAL' THEN 1 ELSE 0 END, 'OPEN', NULL, '{}', NULL,
                        COALESCE(summaryText, '')
                    FROM meetings
                    """.trimIndent(),
                    arrayOf<Any>(DEFAULT_NOTEBOOK_ID)
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO note_blocks (id, noteId, position, type, text, spans, payloadJson, source,
                        sourceSegmentIdsJson, sectionKey, isUserEdited, indent, checked, updatedAt)
                    SELECT 'block_rec_' || id, 'note_' || id, 0, 'RECORDING', '', '',
                        '{"meetingId":"' || REPLACE(id, '"', '') || '"}', 'TRANSCRIPT', '[]', 'recording', 0, 0, 0, updatedAt
                    FROM meetings
                    """.trimIndent()
                )
                db.execSQL("UPDATE meetings SET noteId = 'note_' || id")
            }
        }

        /** Note AI jobs (M9). Must match [NoteAiJobEntity] exactly; `NoteAiMigrationTest` checks. */
        internal val NOTE_AI_SCHEMA_SQL: List<String> = listOf(
            """CREATE TABLE IF NOT EXISTS `note_ai_jobs` (`id` TEXT NOT NULL, `targetKind` TEXT NOT NULL, `targetId` TEXT NOT NULL,
                `tool` TEXT NOT NULL, `status` TEXT NOT NULL, `inputJson` TEXT NOT NULL, `resultJson` TEXT, `errorMessage` TEXT,
                `engine` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))""",
            "CREATE INDEX IF NOT EXISTS `index_note_ai_jobs_targetId` ON `note_ai_jobs` (`targetId`)"
        )

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                NOTE_AI_SCHEMA_SQL.forEach { db.execSQL(it) }
            }
        }

        /**
         * Schema 15 (docs/PRD_M0.md §4.2): the Trash (`deletedAt`), drafts as an indexed column
         * instead of a `LIKE` over metadata, the library's index, and version history.
         */
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `isDraft` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `notes` ADD COLUMN `deletedAt` INTEGER")
                db.execSQL("ALTER TABLE `notebooks` ADD COLUMN `deletedAt` INTEGER")
                // Must match how NoteCodec.encodeMap writes the draft key.
                db.execSQL("UPDATE `notes` SET `isDraft` = 1 WHERE `metadataJson` LIKE '%\"draft\":\"1\"%'")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_workflow` ON `notes` (`workflow`)")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_notes_deletedAt_archivedAt_isDraft_pinned_updatedAt` " +
                        "ON `notes` (`deletedAt`, `archivedAt`, `isDraft`, `pinned`, `updatedAt`)"
                )
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `note_versions` (`id` TEXT NOT NULL, `noteId` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL, `reason` TEXT NOT NULL, `label` TEXT, `title` TEXT NOT NULL,
                        `blocks` BLOB NOT NULL, `byteSize` INTEGER NOT NULL, PRIMARY KEY(`id`),
                        FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"""
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_versions_noteId_createdAt` ON `note_versions` (`noteId`, `createdAt`)")
            }
        }

        /**
         * 15 → 16 (Faith spec slices E and F): people, tasks with reminders, note↔person links,
         * and full-text indexes over notes and transcripts. Only adds; nothing existing changes.
         * The FTS tables and triggers are Room's own generated SQL (schemas/…/16.json), then filled
         * from the existing rows with 'rebuild'.
         */
        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_15_16_SQL.forEach { db.execSQL(it) }
                db.execSQL("INSERT INTO notes_fts(notes_fts) VALUES ('rebuild')")
                db.execSQL("INSERT INTO transcript_fts(transcript_fts) VALUES ('rebuild')")
            }
        }

        /**
         * Work (docs/PLAN_PROFESSIONAL.md §10): people gain organisations, contact details, aliases
         * and privacy; tasks can be owed by someone else; speakers point at people; notebooks can
         * be projects; recordings remember their Wrap-up. Columns only — nothing is rewritten.
         */
        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_16_17_SQL.forEach { db.execSQL(it) }
                // Findings from before the Wrap-up existed don't ask to be reviewed.
                db.execSQL("UPDATE meetings SET reviewedAt = updatedAt WHERE status = 'READY'")
            }
        }

        /**
         * Direction v2's context model: items with their evidence, links and change log, project
         * members, and an organisation's domains, description, URLs, logo and properties. New
         * tables and columns only — nothing is dropped or rebuilt.
         */
        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_17_18_SQL.forEach { db.execSQL(it) }
            }
        }

        /** Signals with evidence, per paragraph (docs/PLAN_PROFESSIONAL.md D6). A new table and its indices only. */
        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_18_19_SQL.forEach { db.execSQL(it) }
            }
        }

        /** Cached brief prose and monthly memory stories (docs/PLAN_PROFESSIONAL.md D5). Two new tables and an index only. */
        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_19_20_SQL.forEach { db.execSQL(it) }
            }
        }

        /** The Work Inbox (docs/PLAN_PROFESSIONAL.md D7). A new table and its index only. */
        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_20_21_SQL.forEach { db.execSQL(it) }
            }
        }

        /** Create (Spark v2): the "My creations" gallery. A new table and its indexes only. */
        val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_23_24_SQL.forEach { db.execSQL(it) }
            }
        }

        internal val MIGRATION_23_24_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `create_cards` (`id` TEXT NOT NULL, `source` TEXT NOT NULL, `sourceText` TEXT NOT NULL, `sourceRef` TEXT, `vibe` TEXT NOT NULL, `text` TEXT NOT NULL, `scriptureRef` TEXT, `scriptureVersionId` INTEGER, `format` TEXT NOT NULL, `designJson` TEXT NOT NULL, `versionsJson` TEXT NOT NULL, `pinned` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_create_cards_updatedAt` ON `create_cards` (`updatedAt`)",
            "CREATE INDEX IF NOT EXISTS `index_create_cards_pinned` ON `create_cards` (`pinned`)"
        )

        /** Fellowship Circles: Tier 2 (docs/PLAN_V2.md §F8). Circles, members, prayers, testimonies, sermons. */
        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_22_23_SQL.forEach { db.execSQL(it) }
            }
        }

        internal val MIGRATION_22_23_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `circles` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL DEFAULT '', `avatarEmoji` TEXT NOT NULL DEFAULT '🕊️', `inviteCode` TEXT NOT NULL, `encryptionKeyBase64` TEXT NOT NULL, `createdByMemberId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `memberCount` INTEGER NOT NULL DEFAULT 1, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_circles_createdAt` ON `circles` (`createdAt`)",
            "CREATE TABLE IF NOT EXISTS `circle_members` (`id` TEXT NOT NULL, `circleId` TEXT NOT NULL, `displayName` TEXT NOT NULL, `role` TEXT NOT NULL DEFAULT 'MEMBER', `joinedAt` INTEGER NOT NULL, `isSelf` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`), FOREIGN KEY(`circleId`) REFERENCES `circles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_circle_members_circleId` ON `circle_members` (`circleId`)",
            "CREATE INDEX IF NOT EXISTS `index_circle_members_isSelf` ON `circle_members` (`isSelf`)",
            "CREATE TABLE IF NOT EXISTS `circle_prayers` (`id` TEXT NOT NULL, `circleId` TEXT NOT NULL, `authorName` TEXT NOT NULL, `authorId` TEXT NOT NULL, `requestText` TEXT NOT NULL, `isUrgent` INTEGER NOT NULL DEFAULT 0, `status` TEXT NOT NULL DEFAULT 'ACTIVE', `prayerCount` INTEGER NOT NULL DEFAULT 0, `prayedByMe` INTEGER NOT NULL DEFAULT 0, `answeredAt` INTEGER, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`circleId`) REFERENCES `circles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_circle_prayers_circleId` ON `circle_prayers` (`circleId`)",
            "CREATE INDEX IF NOT EXISTS `index_circle_prayers_status` ON `circle_prayers` (`status`)",
            "CREATE INDEX IF NOT EXISTS `index_circle_prayers_createdAt` ON `circle_prayers` (`createdAt`)",
            "CREATE TABLE IF NOT EXISTS `circle_testimonies` (`id` TEXT NOT NULL, `circleId` TEXT NOT NULL, `authorName` TEXT NOT NULL, `authorId` TEXT NOT NULL, `title` TEXT NOT NULL, `storyText` TEXT NOT NULL, `scriptureRef` TEXT, `prayerRequestId` TEXT, `praiseCount` INTEGER NOT NULL DEFAULT 0, `praisedByMe` INTEGER NOT NULL DEFAULT 0, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`circleId`) REFERENCES `circles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_circle_testimonies_circleId` ON `circle_testimonies` (`circleId`)",
            "CREATE INDEX IF NOT EXISTS `index_circle_testimonies_createdAt` ON `circle_testimonies` (`createdAt`)",
            "CREATE INDEX IF NOT EXISTS `index_circle_testimonies_prayerRequestId` ON `circle_testimonies` (`prayerRequestId`)",
            "CREATE TABLE IF NOT EXISTS `circle_sermons` (`id` TEXT NOT NULL, `circleId` TEXT NOT NULL, `title` TEXT NOT NULL, `preacher` TEXT, `scripturePassage` TEXT, `sermonDate` TEXT, `discussionGuideJson` TEXT NOT NULL DEFAULT '', `transcriptSummary` TEXT NOT NULL DEFAULT '', `audioDurationSec` INTEGER NOT NULL DEFAULT 0, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`circleId`) REFERENCES `circles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_circle_sermons_circleId` ON `circle_sermons` (`circleId`)",
            "CREATE INDEX IF NOT EXISTS `index_circle_sermons_createdAt` ON `circle_sermons` (`createdAt`)"
        )

        /** Learning vertical: Release 1 (docs/PLAN_LEARNING.md). Sessions, concepts, activities, attempts, schedules. */
        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_21_22_SQL.forEach { db.execSQL(it) }
            }
        }

        /**
         * Source-owned recording markers (schema 25). Additive only: two new tables, one column on
         * meetings, and the legacy note-level marks copied out by [LegacyMarkMigration]. The notes'
         * own metadataJson is left as it was, so nothing is lost if this migration is reverted.
         */
        val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_24_25_SQL.forEach { db.execSQL(it) }
                LegacyMarkMigration.run(db)
            }
        }

        /**
         * Schema 26: Circles v1 is retired (docs/CIRCLES_DECISIONS.md, decision 10). Its tables only ever
         * existed on development builds, so they are dropped with no data migration (FAITH_V2 §6, decision 6).
         * Circles v2 keeps its data in Firestore and the Worker, not in this database.
         */
        val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_25_26_SQL.forEach { db.execSQL(it) }
            }
        }

        internal val MIGRATION_25_26_SQL: List<String> = listOf(
            "DROP TABLE IF EXISTS `circle_sermons`",
            "DROP TABLE IF EXISTS `circle_testimonies`",
            "DROP TABLE IF EXISTS `circle_prayers`",
            "DROP TABLE IF EXISTS `circle_members`",
            "DROP TABLE IF EXISTS `circles`",
        )

        internal val MIGRATION_24_25_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `recording_markers` (`id` TEXT NOT NULL, `meetingId` TEXT NOT NULL, `sequence` INTEGER NOT NULL, `timestampMs` INTEGER NOT NULL, `kind` TEXT NOT NULL, `text` TEXT, `sectionKey` TEXT, `resolvedSegmentId` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `createdDuringRecording` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`meetingId`) REFERENCES `meetings`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX IF NOT EXISTS `index_recording_markers_meetingId_timestampMs` ON `recording_markers` (`meetingId`, `timestampMs`)",
            "CREATE INDEX IF NOT EXISTS `index_recording_markers_meetingId_sequence` ON `recording_markers` (`meetingId`, `sequence`)",
            "CREATE TABLE IF NOT EXISTS `legacy_note_marks` (`id` TEXT NOT NULL, `noteId` TEXT NOT NULL, `ordinal` INTEGER NOT NULL, `status` TEXT NOT NULL, `rawKind` TEXT, `atMs` INTEGER, `text` TEXT, `rawJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_legacy_note_marks_noteId` ON `legacy_note_marks` (`noteId`)",
            "ALTER TABLE `meetings` ADD COLUMN `recordingOrder` INTEGER NOT NULL DEFAULT 0",
            "CREATE INDEX IF NOT EXISTS `index_meetings_noteId_recordingOrder` ON `meetings` (`noteId`, `recordingOrder`)",
            // Backfill: each recording's place is the count of earlier recordings on the same note, by creation time, then id.
            "UPDATE meetings SET recordingOrder = (SELECT COUNT(*) FROM meetings AS earlier WHERE earlier.noteId = meetings.noteId AND (earlier.createdAt < meetings.createdAt OR (earlier.createdAt = meetings.createdAt AND earlier.id < meetings.id))) WHERE noteId IS NOT NULL"
        )

        /**
         * Schema 27: Non-destructive transcript translation (Phase P3).
         * Adds `transcript_translations` table to store translated title, summary, and segment text
         * without mutating or replacing original verbatim transcript data.
         */
        val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_26_27_SQL.forEach { db.execSQL(it) }
            }
        }

        internal val MIGRATION_26_27_SQL: List<String> = listOf(
            """CREATE TABLE IF NOT EXISTS `transcript_translations` (
                `id` TEXT NOT NULL,
                `meetingId` TEXT NOT NULL,
                `sourceLanguage` TEXT NOT NULL,
                `targetLanguage` TEXT NOT NULL,
                `translationEngine` TEXT NOT NULL,
                `translatedTitle` TEXT,
                `translatedSummary` TEXT,
                `translatedSegmentsJson` TEXT NOT NULL DEFAULT '[]',
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`meetingId`) REFERENCES `meetings`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )""",
            "CREATE INDEX IF NOT EXISTS `index_transcript_translations_meetingId` ON `transcript_translations` (`meetingId`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_transcript_translations_meetingId_targetLanguage` ON `transcript_translations` (`meetingId`, `targetLanguage`)"
        )

        /**
         * Schema 28: Title provenance. Adds `meetings.titleSource`, defaulting existing rows to
         * `AI` — the value the app's previous behaviour implies — so upgrading never mass-retitles
         * a library. New rows record whether a title came from the model, real content, the date
         * fallback, the person, or an imported file's own name.
         */
        val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_27_28_SQL.forEach { db.execSQL(it) }
            }
        }

        internal val MIGRATION_27_28_SQL: List<String> = listOf(
            "ALTER TABLE `meetings` ADD COLUMN `titleSource` TEXT NOT NULL DEFAULT 'AI'"
        )

        /**
         * Schema 29: Work Inbox Redesign (Increment 1). Adds source tracking, media metadata,
         * transcription status, and meeting link to `inbox_items`.
         */
        val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_28_29_SQL.forEach { db.execSQL(it) }
            }
        }

        internal val MIGRATION_28_29_SQL: List<String> = listOf(
            "ALTER TABLE `inbox_items` ADD COLUMN `source` TEXT",
            "ALTER TABLE `inbox_items` ADD COLUMN `mediaDurationMs` INTEGER",
            "ALTER TABLE `inbox_items` ADD COLUMN `mediaThumbnailUri` TEXT",
            "ALTER TABLE `inbox_items` ADD COLUMN `transcriptionStatus` TEXT NOT NULL DEFAULT 'NONE'",
            "ALTER TABLE `inbox_items` ADD COLUMN `meetingId` TEXT"
        )

        /**
         * Schema 30: Learning vertical v2 substrate. Adds subject domain & signal counters to
         * `learning_sessions`, exam importance & formula LaTeX to `learning_concepts`, Teach-Back
         * rubrics to `learning_activities`, audio/attachment provenance to `activity_attempts`,
         * and the `learning_goals` table for exam readiness.
         */
        val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_29_30_SQL.forEach { db.execSQL(it) }
            }
        }

        internal val MIGRATION_29_30_SQL: List<String> = listOf(
            "ALTER TABLE `learning_sessions` ADD COLUMN `subjectDomain` TEXT NOT NULL DEFAULT 'GENERAL'",
            "ALTER TABLE `learning_sessions` ADD COLUMN `examSignalCount` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `learning_sessions` ADD COLUMN `unresolvedConfusionCount` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `learning_concepts` ADD COLUMN `examImportance` TEXT NOT NULL DEFAULT 'NORMAL'",
            "ALTER TABLE `learning_concepts` ADD COLUMN `formulaLatex` TEXT",
            "ALTER TABLE `learning_activities` ADD COLUMN `rubricJson` TEXT NOT NULL DEFAULT '[]'",
            "ALTER TABLE `activity_attempts` ADD COLUMN `audioPath` TEXT",
            "ALTER TABLE `activity_attempts` ADD COLUMN `attachmentId` TEXT",
            "CREATE TABLE IF NOT EXISTS `learning_goals` (`id` TEXT NOT NULL, `notebookId` TEXT, `title` TEXT NOT NULL, `examDateMs` INTEGER NOT NULL, `examFormat` TEXT NOT NULL DEFAULT 'MIXED', `sessionIdsJson` TEXT NOT NULL DEFAULT '[]', `topicWeightsJson` TEXT NOT NULL DEFAULT '{}', `pastPaperNoteId` TEXT, `dailyMinutesTarget` INTEGER NOT NULL DEFAULT 25, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`notebookId`) REFERENCES `notebooks`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_learning_goals_notebookId` ON `learning_goals` (`notebookId`)",
            "CREATE INDEX IF NOT EXISTS `index_learning_goals_examDateMs` ON `learning_goals` (`examDateMs`)"
        )

        /**
         * Schema 31 (work-vertical-design-spec R3 and R4). Additive only: the Tasks manager (list,
         * section, priority, label, subtask and recurrence columns, and task search), and on-device
         * document reading (per-page text, read progress, and page-cited evidence). Existing tasks
         * keep priority 4 (none) and the Inbox list (no list). Tasks that came from a note are filed in
         * that note's notebook. Work tasks (waiting on someone, or from a finding) get space WORK.
         */
        val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_30_31_SQL.forEach { db.execSQL(it) }
            }
        }

        internal val MIGRATION_30_31_SQL: List<String> = listOf(
            // Tasks manager columns (all with defaults, so existing rows stay valid).
            "ALTER TABLE `tasks` ADD COLUMN `priority` INTEGER NOT NULL DEFAULT 4",
            "ALTER TABLE `tasks` ADD COLUMN `parentId` TEXT",
            "ALTER TABLE `tasks` ADD COLUMN `listId` TEXT",
            "ALTER TABLE `tasks` ADD COLUMN `sectionId` TEXT",
            "ALTER TABLE `tasks` ADD COLUMN `position` REAL NOT NULL DEFAULT 0",
            "ALTER TABLE `tasks` ADD COLUMN `hasTime` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `tasks` ADD COLUMN `repeatRule` TEXT",
            "CREATE INDEX IF NOT EXISTS `index_tasks_listId` ON `tasks` (`listId`)",
            // Sections, labels and their links.
            "CREATE TABLE IF NOT EXISTS `task_sections` (`id` TEXT NOT NULL, `listId` TEXT NOT NULL, `name` TEXT NOT NULL, `position` REAL NOT NULL DEFAULT 0, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_task_sections_listId` ON `task_sections` (`listId`)",
            "CREATE TABLE IF NOT EXISTS `task_labels` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `color` TEXT, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `task_label_links` (`taskId` TEXT NOT NULL, `labelId` TEXT NOT NULL, PRIMARY KEY(`taskId`, `labelId`))",
            "CREATE INDEX IF NOT EXISTS `index_task_label_links_labelId` ON `task_label_links` (`labelId`)",
            // Backfill: a task from a note goes in that note's notebook; a work task is in the WORK space.
            "UPDATE `tasks` SET `listId` = (SELECT `n`.`notebookId` FROM `notes` `n` WHERE `n`.`id` = `tasks`.`noteId`) " +
                "WHERE `noteId` IS NOT NULL AND `listId` IS NULL " +
                "AND EXISTS (SELECT 1 FROM `notes` `n` WHERE `n`.`id` = `tasks`.`noteId` AND `n`.`notebookId` IS NOT NULL)",
            "UPDATE `tasks` SET `space` = 'WORK' WHERE `space` IS NULL AND (`waitingOn` = 1 OR `sourceItemId` IS NOT NULL)",
            // Full-text search over tasks, in the same external-content form as notes_fts.
            "CREATE VIRTUAL TABLE IF NOT EXISTS `tasks_fts` USING FTS4(`title` TEXT NOT NULL, `notes` TEXT NOT NULL, tokenize=unicode61, content=`tasks`)",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_tasks_fts_BEFORE_UPDATE BEFORE UPDATE ON `tasks` BEGIN DELETE FROM `tasks_fts` WHERE `docid`=OLD.`rowid`; END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_tasks_fts_BEFORE_DELETE BEFORE DELETE ON `tasks` BEGIN DELETE FROM `tasks_fts` WHERE `docid`=OLD.`rowid`; END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_tasks_fts_AFTER_UPDATE AFTER UPDATE ON `tasks` BEGIN INSERT INTO `tasks_fts`(`docid`, `title`, `notes`) VALUES (NEW.`rowid`, NEW.`title`, NEW.`notes`); END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_tasks_fts_AFTER_INSERT AFTER INSERT ON `tasks` BEGIN INSERT INTO `tasks_fts`(`docid`, `title`, `notes`) VALUES (NEW.`rowid`, NEW.`title`, NEW.`notes`); END",
            "INSERT INTO `tasks_fts`(`tasks_fts`) VALUES ('rebuild')",
            // Inbox items: read status and page progress.
            "ALTER TABLE `inbox_items` ADD COLUMN `readStatus` TEXT NOT NULL DEFAULT 'NONE'",
            "ALTER TABLE `inbox_items` ADD COLUMN `pageCount` INTEGER",
            "ALTER TABLE `inbox_items` ADD COLUMN `readPages` INTEGER NOT NULL DEFAULT 0",
            // Document pages, and their full-text index.
            "CREATE TABLE IF NOT EXISTS `document_pages` (`itemId` TEXT NOT NULL, `page` INTEGER NOT NULL, `text` TEXT NOT NULL, `source` TEXT NOT NULL, `confidence` REAL, `boxesJson` TEXT, PRIMARY KEY(`itemId`, `page`))",
            "CREATE VIRTUAL TABLE IF NOT EXISTS `document_pages_fts` USING FTS4(`text` TEXT NOT NULL, tokenize=unicode61, content=`document_pages`)",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_document_pages_fts_BEFORE_UPDATE BEFORE UPDATE ON `document_pages` BEGIN DELETE FROM `document_pages_fts` WHERE `docid`=OLD.`rowid`; END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_document_pages_fts_BEFORE_DELETE BEFORE DELETE ON `document_pages` BEGIN DELETE FROM `document_pages_fts` WHERE `docid`=OLD.`rowid`; END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_document_pages_fts_AFTER_UPDATE AFTER UPDATE ON `document_pages` BEGIN INSERT INTO `document_pages_fts`(`docid`, `text`) VALUES (NEW.`rowid`, NEW.`text`); END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_document_pages_fts_AFTER_INSERT AFTER INSERT ON `document_pages` BEGIN INSERT INTO `document_pages_fts`(`docid`, `text`) VALUES (NEW.`rowid`, NEW.`text`); END",
            // Evidence can cite a page and a box.
            "ALTER TABLE `item_evidence` ADD COLUMN `page` INTEGER",
            "ALTER TABLE `item_evidence` ADD COLUMN `boxJson` TEXT"
        )

        /**
         * Schema 32 (Your garden): practices, and the days they were kept. Additive only; no existing
         * table changes. A practice's repeating task is linked by its sourceItemId, not a foreign key.
         */
        val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_31_32_SQL.forEach { db.execSQL(it) }
            }
        }

        internal val MIGRATION_31_32_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `practices` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `sourceNoteId` TEXT, `sourceTitle` TEXT, `taskId` TEXT, `rhythm` TEXT NOT NULL, `remindMinutes` INTEGER, `checkInWeeks` INTEGER NOT NULL, `startedAt` INTEGER NOT NULL, `checkInAt` INTEGER, `state` TEXT NOT NULL, `endedAt` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `practice_days` (`practiceId` TEXT NOT NULL, `day` TEXT NOT NULL, `keptAt` INTEGER NOT NULL, PRIMARY KEY(`practiceId`, `day`))",
            "CREATE INDEX IF NOT EXISTS `index_practice_days_practiceId` ON `practice_days` (`practiceId`)"
        )

        /**
         * 32 → 33: two different builds shipped a schema 32. This branch's 32 added `practices` and
         * `practice_days`; `release/1.0-paid-launch` shipped a 32 with six Personal tables instead
         * (routines, growth, daily plans) and no practices. Room cannot tell them apart by number,
         * so a phone with the release's 32 refused to open (identity hash 214d8b9…). This step makes
         * both arrive at the same 33: it creates whatever practices tables are missing and leaves
         * every other table, the release's included, untouched. Never reuse a version number that
         * another branch has shipped; check `app/schemas` on every branch before bumping.
         */
        val MIGRATION_32_33 = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_31_32_SQL.forEach { db.execSQL(it) }
            }
        }

        /**
         * 33 → 34: the Personal growth and living-journal tables from `release/1.0-paid-launch`
         * (routines, ordered steps, resumable completions, journey enrollments, step progress and the
         * daily plan). That branch shipped them as its schema 32; a phone from it already has them and
         * passes through 32 → 33 → 34 untouched, because every statement is IF NOT EXISTS.
         */
        val MIGRATION_33_34 = object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_33_34_SQL.forEach { db.execSQL(it) }
            }
        }

        internal val MIGRATION_33_34_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `personal_routines` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `whyDescription` TEXT NOT NULL DEFAULT '', `timeWindow` TEXT NOT NULL DEFAULT 'MORNING', `scheduledMinuteOfDay` INTEGER, `daysOfWeekMask` INTEGER NOT NULL DEFAULT 127, `reminderEnabled` INTEGER NOT NULL DEFAULT 0, `anchorCue` TEXT NOT NULL DEFAULT '', `soundscapeId` TEXT NOT NULL DEFAULT 'NONE', `linkedJourneyId` TEXT, `lifeChapterNotebookId` TEXT, `isArchived` INTEGER NOT NULL DEFAULT 0, `sortOrder` INTEGER NOT NULL DEFAULT 0, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_personal_routines_timeWindow_sortOrder` ON `personal_routines` (`timeWindow`, `sortOrder`)",
            "CREATE INDEX IF NOT EXISTS `index_personal_routines_isArchived` ON `personal_routines` (`isArchived`)",
            "CREATE TABLE IF NOT EXISTS `routine_steps` (`id` TEXT NOT NULL, `routineId` TEXT NOT NULL, `position` INTEGER NOT NULL, `kind` TEXT NOT NULL DEFAULT 'CHECK', `title` TEXT NOT NULL, `minEffortTitle` TEXT NOT NULL DEFAULT '', `durationSeconds` INTEGER NOT NULL DEFAULT 120, `minEffortDurationSeconds` INTEGER NOT NULL DEFAULT 45, `promptText` TEXT NOT NULL DEFAULT '', `guidedActivityId` TEXT, `companionState` TEXT NOT NULL DEFAULT 'IDLE', `isEnabled` INTEGER NOT NULL DEFAULT 1, PRIMARY KEY(`id`), FOREIGN KEY(`routineId`) REFERENCES `personal_routines`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_routine_steps_routineId_position` ON `routine_steps` (`routineId`, `position`)",
            "CREATE TABLE IF NOT EXISTS `routine_completions` (`id` TEXT NOT NULL, `routineId` TEXT NOT NULL, `epochDay` INTEGER NOT NULL, `status` TEXT NOT NULL DEFAULT 'IN_PROGRESS', `currentStepIndex` INTEGER NOT NULL DEFAULT 0, `completedStepIdsJson` TEXT NOT NULL DEFAULT '[]', `usedMinEffortMode` INTEGER NOT NULL DEFAULT 0, `actualDurationSeconds` INTEGER NOT NULL DEFAULT 0, `reflectionNoteId` TEXT, `startedAt` INTEGER NOT NULL, `completedAt` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`routineId`) REFERENCES `personal_routines`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`reflectionNoteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_routine_completions_routineId_epochDay` ON `routine_completions` (`routineId`, `epochDay`)",
            "CREATE INDEX IF NOT EXISTS `index_routine_completions_epochDay` ON `routine_completions` (`epochDay`)",
            "CREATE INDEX IF NOT EXISTS `index_routine_completions_reflectionNoteId` ON `routine_completions` (`reflectionNoteId`)",
            "CREATE TABLE IF NOT EXISTS `growth_enrollments` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `catalogId` TEXT NOT NULL, `title` TEXT NOT NULL, `customConfigJson` TEXT NOT NULL DEFAULT '{}', `status` TEXT NOT NULL DEFAULT 'ACTIVE', `startedEpochDay` INTEGER NOT NULL, `currentStepOrDay` INTEGER NOT NULL DEFAULT 0, `targetStepsOrDays` INTEGER NOT NULL, `anchorWhyNoteId` TEXT, `finaleNoteId` TEXT, `lifeChapterNotebookId` TEXT, `catalogVersion` INTEGER NOT NULL DEFAULT 1, `lastActivityAt` INTEGER NOT NULL, `completedAt` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`anchorWhyNoteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`finaleNoteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`lifeChapterNotebookId`) REFERENCES `notebooks`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_growth_enrollments_kind_status` ON `growth_enrollments` (`kind`, `status`)",
            "CREATE INDEX IF NOT EXISTS `index_growth_enrollments_catalogId` ON `growth_enrollments` (`catalogId`)",
            "CREATE INDEX IF NOT EXISTS `index_growth_enrollments_anchorWhyNoteId` ON `growth_enrollments` (`anchorWhyNoteId`)",
            "CREATE INDEX IF NOT EXISTS `index_growth_enrollments_finaleNoteId` ON `growth_enrollments` (`finaleNoteId`)",
            "CREATE INDEX IF NOT EXISTS `index_growth_enrollments_lifeChapterNotebookId` ON `growth_enrollments` (`lifeChapterNotebookId`)",
            "CREATE TABLE IF NOT EXISTS `growth_step_progress` (`id` TEXT NOT NULL, `enrollmentId` TEXT NOT NULL, `stepIndex` INTEGER NOT NULL, `completedEpochDay` INTEGER NOT NULL, `usedMinEffort` INTEGER NOT NULL DEFAULT 0, `reflectionNoteId` TEXT, `reflectionBlockId` TEXT, `completedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`enrollmentId`) REFERENCES `growth_enrollments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`reflectionNoteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_growth_step_progress_enrollmentId_stepIndex` ON `growth_step_progress` (`enrollmentId`, `stepIndex`)",
            "CREATE INDEX IF NOT EXISTS `index_growth_step_progress_completedEpochDay` ON `growth_step_progress` (`completedEpochDay`)",
            "CREATE INDEX IF NOT EXISTS `index_growth_step_progress_reflectionNoteId` ON `growth_step_progress` (`reflectionNoteId`)",
            "CREATE TABLE IF NOT EXISTS `personal_daily_plans` (`epochDay` INTEGER NOT NULL, `intentionText` TEXT NOT NULL DEFAULT '', `intentionNoteBlockId` TEXT, `committedItemIdsJson` TEXT NOT NULL DEFAULT '[]', `dismissedItemIdsJson` TEXT NOT NULL DEFAULT '[]', `isMinEffortDay` INTEGER NOT NULL DEFAULT 0, `moodVibe` TEXT, `dayPageNoteId` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`epochDay`), FOREIGN KEY(`dayPageNoteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_personal_daily_plans_dayPageNoteId` ON `personal_daily_plans` (`dayPageNoteId`)"
        )

        /** Every step from schema 1 to [VERSION]; the app and the migration tests open the database with the same list. */
        /** Exam-style questions (2026-12): numeric answers, steps, marks and lecture time on each activity. */
        val MIGRATION_34_35 = object : Migration(34, 35) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_34_35_SQL.forEach { db.execSQL(it) }
            }
        }

        /**
         * The column, then retire the template cards the founder rejected (2026-12-02): "Define X and explain its
         * significance", boilerplate "Which of the following best describes" and "Explain the significance of X in
         * this context", and placeholder concepts "Key concept introduced in lecture regarding X". They are
         * dismissed, not deleted, so attempts and history stay; new questions come from the subject-aware generator.
         */
        internal val MIGRATION_34_35_SQL: List<String> = listOf(
            "ALTER TABLE learning_activities ADD COLUMN extrasJson TEXT NOT NULL DEFAULT '{}'",
            "UPDATE learning_activities SET isDismissed = 1 WHERE " +
                "(prompt LIKE 'Define **%** and explain its significance in %') OR " +
                "(prompt LIKE 'Which of the following best describes % in %?') OR " +
                "(prompt LIKE 'Explain the significance of % in this context.')",
            "UPDATE learning_concepts SET isDismissed = 1 WHERE isUserEdited = 0 AND " +
                "definition LIKE 'Key concept introduced in lecture regarding %'",
            "UPDATE learning_activities SET isDismissed = 1 WHERE conceptId IN " +
                "(SELECT id FROM learning_concepts WHERE isDismissed = 1 AND definition LIKE 'Key concept introduced in lecture regarding %')"
        )

        /** S8 Make a page: one table for saved page specs. Existing rows are untouched. */
        val MIGRATION_35_36 = object : Migration(35, 36) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_35_36_SQL.forEach { db.execSQL(it) }
            }
        }

        internal val MIGRATION_35_36_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `project_pages` (`id` TEXT NOT NULL, `projectId` TEXT NOT NULL, `title` TEXT NOT NULL, `purpose` TEXT NOT NULL, `specJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_project_pages_projectId` ON `project_pages` (`projectId`)"
        )

/** Project pages: what was read in each note. A new table; existing rows are untouched. */
        val MIGRATION_36_37 = object : Migration(36, 37) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_36_37_SQL.forEach { db.execSQL(it) }
            }
        }

        internal val MIGRATION_36_37_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `note_knowledge` (`noteId` TEXT NOT NULL, `contentHash` TEXT NOT NULL, `json` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`noteId`))"
        )

        /** 37 -> 38: Zuri's batches (lasting Undo and questions), the New marks, what she was told to remember, and "doing" on a task. */
        val MIGRATION_37_38 = object : Migration(37, 38) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_37_38_SQL.forEach { db.execSQL(it) }
            }
        }

        internal val MIGRATION_37_38_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `zuri_batches` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `state` TEXT NOT NULL, `projectId` TEXT, `noteId` TEXT, `changesJson` TEXT NOT NULL, `undoJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_zuri_batches_state_createdAt` ON `zuri_batches` (`state`, `createdAt`)",
            "CREATE INDEX IF NOT EXISTS `index_zuri_batches_projectId` ON `zuri_batches` (`projectId`)",
            "CREATE INDEX IF NOT EXISTS `index_zuri_batches_noteId` ON `zuri_batches` (`noteId`)",
            "CREATE TABLE IF NOT EXISTS `zuri_new` (`entityType` TEXT NOT NULL, `entityId` TEXT NOT NULL, `projectId` TEXT, `at` INTEGER NOT NULL, PRIMARY KEY(`entityType`, `entityId`))",
            "CREATE INDEX IF NOT EXISTS `index_zuri_new_projectId` ON `zuri_new` (`projectId`)",
            "CREATE TABLE IF NOT EXISTS `zuri_memory` (`id` TEXT NOT NULL, `projectId` TEXT, `text` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_zuri_memory_projectId` ON `zuri_memory` (`projectId`)",
            "ALTER TABLE `tasks` ADD COLUMN `startedAt` INTEGER",
            "CREATE TABLE IF NOT EXISTS `zuri_reads` (`noteId` TEXT NOT NULL, `hash` TEXT, `units` TEXT NOT NULL, `at` INTEGER NOT NULL, `state` TEXT NOT NULL, `tries` INTEGER NOT NULL, PRIMARY KEY(`noteId`))",
            "CREATE TABLE IF NOT EXISTS `note_clean` (`noteId` TEXT NOT NULL, `hash` TEXT NOT NULL, `markdown` TEXT NOT NULL, `at` INTEGER NOT NULL, PRIMARY KEY(`noteId`))",
            // Notes that are here already are not turned into tasks by an update: they are read when they next change, or when asked.
            "INSERT INTO `zuri_reads` (`noteId`, `hash`, `units`, `at`, `state`, `tries`) SELECT `id`, NULL, '', `updatedAt`, 'READ', 0 FROM `notes`"
        )

        val ALL_MIGRATIONS: Array<Migration> get() = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31, MIGRATION_31_32, MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38)

        internal val MIGRATION_21_22_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `learning_sessions` (`id` TEXT NOT NULL, `noteId` TEXT NOT NULL, `meetingId` TEXT, `title` TEXT NOT NULL, `courseName` TEXT, `status` TEXT NOT NULL DEFAULT 'ACTIVE', `lastStudiedAt` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`meetingId`) REFERENCES `meetings`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_learning_sessions_noteId` ON `learning_sessions` (`noteId`)",
            "CREATE INDEX IF NOT EXISTS `index_learning_sessions_meetingId` ON `learning_sessions` (`meetingId`)",
            "CREATE INDEX IF NOT EXISTS `index_learning_sessions_status` ON `learning_sessions` (`status`)",
            "CREATE TABLE IF NOT EXISTS `learning_concepts` (`id` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `name` TEXT NOT NULL, `definition` TEXT NOT NULL, `emphasis` TEXT, `relationshipsJson` TEXT NOT NULL DEFAULT '[]', `evidenceJson` TEXT NOT NULL DEFAULT '[]', `state` TEXT NOT NULL DEFAULT 'NEW', `isUserEdited` INTEGER NOT NULL DEFAULT 0, `isDismissed` INTEGER NOT NULL DEFAULT 0, `isStale` INTEGER NOT NULL DEFAULT 0, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`sessionId`) REFERENCES `learning_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_learning_concepts_sessionId` ON `learning_concepts` (`sessionId`)",
            "CREATE INDEX IF NOT EXISTS `index_learning_concepts_state` ON `learning_concepts` (`state`)",
            "CREATE TABLE IF NOT EXISTS `learning_activities` (`id` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `conceptId` TEXT, `type` TEXT NOT NULL, `prompt` TEXT NOT NULL, `expectedAnswer` TEXT NOT NULL, `optionsJson` TEXT NOT NULL DEFAULT '[]', `difficulty` TEXT NOT NULL DEFAULT 'MEDIUM', `evidenceJson` TEXT NOT NULL DEFAULT '[]', `isDiagnostic` INTEGER NOT NULL DEFAULT 0, `isDismissed` INTEGER NOT NULL DEFAULT 0, `isStale` INTEGER NOT NULL DEFAULT 0, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`sessionId`) REFERENCES `learning_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`conceptId`) REFERENCES `learning_concepts`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_learning_activities_sessionId` ON `learning_activities` (`sessionId`)",
            "CREATE INDEX IF NOT EXISTS `index_learning_activities_conceptId` ON `learning_activities` (`conceptId`)",
            "CREATE INDEX IF NOT EXISTS `index_learning_activities_type` ON `learning_activities` (`type`)",
            "CREATE INDEX IF NOT EXISTS `index_learning_activities_isDiagnostic` ON `learning_activities` (`isDiagnostic`)",
            "CREATE TABLE IF NOT EXISTS `activity_attempts` (`id` TEXT NOT NULL, `activityId` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `conceptId` TEXT, `userResponse` TEXT NOT NULL, `isCorrect` INTEGER NOT NULL, `selfRating` TEXT, `feedback` TEXT NOT NULL DEFAULT '', `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`activityId`) REFERENCES `learning_activities`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`sessionId`) REFERENCES `learning_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_activity_attempts_activityId` ON `activity_attempts` (`activityId`)",
            "CREATE INDEX IF NOT EXISTS `index_activity_attempts_sessionId` ON `activity_attempts` (`sessionId`)",
            "CREATE INDEX IF NOT EXISTS `index_activity_attempts_conceptId` ON `activity_attempts` (`conceptId`)",
            "CREATE INDEX IF NOT EXISTS `index_activity_attempts_createdAt` ON `activity_attempts` (`createdAt`)",
            "CREATE TABLE IF NOT EXISTS `review_schedules` (`id` TEXT NOT NULL, `activityId` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `conceptId` TEXT, `dueAt` INTEGER NOT NULL, `intervalDays` INTEGER NOT NULL DEFAULT 0, `repetitionCount` INTEGER NOT NULL DEFAULT 0, `easeFactor` REAL NOT NULL DEFAULT 2.5, `isPaused` INTEGER NOT NULL DEFAULT 0, `snoozedUntil` INTEGER, `lastReviewedAt` INTEGER, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`activityId`) REFERENCES `learning_activities`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`sessionId`) REFERENCES `learning_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_review_schedules_activityId` ON `review_schedules` (`activityId`)",
            "CREATE INDEX IF NOT EXISTS `index_review_schedules_sessionId` ON `review_schedules` (`sessionId`)",
            "CREATE INDEX IF NOT EXISTS `index_review_schedules_dueAt` ON `review_schedules` (`dueAt`)",
            "CREATE INDEX IF NOT EXISTS `index_review_schedules_isPaused` ON `review_schedules` (`isPaused`)"
        )

        internal val MIGRATION_20_21_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `inbox_items` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `uri` TEXT, `text` TEXT, `title` TEXT, `status` TEXT NOT NULL, `proposedJson` TEXT, `createdAt` INTEGER NOT NULL, `processedAt` INTEGER, `resultRefJson` TEXT, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_inbox_items_status` ON `inbox_items` (`status`)"
        )

        internal val MIGRATION_19_20_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `briefs` (`id` TEXT NOT NULL, `entityType` TEXT NOT NULL, `entityId` TEXT NOT NULL, `kind` TEXT NOT NULL, `contentJson` TEXT NOT NULL, `citedIdsJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_briefs_entityType_entityId_kind` ON `briefs` (`entityType`, `entityId`, `kind`)",
            "CREATE TABLE IF NOT EXISTS `memory_stories` (`entityType` TEXT NOT NULL, `entityId` TEXT NOT NULL, `month` TEXT NOT NULL, `text` TEXT NOT NULL, `citedIdsJson` TEXT NOT NULL, `itemCount` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`entityType`, `entityId`, `month`))"
        )

        internal val MIGRATION_18_19_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `segment_signals` (`id` TEXT NOT NULL, `segmentId` TEXT NOT NULL, `meetingId` TEXT NOT NULL, `kind` TEXT NOT NULL, `entityId` TEXT, `value` TEXT, `confidence` REAL NOT NULL, `text` TEXT NOT NULL DEFAULT '', `signalId` TEXT NOT NULL DEFAULT '', PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_segment_signals_meetingId` ON `segment_signals` (`meetingId`)",
            "CREATE INDEX IF NOT EXISTS `index_segment_signals_meetingId_kind` ON `segment_signals` (`meetingId`, `kind`)",
            "CREATE INDEX IF NOT EXISTS `index_segment_signals_segmentId` ON `segment_signals` (`segmentId`)"
        )

        internal val MIGRATION_17_18_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `items` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `status` TEXT NOT NULL, `text` TEXT NOT NULL, `value` TEXT, `ownerPersonId` TEXT, `ownerSpeakerId` TEXT, `counterpartyPersonId` TEXT, `projectId` TEXT, `orgId` TEXT, `meetingId` TEXT, `noteId` TEXT, `dueAt` INTEGER, `dueText` TEXT, `supersedesId` TEXT, `answerText` TEXT, `answeredAt` INTEGER, `answerItemId` TEXT, `taskId` TEXT, `reason` TEXT, `severity` TEXT, `direction` TEXT, `confidence` REAL, `reviewed` INTEGER NOT NULL DEFAULT 0, `source` TEXT NOT NULL DEFAULT 'AI', `sourceFindingId` TEXT, `space` TEXT NOT NULL DEFAULT 'WORK', `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `closedAt` INTEGER, `deletedAt` INTEGER, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_items_kind_status` ON `items` (`kind`, `status`)",
            "CREATE INDEX IF NOT EXISTS `index_items_projectId` ON `items` (`projectId`)",
            "CREATE INDEX IF NOT EXISTS `index_items_orgId` ON `items` (`orgId`)",
            "CREATE INDEX IF NOT EXISTS `index_items_ownerPersonId` ON `items` (`ownerPersonId`)",
            "CREATE INDEX IF NOT EXISTS `index_items_counterpartyPersonId` ON `items` (`counterpartyPersonId`)",
            "CREATE INDEX IF NOT EXISTS `index_items_dueAt` ON `items` (`dueAt`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_items_sourceFindingId` ON `items` (`sourceFindingId`)",
            "CREATE TABLE IF NOT EXISTS `item_evidence` (`id` TEXT NOT NULL, `itemId` TEXT NOT NULL, `meetingId` TEXT, `noteId` TEXT, `blockId` TEXT, `segmentIdsJson` TEXT NOT NULL, `startMs` INTEGER, `endMs` INTEGER, `quote` TEXT NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_item_evidence_itemId` ON `item_evidence` (`itemId`)",
            "CREATE TABLE IF NOT EXISTS `item_links` (`itemId` TEXT NOT NULL, `targetType` TEXT NOT NULL, `targetId` TEXT NOT NULL, `role` TEXT NOT NULL, PRIMARY KEY(`itemId`, `targetType`, `targetId`))",
            "CREATE INDEX IF NOT EXISTS `index_item_links_targetType_targetId` ON `item_links` (`targetType`, `targetId`)",
            "CREATE TABLE IF NOT EXISTS `item_events` (`id` TEXT NOT NULL, `itemId` TEXT, `entityType` TEXT NOT NULL, `entityId` TEXT NOT NULL, `type` TEXT NOT NULL, `beforeJson` TEXT, `afterJson` TEXT, `at` INTEGER NOT NULL, `evidenceId` TEXT, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_item_events_at` ON `item_events` (`at`)",
            "CREATE INDEX IF NOT EXISTS `index_item_events_itemId` ON `item_events` (`itemId`)",
            "CREATE TABLE IF NOT EXISTS `project_members` (`notebookId` TEXT NOT NULL, `personId` TEXT NOT NULL, `role` TEXT NOT NULL, PRIMARY KEY(`notebookId`, `personId`))",
            "ALTER TABLE people ADD COLUMN `domainsJson` TEXT NOT NULL DEFAULT '[]'",
            "ALTER TABLE people ADD COLUMN `description` TEXT NOT NULL DEFAULT ''",
            "ALTER TABLE people ADD COLUMN `urlsJson` TEXT NOT NULL DEFAULT '[]'",
            "ALTER TABLE people ADD COLUMN `logoPath` TEXT",
            "ALTER TABLE people ADD COLUMN `propertiesJson` TEXT NOT NULL DEFAULT '{}'"
        )

        internal val MIGRATION_16_17_SQL: List<String> = listOf(
            "ALTER TABLE people ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'PERSON'",
            "ALTER TABLE people ADD COLUMN `orgId` TEXT",
            "ALTER TABLE people ADD COLUMN `emailsJson` TEXT NOT NULL DEFAULT '[]'",
            "ALTER TABLE people ADD COLUMN `phonesJson` TEXT NOT NULL DEFAULT '[]'",
            "ALTER TABLE people ADD COLUMN `aliasesJson` TEXT NOT NULL DEFAULT '[]'",
            "ALTER TABLE people ADD COLUMN `preferredChannel` TEXT",
            "ALTER TABLE people ADD COLUMN `isSelf` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE people ADD COLUMN `confidential` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE people ADD COLUMN `lastSeenAt` INTEGER",
            "ALTER TABLE people ADD COLUMN `space` TEXT",
            "ALTER TABLE tasks ADD COLUMN `waitingOn` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE tasks ADD COLUMN `ownerSpeakerId` TEXT",
            "ALTER TABLE tasks ADD COLUMN `sourceItemId` TEXT",
            "ALTER TABLE tasks ADD COLUMN `space` TEXT",
            "ALTER TABLE speakers ADD COLUMN `personId` TEXT",
            "ALTER TABLE notebooks ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'NOTEBOOK'",
            "ALTER TABLE notebooks ADD COLUMN `propertiesJson` TEXT NOT NULL DEFAULT '{}'",
            "ALTER TABLE meetings ADD COLUMN `reviewedAt` INTEGER"
        )

        internal val MIGRATION_15_16_SQL: List<String> = listOf(
            "CREATE TABLE IF NOT EXISTS `people` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `relationship` TEXT, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_people_name` ON `people` (`name`)",
            "CREATE TABLE IF NOT EXISTS `tasks` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `notes` TEXT NOT NULL, `kind` TEXT NOT NULL, `dueAt` INTEGER, `remindAt` INTEGER, `repeat` TEXT NOT NULL, `doneAt` INTEGER, `personId` TEXT, `noteId` TEXT, `blockId` TEXT, `meetingId` TEXT, `startMs` INTEGER, `scripture` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `deletedAt` INTEGER, PRIMARY KEY(`id`), FOREIGN KEY(`personId`) REFERENCES `people`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_tasks_noteId` ON `tasks` (`noteId`)",
            "CREATE INDEX IF NOT EXISTS `index_tasks_personId` ON `tasks` (`personId`)",
            "CREATE INDEX IF NOT EXISTS `index_tasks_doneAt_dueAt` ON `tasks` (`doneAt`, `dueAt`)",
            "CREATE TABLE IF NOT EXISTS `note_people` (`noteId` TEXT NOT NULL, `personId` TEXT NOT NULL, PRIMARY KEY(`noteId`, `personId`), FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`personId`) REFERENCES `people`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_note_people_personId` ON `note_people` (`personId`)",
            "CREATE VIRTUAL TABLE IF NOT EXISTS `notes_fts` USING FTS4(`title` TEXT NOT NULL, `plainText` TEXT NOT NULL, tokenize=unicode61, content=`notes`)",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_notes_fts_BEFORE_UPDATE BEFORE UPDATE ON `notes` BEGIN DELETE FROM `notes_fts` WHERE `docid`=OLD.`rowid`; END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_notes_fts_BEFORE_DELETE BEFORE DELETE ON `notes` BEGIN DELETE FROM `notes_fts` WHERE `docid`=OLD.`rowid`; END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_notes_fts_AFTER_UPDATE AFTER UPDATE ON `notes` BEGIN INSERT INTO `notes_fts`(`docid`, `title`, `plainText`) VALUES (NEW.`rowid`, NEW.`title`, NEW.`plainText`); END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_notes_fts_AFTER_INSERT AFTER INSERT ON `notes` BEGIN INSERT INTO `notes_fts`(`docid`, `title`, `plainText`) VALUES (NEW.`rowid`, NEW.`title`, NEW.`plainText`); END",
            "CREATE VIRTUAL TABLE IF NOT EXISTS `transcript_fts` USING FTS4(`text` TEXT NOT NULL, tokenize=unicode61, content=`transcript_segments`)",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_transcript_fts_BEFORE_UPDATE BEFORE UPDATE ON `transcript_segments` BEGIN DELETE FROM `transcript_fts` WHERE `docid`=OLD.`rowid`; END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_transcript_fts_BEFORE_DELETE BEFORE DELETE ON `transcript_segments` BEGIN DELETE FROM `transcript_fts` WHERE `docid`=OLD.`rowid`; END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_transcript_fts_AFTER_UPDATE AFTER UPDATE ON `transcript_segments` BEGIN INSERT INTO `transcript_fts`(`docid`, `text`) VALUES (NEW.`rowid`, NEW.`text`); END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_transcript_fts_AFTER_INSERT AFTER INSERT ON `transcript_segments` BEGIN INSERT INTO `transcript_fts`(`docid`, `text`) VALUES (NEW.`rowid`, NEW.`text`); END"
        )

        /** CREATE statements for the notes tables, in dependency order. */
        internal val NOTES_SCHEMA_SQL: List<String> = listOf(
            """CREATE TABLE IF NOT EXISTS `notebooks` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `space` TEXT NOT NULL,
                `colorHex` TEXT, `icon` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL,
                `archivedAt` INTEGER, `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`))""",
            """CREATE TABLE IF NOT EXISTS `notes` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `workflow` TEXT NOT NULL,
                `notebookId` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `eventDate` INTEGER,
                `pinned` INTEGER NOT NULL, `isPrivate` INTEGER NOT NULL, `status` TEXT NOT NULL, `answeredAt` INTEGER,
                `metadataJson` TEXT NOT NULL, `archivedAt` INTEGER, `plainText` TEXT NOT NULL, PRIMARY KEY(`id`),
                FOREIGN KEY(`notebookId`) REFERENCES `notebooks`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )""",
            "CREATE INDEX IF NOT EXISTS `index_notes_notebookId` ON `notes` (`notebookId`)",
            "CREATE INDEX IF NOT EXISTS `index_notes_updatedAt` ON `notes` (`updatedAt`)",
            """CREATE TABLE IF NOT EXISTS `note_blocks` (`id` TEXT NOT NULL, `noteId` TEXT NOT NULL, `position` INTEGER NOT NULL,
                `type` TEXT NOT NULL, `text` TEXT NOT NULL, `spans` TEXT NOT NULL, `payloadJson` TEXT NOT NULL,
                `source` TEXT NOT NULL, `sourceSegmentIdsJson` TEXT NOT NULL, `sectionKey` TEXT,
                `isUserEdited` INTEGER NOT NULL, `indent` INTEGER NOT NULL, `checked` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`),
                FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )""",
            "CREATE INDEX IF NOT EXISTS `index_note_blocks_noteId` ON `note_blocks` (`noteId`)",
            """CREATE TABLE IF NOT EXISTS `attachments` (`id` TEXT NOT NULL, `noteId` TEXT NOT NULL, `kind` TEXT NOT NULL,
                `path` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `sizeBytes` INTEGER NOT NULL, `width` INTEGER,
                `height` INTEGER, `durationMs` INTEGER, `caption` TEXT, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`),
                FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )""",
            "CREATE INDEX IF NOT EXISTS `index_attachments_noteId` ON `attachments` (`noteId`)",
            "CREATE TABLE IF NOT EXISTS `tags` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`id`))",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)",
            """CREATE TABLE IF NOT EXISTS `note_tags` (`noteId` TEXT NOT NULL, `tagId` TEXT NOT NULL, PRIMARY KEY(`noteId`, `tagId`),
                FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE ,
                FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )""",
            "CREATE INDEX IF NOT EXISTS `index_note_tags_tagId` ON `note_tags` (`tagId`)",
            """CREATE TABLE IF NOT EXISTS `note_links` (`id` TEXT NOT NULL, `fromNoteId` TEXT NOT NULL, `toNoteId` TEXT NOT NULL,
                `kind` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`),
                FOREIGN KEY(`fromNoteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE ,
                FOREIGN KEY(`toNoteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )""",
            "CREATE INDEX IF NOT EXISTS `index_note_links_fromNoteId` ON `note_links` (`fromNoteId`)",
            "CREATE INDEX IF NOT EXISTS `index_note_links_toNoteId` ON `note_links` (`toNoteId`)",
            """CREATE TABLE IF NOT EXISTS `scripture_refs` (`id` TEXT NOT NULL, `noteId` TEXT NOT NULL, `blockId` TEXT,
                `bookUsfm` TEXT NOT NULL, `chapter` INTEGER NOT NULL, `verseStart` INTEGER, `verseEnd` INTEGER,
                `versionId` INTEGER, `origin` TEXT NOT NULL, `meetingId` TEXT, `segmentId` TEXT, `startMs` INTEGER,
                `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`),
                FOREIGN KEY(`noteId`) REFERENCES `notes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )""",
            "CREATE INDEX IF NOT EXISTS `index_scripture_refs_noteId` ON `scripture_refs` (`noteId`)",
            "CREATE INDEX IF NOT EXISTS `index_scripture_refs_bookUsfm_chapter` ON `scripture_refs` (`bookUsfm`, `chapter`)",
            """CREATE TABLE IF NOT EXISTS `scripture_collections` (`id` TEXT NOT NULL, `name` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))""",
            """CREATE TABLE IF NOT EXISTS `scripture_collection_items` (`id` TEXT NOT NULL, `collectionId` TEXT NOT NULL,
                `bookUsfm` TEXT NOT NULL, `chapter` INTEGER NOT NULL, `verseStart` INTEGER, `verseEnd` INTEGER,
                `versionId` INTEGER, `comment` TEXT, `position` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`collectionId`) REFERENCES `scripture_collections`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )""",
            "CREATE INDEX IF NOT EXISTS `index_scripture_collection_items_collectionId` ON `scripture_collection_items` (`collectionId`)"
        )

        const val VERSION = 38

        /** Drops the cached instance after a failed open, so a retry really reopens. */
        internal fun forget() = synchronized(this) {
            runCatching { INSTANCE?.close() }
            INSTANCE = null
        }

        fun getInstance(context: Context): MeetMindDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE?.let { return it }
                // Keep the database as it was before this version migrates it (PRD_M0 §4.1).
                runCatching { DatabaseGuard.copyBeforeMigration(context.applicationContext, VERSION) }
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MeetMindDatabase::class.java,
                    "meetmind_database"
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                INSTANCE = instance
                instance
            }
        }

        /**
         * Test-only seam: lets a Robolectric test swap in an in-memory database for code that,
         * like [com.craftflowtechnologies.meetingmind.ai.pipeline.AiToolWorker] and [com.craftflowtechnologies.meetingmind.ai.pipeline.MeetingProcessingWorker],
         * must resolve [getInstance] internally (WorkManager instantiates Workers itself, so there
         * is no constructor to inject a database into). Never called from production code.
         * Under the lock, so background work left over from an earlier test that is still opening the
         * real database can't finish afterwards and take this one's place.
         */
        @androidx.annotation.VisibleForTesting
        fun setInstanceForTest(database: MeetMindDatabase?) = synchronized(this) {
            INSTANCE = database
        }
    }
}
