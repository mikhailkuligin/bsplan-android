package ru.dsh.vidno.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ru.dsh.vidno.Fixtures
import ru.dsh.vidno.data.WidgetForm
import ru.dsh.vidno.data.WidgetSettings
import java.io.File
import java.io.FileOutputStream

/** Native-graphics QA evidence for the RemoteViews layouts. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetScreenshotTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun capture(name: String, rv: android.widget.RemoteViews, width: Int, height: Int) {
        val host = FrameLayout(context)
        val view: View = rv.apply(context, host)
        host.addView(view)
        host.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        host.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        host.draw(Canvas(bitmap))
        val dir = File(System.getProperty("user.dir"), "build/qa-screenshots").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("WIDGET_SCREENSHOT $name ${bitmap.width}x${bitmap.height}")
    }

    @Test
    fun calendarWidgetAtFourBySixCells() {
        val rv = WidgetRenderer.buildCalendarRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK, WidgetSettings(), Fixtures.events(), 720,
        )
        capture("widget-calendar.png", rv, 720, 1440)
    }

    @Test
    fun upcomingWidgetAtFourBySixCells() {
        val rv = WidgetRenderer.buildAgendaRemoteViews(
            context, 1, Fixtures.nowMillis(), Fixtures.MSK,
            WidgetSettings(form = WidgetForm.UPCOMING), Fixtures.events(), 720,
        )
        capture("widget-upcoming.png", rv, 720, 1440)
    }
}
