package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {
    @Test
    fun `main activity starts without crashing`() {
        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertEquals(false, activity.isFinishing)
        controller.pause().stop().destroy()
    }

    @Test
    fun `application label uses new product identity`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Phone Diagnostic Pro", context.getString(R.string.app_name))
    }
}
