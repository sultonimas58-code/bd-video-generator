package app.bdstudios.videogenerator

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Keeps the last crash on disk so Settings > Bagikan log can send it. */
object CrashLog {
    private var file: File? = null

    fun install(context: Context) {
        val target = File(context.filesDir, "last-crash.txt")
        file = target
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val stack = StringWriter()
                error.printStackTrace(PrintWriter(stack))
                val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                target.writeText("$time · ${BuildConfig.VERSION_NAME} · ${android.os.Build.MODEL} · SDK ${android.os.Build.VERSION.SDK_INT}\n\n$stack")
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** A non-fatal problem worth reporting (e.g. an unreadable picture). */
    fun log(tag: String, error: Throwable) = runCatching {
        val stack = StringWriter()
        error.printStackTrace(PrintWriter(stack))
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        file?.appendText("$time · ${BuildConfig.VERSION_NAME} · $tag\n${stack.toString().take(2000)}\n\n")
    }

    fun read(): String? = file?.takeIf { it.exists() }?.readText()

    fun clear() {
        file?.delete()
    }
}
