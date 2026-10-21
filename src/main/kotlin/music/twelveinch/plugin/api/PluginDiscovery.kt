package music.twelveinch.plugin.api

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager

/**
 * An installed plugin, as its manifest declares it: [authority] names it for
 * good; [settingsActivity] is its sign-in and settings activity, if it
 * declared one ([PluginContract.META_SETTINGS_ACTIVITY]), always in its own
 * package.
 */
data class InstalledPlugin(
    val packageName: String,
    val authority: String,
    val label: String,
    val settingsActivity: ComponentName?,
)

/** Finds the plugins installed. A host needs a `<queries>` entry for the action to see them (Android 11+). */
object PluginDiscovery {
    fun installed(pm: PackageManager): List<InstalledPlugin> =
        pm.queryIntentContentProviders(Intent(PluginContract.ACTION_MUSIC_PROVIDER), PackageManager.GET_META_DATA)
            .mapNotNull { it.providerInfo }
            // A provider that anyone may read, or no one, isn't a plugin following the contract.
            .filter { it.exported && it.enabled && it.readPermission == PluginContract.PERMISSION_READ }
            .map { info ->
                val activity = info.metaData?.getString(PluginContract.META_SETTINGS_ACTIVITY)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { ComponentName(info.packageName, it) }
                InstalledPlugin(
                    packageName = info.packageName,
                    authority = info.authority.substringBefore(';'),
                    label = info.loadLabel(pm).toString(),
                    settingsActivity = activity,
                )
            }
            .distinctBy { it.authority }
            .sortedBy { it.label.lowercase() }
}
