package com.med.sleepmanager

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.med.sleepmanager.update.UpdateInstaller
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpdateInstallerIntentTest {

    @Test
    fun installerOpensInItsOwnTask() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val apk = File(File(context.cacheDir, "updates"), "SleepManager-test.apk")

        val intent = UpdateInstaller.installIntent(context, apk)

        assertEquals("application/vnd.android.package-archive", intent.type)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }
}
