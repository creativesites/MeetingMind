package trial.app

/**
 * The phone's recorder. Written in Swift (`Recorder.swift`), because it deals with the microphone,
 * phone calls and the locked screen, which only Apple's own audio code handles well.
 */
interface Recorder {
    /** Asks for the microphone if needed and starts writing AAC to [path]. [onResult] gets null, or why it couldn't. */
    fun start(path: String, onResult: (String?) -> Unit)

    /** Stops and closes the file. */
    fun stop()

    /** How much audio has been recorded, pauses left out. */
    fun recordedMs(): Long

    /** 0 to 1: how loud it is right now. */
    fun level(): Float

    /** True while a phone call, Siri or another app holds the microphone. */
    fun isInterrupted(): Boolean

    /** Set if recording ended by itself, for example when the phone ran out of space. */
    fun failure(): String?
}
