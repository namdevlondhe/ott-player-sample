package dev.namdev.ottplayer.device

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.MediaDrm
import android.net.ConnectivityManager
import android.os.Build
import androidx.media3.common.C
import dev.namdev.ottplayer.core.FormFactor
import dev.namdev.ottplayer.core.StreamingPolicy

/** What the device brings to playback: its form factor, the network, and its Widevine level. */
data class DeviceInfo(
    val formFactor: FormFactor,
    val meteredNetwork: Boolean,
    /** "L1" (hardware-backed, HD and above) or "L3" (software, usually SD only); null without Widevine. */
    val widevineLevel: String?,
    val maxHdcp: String? = null,
) {
    val policy: StreamingPolicy get() = StreamingPolicy(formFactor, meteredNetwork)

    val summary: String
        get() = listOfNotNull(
            if (formFactor == FormFactor.Tv) "TV" else "Phone",
            widevineLevel?.let { "Widevine $it" } ?: "No Widevine",
            // Only a version is worth showing ("HDCP-2.2"); "Unprotected" or "Disconnected" mean no output link.
            maxHdcp?.takeIf { hdcp -> hdcp.any(Char::isDigit) }?.let { "HDCP ${it.removePrefix("HDCP-")}" },
            if (meteredNetwork) "Mobile data: up to 720p" else null,
        ).joinToString(" · ")

    companion object {
        fun detect(context: Context): DeviceInfo {
            val (level, hdcp) = widevine()
            return DeviceInfo(formFactor(context), metered(context), level, hdcp)
        }

        fun formFactor(context: Context): FormFactor {
            val uiMode = context.getSystemService(UiModeManager::class.java)?.currentModeType
            val leanback = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
            return if (uiMode == Configuration.UI_MODE_TYPE_TELEVISION || leanback) FormFactor.Tv else FormFactor.Phone
        }

        private fun metered(context: Context): Boolean =
            context.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered ?: false

        /** Opening a MediaDrm is cheap and needs no network; it fails cleanly where Widevine is missing. */
        private fun widevine(): Pair<String?, String?> = runCatching {
            val drm = MediaDrm(C.WIDEVINE_UUID)
            try {
                val level = drm.getPropertyString("securityLevel")
                val hdcp = runCatching { drm.getPropertyString("maxHdcpLevel") }.getOrNull()
                level to hdcp?.takeIf { it.isNotBlank() }
            } finally {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    drm.close()
                } else {
                    @Suppress("DEPRECATION")
                    drm.release()
                }
            }
        }.getOrDefault(null to null)
    }
}
