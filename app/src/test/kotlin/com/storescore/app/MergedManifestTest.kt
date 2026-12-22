package com.storescore.app

import android.app.Application
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.ui.theme.DarkStoreColors
import com.storescore.app.ui.theme.LightStoreColors
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** Reads the manifest after all libraries have added theirs. */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class MergedManifestTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val permissions = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions!!.toList()

    @Test fun `no access to the network`() {
        for (p in listOf("INTERNET", "ACCESS_NETWORK_STATE", "ACCESS_WIFI_STATE")) assertFalse(p, "android.permission.$p" in permissions)
    }

    @Test fun `every permission is explained`() {
        val listed = Regex("^## `([A-Z_]+)`", RegexOption.MULTILINE).findAll(File("../docs/PERMISSIONS.md").readText()).map { it.groupValues[1] }.toSet()
        // Not requested on this test's Android version, see android:maxSdkVersion.
        assertEquals(listed - "FOREGROUND_SERVICE_DATA_SYNC", permissions.filter { it.startsWith("android.permission.") }.map { it.removePrefix("android.permission.") }.toSet())
        // Whatever remains is the app's own signature permission from androidx.core.
        assertEquals(emptyList<String>(), permissions.filter { !it.startsWith("android.permission.") && !it.startsWith(context.packageName) })
    }

    @Test fun `resource colours are the design's`() = check(LightStoreColors)
    @Test @Config(qualifiers = "night") fun `also at night`() = check(DarkStoreColors)

    private fun check(c: com.storescore.app.ui.theme.StoreColors) {
        assertEquals(c.surface.toArgb(), context.getColor(R.color.pb_widget_surface)); assertEquals(c.ink.toArgb(), context.getColor(R.color.pb_widget_ink))
        assertEquals(c.inkMuted.toArgb(), context.getColor(R.color.pb_widget_muted)); assertEquals(c.primary.toArgb(), context.getColor(R.color.pb_widget_primary))
        assertEquals(c.onPrimary.toArgb(), context.getColor(R.color.pb_widget_on_primary))
    }
}
