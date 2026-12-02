package com.craftflowtechnologies.meetingmind.feature.notes.editor

/** What a person takes out of a note: the note, its recording's transcript, or both. */
enum class TakeWhat(val label: String) {
    NOTE("The note"),
    TRANSCRIPT("Just the transcript"),
    BOTH("Note + transcript")
}

/** One way to take a note, or its transcript, out of the app. */
enum class TakeHow(val label: String) {
    COPY("Copy"),
    PDF("PDF"),
    WORD("Word"),
    MARKDOWN("Markdown"),
    TEXT("Text file"),
    SRT("SRT"),
    VTT("VTT"),
    AUDIO("The recording"),
    PICTURE("As a picture")
}

/** Which kinds and formats the "Take it with you" sheet offers. Pure rules, no Android types. */
object TakeItOptions {

    /** The kinds to offer. Without a recording there is no transcript, so only the note is offered. */
    fun whatsFor(hasRecording: Boolean): List<TakeWhat> =
        if (hasRecording) TakeWhat.entries.toList() else listOf(TakeWhat.NOTE)

    /**
     * The formats to offer for [what], in display order. Transcript kinds need a recording, and a
     * picture of a private note is never offered.
     */
    fun formatsFor(what: TakeWhat, hasRecording: Boolean, hasAudioFile: Boolean, isPrivate: Boolean): List<TakeHow> {
        if (what != TakeWhat.NOTE && !hasRecording) return emptyList()
        return when (what) {
            TakeWhat.NOTE -> buildList {
                addAll(listOf(TakeHow.COPY, TakeHow.PDF, TakeHow.WORD, TakeHow.MARKDOWN, TakeHow.TEXT))
                if (!isPrivate) add(TakeHow.PICTURE)
            }
            TakeWhat.TRANSCRIPT -> buildList {
                addAll(listOf(TakeHow.COPY, TakeHow.TEXT, TakeHow.PDF, TakeHow.WORD, TakeHow.SRT, TakeHow.VTT))
                if (hasAudioFile) add(TakeHow.AUDIO)
            }
            // Note and transcript together go out as text; a document of each is one tap away on its own tab.
            TakeWhat.BOTH -> listOf(TakeHow.COPY, TakeHow.MARKDOWN, TakeHow.TEXT)
        }
    }

    /** The one short plain line under a format's label. */
    fun subtitle(how: TakeHow): String = when (how) {
        TakeHow.COPY -> "Straight to the clipboard"
        TakeHow.PDF -> "Ready to print or send"
        TakeHow.WORD -> "Keep editing"
        TakeHow.MARKDOWN -> "Plain text with light formatting"
        TakeHow.TEXT -> "Plain words, no formatting"
        TakeHow.SRT -> "Subtitles with times"
        TakeHow.VTT -> "Web subtitles with times"
        TakeHow.AUDIO -> "The original audio file"
        TakeHow.PICTURE -> "A card to share anywhere"
    }
}
