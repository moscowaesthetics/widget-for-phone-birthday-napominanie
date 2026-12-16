package com.example.nextevent

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = EventRepository(AppDb.get(app).eventDao())

    fun addEvent(name: String, dateText: String, onResult: (String) -> Unit) {
        val date = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()
        when {
            name.isBlank() -> onResult("Введите название")
            date == null -> onResult("Дата в формате ГГГГ-ММ-ДД")
            else -> viewModelScope.launch {
                repo.add(name.trim(), date)
                updateWidgetNow(getApplication())
                scheduleDaily(getApplication())
                onResult("Сохранено")
            }
        }
    }
}
