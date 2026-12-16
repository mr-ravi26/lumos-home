package home.lumos.commonroom.feature.owlpost

import android.content.Context
import android.net.ConnectivityManager
import home.lumos.commonroom.core.data.Reminder
import home.lumos.commonroom.core.data.Repeats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * A single page for phones on the same Wi-Fi. It exists only while the QR code is on the TV, answers only to the secret
 * in that code, and can do one thing: add a reminder. It never shows the ones already there.
 */
class PhonePost(private val context: Context, private val onLetter: suspend (Reminder) -> Unit) {
    private val secret = ByteArray(9).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

    /** Runs until cancelled. [onReady] gets the address for the QR code, or null without a network. */
    suspend fun open(onReady: (String?) -> Unit) = withContext(Dispatchers.IO) {
        val home = address() ?: return@withContext onReady(null)
        val server = try { ServerSocket(0, 4, home) } catch (_: java.io.IOException) { return@withContext onReady(null) }
        server.use {
            coroutineScope {
                launch {
                    while (!server.isClosed) {
                        val phone = try { server.accept() } catch (_: java.io.IOException) { break }
                        runCatching { phone.use { answer(it) } }
                    }
                }
                onReady("http://${home.hostAddress}:${server.localPort}/$secret")
                try { awaitCancellation() } finally { server.close() }
            }
        }
    }

    private fun address(): Inet4Address? {
        val net = context.getSystemService(ConnectivityManager::class.java)
        return net.getLinkProperties(net.activeNetwork)?.linkAddresses?.map { it.address }?.filterIsInstance<Inet4Address>()?.firstOrNull { it.isSiteLocalAddress }
    }

    private suspend fun answer(phone: Socket) {
        phone.soTimeout = 4_000
        val input = BufferedInputStream(phone.getInputStream())
        val request = input.line().split(' ')
        var length = 0
        while (true) {
            val header = input.line()
            if (header.isEmpty()) break
            if (header.startsWith("content-length:", true)) length = header.substringAfter(':').trim().toIntOrNull() ?: 0
        }
        val path = request.getOrNull(1).orEmpty()
        val (status, page) = when {
            path != "/$secret" -> "404 Not Found" to phonePage("This page has closed. Scan the code on the TV again.", form = false)
            request[0] == "POST" -> {
                if (length !in 1..4_000) "400 Bad Request" to phonePage("That was too long.") else {
                    val body = ByteArray(length)
                    var read = 0
                    while (read < length) { val n = input.read(body, read, length - read); if (n < 0) break; read += n }
                    val letter = readLetter(String(body, 0, read), ZoneId.systemDefault(), System.currentTimeMillis())
                    if (letter == null) "200 OK" to phonePage("Please write what it is about and choose a time that is still to come.") else {
                        onLetter(letter)
                        "200 OK" to phonePage("Added: ${letter.title}")
                    }
                }
            }
            else -> "200 OK" to phonePage(null)
        }
        val bytes = page.toByteArray()
        phone.getOutputStream().run {
            write("HTTP/1.1 $status\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n".toByteArray())
            write(bytes)
            flush()
        }
    }

    private fun InputStream.line(): String {
        val text = StringBuilder()
        while (text.length < 4_000) when (val c = read()) { -1, '\n'.code -> break; '\r'.code -> Unit; else -> text.append(c.toChar()) }
        return text.toString()
    }
}

/** Null if something is missing or the time has passed. */
fun readLetter(form: String, zone: ZoneId, now: Long): Reminder? {
    val fields = form.split('&').associate { it.substringBefore('=') to runCatching { URLDecoder.decode(it.substringAfter('=', ""), "UTF-8") }.getOrDefault("") }
    val title = fields["title"].orEmpty().replace(Regex("\\s+"), " ").trim().take(120).ifBlank { return null }
    val at = runCatching { LocalDateTime.parse(fields["when"].orEmpty()).atZone(zone).toInstant().toEpochMilli() }.getOrNull() ?: return null
    if (at <= now) return null
    return Reminder(title = title, startAt = at, dueAt = at, repeats = Repeats.entries.firstOrNull { it.name == fields["repeats"] } ?: Repeats.NEVER)
}

private fun String.safe() = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

fun phonePage(message: String?, form: Boolean = true) = """<!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>TV reminders</title><style>
body{margin:0;min-height:100vh;background:#14100c;color:#f0e0bc;font:18px/1.5 Georgia,serif;display:flex;justify-content:center}
main{width:100%;max-width:26rem;padding:2rem 1.25rem}h1{font-weight:400;font-style:italic;color:#f6dfa6;margin:0}p{margin:.3rem 0 1.2rem}
label{display:block;margin:1.1rem 0 .35rem;color:#e2b765}input,select,button{box-sizing:border-box;width:100%;font:inherit;padding:.75rem;border-radius:6px;border:1px solid #e2b765;background:#231a12;color:#f0e0bc;color-scheme:dark}
button{margin-top:1.6rem;background:#6e4b1b;color:#f6dfa6}.note{border-left:3px solid #e2b765;padding:.4rem .9rem}</style></head><body><main><h1>Reminders</h1><p>Add one to the TV</p>
${if (message != null) "<p class=\"note\" role=\"status\">${message.safe()}</p>" else ""}${if (form) """<form method="post"><label for="t">What is it about?</label><input id="t" name="title" maxlength="120" required autocomplete="off">
<label for="w">When?</label><input id="w" name="when" type="datetime-local" required>
<label for="r">Repeat</label><select id="r" name="repeats">${Repeats.entries.joinToString("") { "<option value=\"${it.name}\">${it.label}</option>" }}</select>
<button>Add reminder</button></form>""" else ""}</main></body></html>"""
