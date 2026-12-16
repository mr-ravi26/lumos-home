package home.lumos.commonroom.core.net

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class Fetched<T>(val value: T, val at: Long)

/** Keyless public services only. The last good answer is kept on the TV, so a lost connection shows older data, not an error. */
class Web(context: Context) {
    private val folder = File(context.cacheDir, "feeds")

    /** The user agent is deliberately generic: it says nothing about this home. */
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS).callTimeout(40, TimeUnit.SECONDS)
        .addInterceptor { it.proceed(it.request().newBuilder().header("User-Agent", "AndroidTV-PictureFrame/1.0").build()) }
        .build()

    /** [parse] returns null for an unusable answer, which is then never saved. */
    suspend fun <T : Any> cached(key: String, maxAgeMillis: Long, url: () -> String, parse: (String) -> T?): Fetched<T>? = withContext(Dispatchers.IO) {
        val file = File(folder, key)
        val age = System.currentTimeMillis() - file.lastModified()
        fun saved() = if (file.exists()) attempt { parse(file.readText()) }?.let { Fetched(it, file.lastModified()) } else null
        if (age in 0 until maxAgeMillis) saved()?.let { return@withContext it }
        val text = attempt { runInterruptible { get(url()) } }
        val fresh = text?.let { attempt { parse(it) } }
        if (text != null && fresh != null) {
            attempt { folder.mkdirs(); file.writeText(text) }
            Fetched(fresh, System.currentTimeMillis())
        } else {
            saved()
        }
    }

    suspend fun <T : Any> live(url: String, parse: (String) -> T?): T? = withContext(Dispatchers.IO) {
        attempt { parse(runInterruptible { get(url) }) }
    }

    private fun get(url: String): String = client.newCall(Request.Builder().url(url).build()).execute().use {
        if (!it.isSuccessful) throw IOException("HTTP ${it.code}")
        it.body!!.string()
    }

    private inline fun <T> attempt(block: () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}
