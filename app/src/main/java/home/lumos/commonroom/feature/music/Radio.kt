package home.lumos.commonroom.feature.music

import android.net.Uri
import home.lumos.commonroom.engine.music.MusicKind
import home.lumos.commonroom.engine.music.Tune
import org.json.JSONArray

/** [address] is where the station was when this list was made; the directory knows where it is today. */
data class Station(val id: String, val name: String, val about: String, val address: String) {
    fun tune(current: Map<String, String>) = Tune(Uri.parse(current[id] ?: address), name, about, MusicKind.RADIO)
}

/** A short list from the community directory radio-browser.info. Each station was connected to before it was added. */
object Radio {
    val stations = listOf(
        Station("7dd71b85-139b-4362-81b1-4206133a517c", "Hindi Gold", "Old Hindi favourites", "https://azuracast.vibesounds.in:8010/radio.mp3"),
        Station("53e1a910-fb05-4d22-9a1c-575ca771e0d8", "60s Forever", "Hindi songs of the sixties", "https://stream.zeno.fm/btrks671ynhvv"),
        Station("db15bf87-980c-4388-a142-b0171a06ed46", "Mohammed Rafi", "His songs, all day", "https://stream.zeno.fm/6yqvumgfxtzuv"),
        Station("c6a3534f-d974-4990-a53b-609614066163", "Kishore Kumar", "His songs, all day", "https://stream.zeno.fm/0ghtfp8ztm0uv"),
        Station("12f9a2e7-c667-47c9-81de-96bbd79e6375", "Retro Bollywood", "Hindi film songs", "https://stream.zeno.fm/v2zfmxef798uv"),
        Station("8d500dcb-6352-4009-aae2-5a095021ff2a", "Bollywood 90s", "Hindi film songs", "https://www.desizoneradio.com/relay3"),
        Station("75ac78d4-67f0-40a7-87a7-14a217d6764c", "Mahakatha", "Mantras and chanting", "https://mahakatharadio.com/api/station/live.mp3"),
        Station("b2de2f21-3619-4add-8e14-235c5589fcc1", "SVBC Tirumala", "Devotional, from Tirupati", "https://radio.mslivecdn.com:6278/stream"),
        Station("da0c4636-963f-4e1e-bee0-236858201444", "Shaiva Lahari", "Devotional, Tamil", "https://24293.live.streamtheworld.com/SP_R2925215_SC"),
        Station("f92c89e2-5fbd-41f4-a890-631e63f19163", "Whisperings", "Solo piano", "https://pianosolo.streamguys1.com/pianosolo48.aac"),
        Station("96257742-0601-11e8-ae97-52543be04c81", "Classical Guitar", "181.FM", "https://listen.181fm.com/181-classicalguitar_128k.mp3"),
        Station("4f043737-2416-11e8-91bf-52543be04c81", "Filmradio", "Film scores", "https://stream.laut.fm/filmradio"),
        Station("9612745b-0601-11e8-ae97-52543be04c81", "ThistleRadio", "Celtic, from SomaFM", "https://ice6.somafm.com/thistle-128-aac"),
        Station("960eb2e9-0601-11e8-ae97-52543be04c81", "Drone Zone", "Calm and spacious, from SomaFM", "https://ice4.somafm.com/dronezone-128-mp3"),
        Station("4e681355-3ebb-4b6c-a79a-d7cc81a0afd5", "Lo-fi", "For homework, from REYFM", "https://listen.reyfm.de/lofi_320kbps.mp3"),
        Station("518d02e0-9301-4358-bf25-4ed57372fd2d", "Instrumental Jazz", "No singing", "https://jfm1.hostingradio.ru:14536/ijstream.mp3"),
    )

    val url = "https://all.api.radio-browser.info/json/stations/byuuid?uuids=${stations.joinToString(",") { it.id }}"

    /** Only encrypted addresses are accepted, and any visitor number the directory picked up is cut off. */
    fun parse(json: String): Map<String, String>? {
        val all = JSONArray(json)
        return (0 until all.length()).map { all.getJSONObject(it) }
            .filter { it.optInt("lastcheckok") == 1 && it.optString("url_resolved").startsWith("https://") }
            .associate { it.getString("stationuuid") to it.getString("url_resolved").substringBefore('?') }.ifEmpty { null }
    }
}
