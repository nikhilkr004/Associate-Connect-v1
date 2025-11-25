package com.example.associateconnect.Notification

import android.app.Application


class AdvisorApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Create notification channel
        val notificationHelper = AdvisorNotificationHelper(this)
        notificationHelper.createNotificationChannel()
    }
}