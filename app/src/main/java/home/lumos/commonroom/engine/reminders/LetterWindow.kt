package home.lumos.commonroom.engine.reminders

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import home.lumos.commonroom.core.data.Reminder
import home.lumos.commonroom.core.design.CommonRoomTheme
import home.lumos.commonroom.core.platform.WindowOwner
import kotlinx.coroutines.delay

/**
 * The letter over another app. It is a small window, not a new screen, so a film keeps playing behind it.
 * Unanswered after a minute it goes away by itself and the reminder stays waiting.
 */
class LetterWindow(private val context: Context, private val onDone: (Reminder) -> Unit, private val onLater: (Reminder) -> Unit) {
    private val manager = context.getSystemService(WindowManager::class.java)
    private var open: Pair<ComposeView, WindowOwner>? = null

    fun show(letters: List<Reminder>) {
        close()
        val letter = letters.firstOrNull() ?: return
        val owner = WindowOwner()
        val view = ComposeView(context).apply {
            owner.attachTo(this)
            setContent {
                CommonRoomTheme {
                    LaunchedEffect(Unit) { delay(60_000); close() }
                    Box(Modifier.fillMaxWidth(), Alignment.TopCenter) {
                        OwlLetter(letter, letters.size - 1, { onDone(letter); show(letters.drop(1)) }, { onLater(letter); show(letters.drop(1)) })
                    }
                }
            }
        }
        // Full width: for "as wide as needed" Android offers only a narrow dialog width, which squeezes the buttons away.
        val place = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP }
        owner.moveTo(Lifecycle.State.RESUMED)
        try {
            manager.addView(view, place)
            open = view to owner
        } catch (_: RuntimeException) { // Permission taken back in this very moment.
            owner.moveTo(Lifecycle.State.DESTROYED)
        }
    }

    fun close() {
        val (view, owner) = open ?: return
        open = null
        owner.moveTo(Lifecycle.State.DESTROYED)
        runCatching { manager.removeView(view) }
    }
}
