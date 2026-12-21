package ru.dsh.vidno

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import ru.dsh.vidno.ui.VidnoApp
import ru.dsh.vidno.ui.VidnoViewModel
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val viewModel: VidnoViewModel by viewModels {
        VidnoViewModel.factory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Widget deep links are one-shot: after a configuration-change
        // recreation the saved state must not reopen a sheet the user closed.
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            VidnoApp(viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.reload()
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        if (intent.getBooleanExtra(EXTRA_OPEN_SETTINGS, false)) {
            viewModel.openSettings()
        }
        if (intent.hasExtra(EXTRA_NEW_EVENT_DATE)) {
            val date = intent.getStringExtra(EXTRA_NEW_EVENT_DATE)
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            viewModel.openNewEvent(date)
        }
        intent.getStringExtra(EXTRA_OPEN_DAY)?.let { raw ->
            runCatching { LocalDate.parse(raw) }.getOrNull()?.let(viewModel::openDayFromExternal)
        }
        if (intent.hasExtra(EXTRA_OPEN_EVENT_ID)) {
            val id = intent.getLongExtra(EXTRA_OPEN_EVENT_ID, -1L)
            if (id >= 0L) {
                val start = intent.getLongExtra(EXTRA_OPEN_EVENT_START, -1L).takeIf { it >= 0L }
                viewModel.openEventFromExternal(id, start)
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_SETTINGS = "ru.dsh.vidno.extra.OPEN_SETTINGS"
        const val EXTRA_NEW_EVENT_DATE = "ru.dsh.vidno.extra.NEW_EVENT_DATE"
        const val EXTRA_OPEN_DAY = "ru.dsh.vidno.extra.OPEN_DAY"
        const val EXTRA_OPEN_EVENT_ID = "ru.dsh.vidno.extra.OPEN_EVENT_ID"
        const val EXTRA_OPEN_EVENT_START = "ru.dsh.vidno.extra.OPEN_EVENT_START"
    }
}
