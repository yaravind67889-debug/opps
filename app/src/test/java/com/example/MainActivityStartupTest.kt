package com.example

import android.content.Context
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import coil.request.CachePolicy
import com.example.data.firebase.FirestoreClient
import com.example.notifications.AdminAlertNotifier
import com.example.notifications.AdminAlertPollJobService
import com.example.ui.viewmodel.RedeemHubViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.MemoryCacheSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = RedeemHubApplication::class)
class MainActivityStartupTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    private fun ensureTestFirebase(context: Context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:177128181146:android:610ebb99fdcc51b1bcbe23")
                    .setApiKey("AIzaSyDummyTestKeyForRobolectric123456")
                    .setProjectId("gen-lang-client-0785289983")
                    .build()
            )
        }
    }

    @Test
    fun `main activity cold start on Android 15 renders auth gate without crashing`() {
        composeTestRule.waitForIdle()
        assertNotNull(composeTestRule.activity)
        composeTestRule.onNodeWithTag("google_sign_in_button").assertExists()
    }

    @Test
    fun `firestore uses memory-only cache and coil disables disk cache`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ensureTestFirebase(context)

        val db = FirestoreClient.getDatabase(context)
        assertTrue(db.firestoreSettings.cacheSettings is MemoryCacheSettings)

        val app = context.applicationContext as RedeemHubApplication
        val imageLoader = app.newImageLoader()
        assertEquals(CachePolicy.DISABLED, imageLoader.defaults.diskCachePolicy)
        assertNull(imageLoader.diskCache)
    }

    @Test
    fun `viewmodel and alert services handle edge cases without crashing on Android 15`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        ensureTestFirebase(context)

        val vm = RedeemHubViewModel(context.applicationContext as android.app.Application)
        vm.syncUserProfile("Test User", "test@example.com")
        vm.setAdminSparksMaxDiscountPercent(25)

        AdminAlertNotifier.ensureNotificationChannel(context)
        AdminAlertNotifier.hasAlreadyNotified(context, "test_startup_dedup_key")
        AdminAlertPollJobService.scheduleIfPrimaryAdmin(context, "yaravind67889@gmail.com")
        AdminAlertPollJobService.cancelSchedule(context)
        AdminAlertPollJobService.scheduleIfPrimaryAdmin(context, "customer@example.com")
    }
}
