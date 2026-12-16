package home.lumos.commonroom.core.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.provider.Settings

/** [connected] is only true when the TV is sure; many TVs report a sleeping box and an empty socket alike. */
data class TvInput(val id: String, val name: String, val connected: Boolean)

/** The parts of the TV itself that a launcher has to be able to reach. */
class TvControls(private val context: Context) {
    private val manager = context.getSystemService(TvInputManager::class.java)

    /** The sockets on the back of the TV. Aerial channels are left to the TV's own app. */
    fun inputs(): List<TvInput> = runCatching { manager?.tvInputList.orEmpty() }.getOrDefault(emptyList())
        // A box that announces itself over HDMI is listed as well as its socket; the socket is enough.
        .filter { it.isPassthroughInput && it.parentId == null && !it.isHidden(context) }
        .sortedWith(compareBy({ it.type != TvInputInfo.TYPE_HDMI }, { it.id }))
        .map { info ->
            val name = info.loadCustomLabel(context)?.toString()?.ifBlank { null } ?: info.loadLabel(context)?.toString().orEmpty()
            val connected = info.type == TvInputInfo.TYPE_HDMI &&
                runCatching { manager?.getInputState(info.id) == TvInputManager.INPUT_STATE_CONNECTED }.getOrDefault(false)
            TvInput(info.id, name.ifBlank { "TV input" }, connected)
        }

    fun openInput(id: String) = open(Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(id)))
    fun openSettings() = open(Intent(Settings.ACTION_SETTINGS))

    private fun open(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
