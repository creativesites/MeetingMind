@file:OptIn(ExperimentalForeignApi::class)

package trial.app

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import java.io.File
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitHour
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSFileManager
import platform.Foundation.NSUUID
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

actual fun bundledFont(name: String, weight: FontWeight, style: FontStyle): Font {
    val path = checkNotNull(NSBundle.mainBundle.pathForResource(name, "ttf")) { "Font $name.ttf is not in the app" }
    return Font(identity = name, data = File(path).readBytes(), weight = weight, style = style)
}

actual fun reduceMotionOn(): Boolean = UIAccessibilityIsReduceMotionEnabled()

actual fun appFolder(): String {
    val url = checkNotNull(
        NSFileManager.defaultManager.URLForDirectory(NSApplicationSupportDirectory, NSUserDomainMask, null, true, null)
    )
    return checkNotNull(url.path)
}

actual fun openDatabase(path: String): MeetMindDatabase =
    Room.databaseBuilder<MeetMindDatabase>(name = path)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

actual fun whenText(epochMs: Long): String = NSDateFormatter().apply {
    setLocalizedDateFormatFromTemplate("EEEdMMMjmm")
}.stringFromDate(NSDate.dateWithTimeIntervalSince1970(epochMs / 1000.0))

actual fun hourNow(): Int = NSCalendar.currentCalendar.component(NSCalendarUnitHour, fromDate = NSDate()).toInt()

actual object Settings {
    private val defaults get() = NSUserDefaults.standardUserDefaults

    actual fun installId(): String = defaults.stringForKey("installId")
        ?: NSUUID().UUIDString.lowercase().also { defaults.setObject(it, "installId") }

    actual var planId: String
        get() = defaults.stringForKey("planId").orEmpty()
        set(value) = defaults.setObject(value, "planId")
}
