package com.example.myapplication

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val eventDao = database.eventDao()

    val allEvents: StateFlow<List<Event>> = eventDao.getAllEvents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addEvent(title: String, description: String, dateTime: LocalDateTime, isTask: Boolean) {
        viewModelScope.launch {
            val event = Event(title = title, description = description, dateTime = dateTime, isTask = isTask)
            eventDao.insertEvent(event)
            scheduleNotification(event)
        }
    }

    fun deleteEvent(event: Event) {
        viewModelScope.launch {
            eventDao.deleteEvent(event)
        }
    }

    fun toggleTaskCompletion(event: Event) {
        viewModelScope.launch {
            eventDao.updateEvent(event.copy(isCompleted = !event.isCompleted))
        }
    }

    private fun scheduleNotification(event: Event) {
        val intent = Intent(getApplication(), EventReceiver::class.java).apply {
            putExtra("title", event.title)
            putExtra("description", event.description)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            getApplication(),
            event.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager = getApplication<Application>().getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAtMillis = event.dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        if (triggerAtMillis > System.currentTimeMillis()) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }
}
