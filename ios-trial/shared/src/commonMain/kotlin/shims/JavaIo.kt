package java.io

import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray
import kotlinx.io.readString
import kotlinx.io.writeString

/** Java's `IOException`, which the transcription engine checks for to retry a dropped connection. */
class IOException(message: String? = null, cause: Throwable? = null) : Exception(message, cause)

/** The parts of Java's `File` the reused files need, over kotlinx-io. */
class File(val path: String) {
    constructor(parent: File, child: String) : this("${parent.path.trimEnd('/')}/$child")

    private val native get() = Path(path)
    val name: String get() = path.substringAfterLast('/')
    val absolutePath: String get() = path

    fun exists(): Boolean = SystemFileSystem.exists(native)
    fun length(): Long = SystemFileSystem.metadataOrNull(native)?.size ?: 0L
    fun mkdirs(): Boolean = runCatching { SystemFileSystem.createDirectories(native) }.isSuccess
    fun delete(): Boolean = runCatching { SystemFileSystem.delete(native) }.isSuccess
    fun readBytes(): ByteArray = SystemFileSystem.source(native).buffered().use { it.readByteArray() }
    fun readText(): String = SystemFileSystem.source(native).buffered().use { it.readString() }
    fun writeText(text: String) = SystemFileSystem.sink(native).buffered().use { it.writeString(text) }
    fun writeBytes(bytes: ByteArray) = SystemFileSystem.sink(native).buffered().use { it.write(bytes) }

    override fun toString(): String = path
    override fun equals(other: Any?) = other is File && other.path == path
    override fun hashCode() = path.hashCode()
}
