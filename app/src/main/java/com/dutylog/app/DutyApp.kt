package com.dutylog.app

import android.app.Application
import com.dutylog.app.widget.WidgetRefreshWorker

class DutyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        WidgetRefreshWorker.schedule(this)
    }
}
