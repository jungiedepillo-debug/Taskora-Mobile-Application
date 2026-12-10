package com.taskora.app

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class TaskReminderWorker(
    context: Context,
    workerParams: WorkerParameters
) : Worker(context, workerParams) {

    override fun doWork(): Result {
        val title = inputData.getString("task_title")
            ?: "Task reminder"

        val message = inputData.getString("message")
            ?: "Check your task deadline."

        val notificationId = inputData.getInt(
            "notification_id",
            1001
        )

        val eventKey = inputData.getString("event_key")
            ?: return Result.failure()

        val preferences = applicationContext.getSharedPreferences(
            "TaskoraDeliveredNotifications",
            Context.MODE_PRIVATE
        )

        if (preferences.getBoolean(eventKey, false)) {
            return Result.success()
        }

        preferences.edit()
            .putBoolean(eventKey, true)
            .commit()

        NotificationHelper.showNotification(
            applicationContext,
            title,
            message,
            notificationId
        )

        return Result.success()
    }
}