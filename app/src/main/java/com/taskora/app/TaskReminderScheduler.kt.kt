package com.taskora.app

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Duration
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

object TaskReminderScheduler {

    private const val PREFS = "TaskoraReminderData"
    private const val SAVED_WORK_NAMES = "scheduled_work_names"

    fun scheduleTasks(
        context: Context,
        tasks: List<TaskItem>
    ) {
        val workManager = WorkManager.getInstance(context)

        val preferences = context.getSharedPreferences(
            PREFS,
            Context.MODE_PRIVATE
        )

        val previousNames = preferences
            .getStringSet(SAVED_WORK_NAMES, emptySet())
            ?.toSet() ?: emptySet()

        val currentNames = mutableSetOf<String>()

        tasks.forEachIndexed { index, task ->

            if (
                task.done ||
                task.time.equals("No deadline", ignoreCase = true)
            ) {
                return@forEachIndexed
            }

            val deadline = try {
                val date = LocalDate.parse(task.date)

                val time = LocalTime.parse(
                    task.time.trim(),
                    DateTimeFormatter.ofPattern(
                        "hh:mm a",
                        Locale.US
                    )
                )

                LocalDateTime.of(date, time)

            } catch (e: Exception) {
                return@forEachIndexed
            }

            val taskKey = "${index}_${task.title}_${task.date}_${task.time}"
                .hashCode()
                .toUInt()
                .toString()

            val reminderName = "taskora_reminder_$taskKey"
            val overdueName = "taskora_overdue_$taskKey"

            val now = LocalDateTime.now()

            if (deadline.isAfter(now)) {

                currentNames.add(reminderName)

                val reminderTime = deadline.minusMinutes(30)

                val reminderDelay = Duration.between(
                    now,
                    reminderTime
                ).toMillis().coerceAtLeast(0)

                enqueueReminder(
                    context = context,
                    workName = reminderName,
                    title = task.title,
                    message = "Your task is approaching its deadline.",
                    notificationId = taskKey.hashCode() and 0x7fffffff,
                    delay = reminderDelay
                )
            }

            currentNames.add(overdueName)

            val overdueDelay = Duration.between(
                now,
                deadline
            ).toMillis().coerceAtLeast(0)

            enqueueReminder(
                context = context,
                workName = overdueName,
                title = task.title,
                message = "This task has reached its deadline.",
                notificationId = (taskKey.hashCode() and 0x7fffffff) + 1,
                delay = overdueDelay
            )
        }

        previousNames
            .filterNot { it in currentNames }
            .forEach { oldName ->
                workManager.cancelUniqueWork(oldName)
            }

        preferences.edit()
            .putStringSet(SAVED_WORK_NAMES, currentNames)
            .apply()
    }

    private fun enqueueReminder(
        context: Context,
        workName: String,
        title: String,
        message: String,
        notificationId: Int,
        delay: Long
    ) {
        val inputData = Data.Builder()
            .putString("task_title", title)
            .putString("message", message)
            .putInt("notification_id", notificationId)
            .putString("event_key", workName)
            .build()

        val request = OneTimeWorkRequestBuilder<TaskReminderWorker>()
            .setInputData(inputData)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag("taskora_task_reminders")
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(
                workName,
                ExistingWorkPolicy.REPLACE,
                request
            )
    }
}