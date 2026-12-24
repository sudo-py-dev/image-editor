package io.github.sudopydev.imageeditor.crash

import android.os.Build
import io.github.sudopydev.imageeditor.BuildConfig
import java.io.File
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CancellationException

/** Keeps the last error on the phone. It has no file names, text or pictures, and nothing is sent by itself. */
class CrashLog(private val file: File) {
    fun last(): String? = if (file.exists()) file.readText().ifBlank { null } else null

    fun record(action: String, error: Throwable) {
        try {
            file.writeText(report(action, error))
        } catch (_: IOException) {
            // A full phone must not turn one error into two.
        }
    }
}

fun report(action: String, error: Throwable): String {
    val cause = generateSequence(error) { it.cause }.take(5).last()
    val names = if (cause === error) error.javaClass.name else "${error.javaClass.name}, ${cause.javaClass.name}"
    val code = cause.stackTrace.take(8).joinToString("\n") { "Code: ${it.className}.${it.methodName}:${it.lineNumber}" }
    val phone = "${Build.MANUFACTURER} ${Build.MODEL}".replaceFirstChar { it.titlecase(Locale.ROOT) }
    return """
        |App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})
        |Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})
        |Phone: $phone
        |Action: $action
        |Error: $names
        |$code
    """.trimMargin()
}

/** Around every whole action: any error is written down and told to the person, and the app stays open. */
suspend fun CrashLog.guard(action: String, onFail: (Throwable) -> Unit, block: suspend () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) { // Throwable, so a full memory is here too
        record(action, e)
        onFail(e)
    }
}
