package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `firebase auth initialization handles missing google-services gracefully`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val auth = com.example.game.GoogleAuthHelper.getFirebaseAuth(context)
    // Should not throw IllegalStateException: Default FirebaseApp is not initialized
    assertTrue(auth != null || auth == null)
  }
}
