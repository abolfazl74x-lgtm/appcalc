package com.example

import android.app.Application

class LabCalcApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            com.example.ui.wellness.timeline.LabTimelineSessionManager.init(this)
        } catch (_: Throwable) {}
        try {
            com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(this)
        } catch (_: Throwable) {}
    }
}
