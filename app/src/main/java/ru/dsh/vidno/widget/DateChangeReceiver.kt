package ru.dsh.vidno.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Refreshes widgets after midnight, manual clock or timezone changes. */
class DateChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> VidnoWidgetProvider.requestRefresh(context)
        }
    }
}
