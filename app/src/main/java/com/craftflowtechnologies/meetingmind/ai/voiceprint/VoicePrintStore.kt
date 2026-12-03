package com.craftflowtechnologies.meetingmind.ai.voiceprint

import java.io.File

/**
 * Where voice prints live. Only ever on this phone: the file sits in app-private storage and is
 * excluded from Android backup and device transfer (see res/xml/backup_rules.xml and
 * data_extraction_rules.xml). Nothing here talks to the network.
 */
interface VoicePrintStore {
    fun all(): List<VoicePrint>

    /** Folds one clip's embedding into [personKey]'s running mean, creating the print if new. */
    fun addSample(personKey: String, name: String, embedding: FloatArray)

    /** Deletes every print. Called when the person turns "Recognise voices I have named" off. */
    fun clear()
}

/** A [VoicePrintStore] in one JSON file, written whole and atomically (temp file, then rename). */
class FileVoicePrintStore(private val file: File) : VoicePrintStore {

    @Synchronized
    override fun all(): List<VoicePrint> = VoicePrintCodec.decode(if (file.exists()) file.readText() else null)

    @Synchronized
    override fun addSample(personKey: String, name: String, embedding: FloatArray) {
        if (embedding.isEmpty()) return
        val prints = all().associateByTo(LinkedHashMap()) { it.personKey }
        val existing = prints[personKey]
        // A sample from a different embedding size cannot be averaged in; leave the print as it is.
        if (existing != null && existing.embedding.size != embedding.size) return
        prints[personKey] = existing?.withClip(name, embedding) ?: VoicePrint(personKey, name, VoiceMath.unit(embedding), 1)
        write(prints.values)
    }

    @Synchronized
    override fun clear() {
        file.delete()
        File(file.parentFile, file.name + ".tmp").delete()
    }

    private fun write(prints: Collection<VoicePrint>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(VoicePrintCodec.encode(prints))
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }
}

/** The app's single voice print file: app-private, under `voiceprints/` (excluded from backup). */
fun voicePrintFile(context: android.content.Context): File = File(context.filesDir, "voiceprints/voice_prints.json")
