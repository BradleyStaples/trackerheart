package com.trackerheart

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.trackerheart.data.InMemoryRepository
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TestRunnerTest {
    @Test
    fun instrumentedTestsNeverUseFirebase() {
        val application = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
        assertTrue(application is InMemoryTrackerheartApplication)
        assertTrue((application as TrackerheartApplication).container.repository is InMemoryRepository)
    }
}
