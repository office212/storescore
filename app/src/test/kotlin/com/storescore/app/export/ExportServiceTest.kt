package com.storescore.app.export

import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.storescore.app.di.StoreScoreApp
import com.storescore.app.reliability.Notices
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

@RunWith(AndroidJUnit4::class)
class ExportServiceTest {
    /** On a phone a foreground notification without its channel ends the app. */
    @Test fun `the channel exists by the time the service shows itself`() {
        val app = ApplicationProvider.getApplicationContext<StoreScoreApp>()
        Robolectric.buildService(ExportService::class.java).create().startCommand(0, 1)
        assertNotNull(app.getSystemService(NotificationManager::class.java).getNotificationChannel(Notices.EXPORT))
    }
}
