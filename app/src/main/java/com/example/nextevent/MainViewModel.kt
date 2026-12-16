package com.example.nextevent

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = EventRepository(AppDb.get(app).eventDao())

    val events: StateFlow<List<Event>> = repo.allEvents.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    fun addEvent(name: String, dateText: String, onResult: (String) -> Unit) {
        val date = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()
        when {
            name.isBlank() -> onResult("Введите название")
            date == null -> onResult("Дата в формате ГГГГ-ММ-ДД")
            else -> viewModelScope.launch {
                repo.add(name.trim(), date)
                refresh()
                onResult("Сохранено")
            }
        }
    }

    fun addBatch(text: String, onResult: (String) -> Unit) {
        val (events, skipped) = parseBatch(text)
        if (events.isEmpty()) {
            onResult("Нечего добавить")
            return
        }
        viewModelScope.launch {
            repo.addAll(events)
            refresh()
            onResult("Добавлено: ${events.size}. Пропущено строк: $skipped")
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            repo.delete(id)
            refresh()
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            repo.clear()
            refresh()
        }
    }

    private suspend fun refresh() {
        updateWidgetNow(getApplication())
        scheduleDaily(getApplication())
    }

    private fun parseBatch(text: String): Pair<List<Event>, Int> {
        val result = mutableListOf<Event>()
        var skipped = 0
        val now = LocalDate.now()

        text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { line ->
                val parts = line.split('|', ';').map { it.trim() }
                if (parts.size != 2 || parts[0].isBlank()) {
                    skipped++
                    return@forEach
                }

                val name = parts[0]
                val rawDate = parts[1]
                val exact = runCatching { LocalDate.parse(rawDate) }.getOrNull()

                if (exact != null) {
                    result += Event(name = name, dateEpochDay = exact.toEpochDay())
                } else {
                    val md = Regex("^(\\d{1,2})-(\\d{1,2})$").matchEntire(rawDate)
                    if (md == null) {
                        skipped++
                        return@forEach
                    }
                    val month = md.groupValues[1].toInt()
                    val day = md.groupValues[2].toInt()
                    var added = false
                    for (year in now.year..now.year + 5) {
                        val date = runCatching { LocalDate.of(year, month, day) }.getOrNull()
                        if (date != null) {
                            result += Event(name = name, dateEpochDay = date.toEpochDay())
                            added = true
                        }
                    }
                    if (!added) skipped++
                }
            }

        return result to skipped
    }
}
