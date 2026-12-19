package home.lumos.commonroom.core.platform

import android.accessibilityservice.AccessibilityService
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent

/**
 * Lets the Goodnight shortcut open the TV's own power menu. It asks for no events and cannot read
 * the screen: see res/xml/sleep_service.xml. Opening that menu is the only thing it does.
 */
class SleepService : AccessibilityService() {
    override fun onServiceConnected() { running = this }
    override fun onUnbind(intent: Intent?): Boolean { running = null; return super.onUnbind(intent) }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    companion object { @Volatile internal var running: SleepService? = null }
}

object Sleep {
    /** True once Goodnight has been switched on in the TV's accessibility settings. */
    fun allowed() = SleepService.running != null

    /** Opens the TV's accessibility settings, where Goodnight is switched on. False on TVs that leave the page out. */
    fun ask(context: Context): Boolean = try {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    /**
     * Opens the TV's own power menu, so the family turns the TV off with the TV maker's own standby. The app never turns the screen off
     * itself: on a Xiaomi TV, Android's lock-screen action blanked the screen without the TV's standby, and then the remote could not wake it.
     * True when the menu was asked for.
     */
    fun powerMenu(): Boolean = SleepService.running?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG) == true
}
