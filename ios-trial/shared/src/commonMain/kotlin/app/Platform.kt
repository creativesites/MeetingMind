package trial.app

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase

/** One of the Android app's own font files, which Xcode copies into the iPhone app. */
expect fun bundledFont(name: String, weight: FontWeight, style: FontStyle = FontStyle.Normal): Font

expect fun reduceMotionOn(): Boolean

/** Where recordings and the database live. Backed up by iCloud, never shown in Files. */
expect fun appFolder(): String

expect fun openDatabase(path: String): MeetMindDatabase

/** "Mon 22 Dec, 14:05", in the phone's own language and time zone. */
expect fun whenText(epochMs: Long): String

/** The hour on the phone's clock, 0 to 23. */
expect fun hourNow(): Int

/** Small settings that live on this phone only. */
expect object Settings {
    /** A random id for this install, the way the proxy tells phones apart. Holds nothing about the person. */
    fun installId(): String
    var planId: String
}
