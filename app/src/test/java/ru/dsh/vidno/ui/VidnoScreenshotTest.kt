package ru.dsh.vidno.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dsh.vidno.Fixtures
import ru.dsh.vidno.data.SettingsStore
import ru.dsh.vidno.data.WidgetForm
import ru.dsh.vidno.domain.FixedAppClock
import java.io.File
import java.io.FileOutputStream

/**
 * Robolectric native-graphics screenshots used as QA evidence for the app
 * window. They are not a substitute for testing on a real Android device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VidnoScreenshotTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        SettingsStore.prefs(context).edit().clear().commit()
    }

    private fun launchAndCapture(name: String) {
        val repo = FakeCalendarRepository()
        val vm = VidnoViewModel(
            repository = repo,
            settingsStore = SettingsStore(context),
            clock = FixedAppClock(Fixtures.nowMillis(), Fixtures.MSK),
            ioDispatcher = Dispatchers.Unconfined,
            autoTick = false,
            onDataChanged = {},
        )
        rule.setContent { VidnoApp(vm) }
        rule.waitUntil(10_000) {
            rule.onAllNodesWithTag("calendar-screen", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() ||
                rule.onAllNodesWithTag("upcoming-screen", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitForIdle()
        val decor = rule.activity.window.decorView
        val width = decor.width
        val height = decor.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { decor.draw(Canvas(bitmap)) }
        val dir = File(System.getProperty("user.dir"), "build/qa-screenshots").apply { mkdirs() }
        val out = File(dir, name)
        FileOutputStream(out).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SCREENSHOT $name ${bitmap.width}x${bitmap.height} ${out.absolutePath}")
    }

    @Test
    fun captureCalendar() {
        launchAndCapture("app-calendar.png")
    }

    @Test
    fun captureUpcoming() {
        SettingsStore.edit(context) { it.copy(form = WidgetForm.UPCOMING) }
        launchAndCapture("app-upcoming.png")
    }
}
