package com.example.nextevent

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

private val EVENT_LINE = Regex("""^(.+?)[\s|;]+(\d{1,2}\.\d{1,2}|\d{4}-\d{2}-\d{2})$""")
private val DAY_MONTH = Regex("""^(\d{1,2})\.(\d{1,2})$""")
private val MONTH_DAY = Regex("""^(\d{1,2})-(\d{1,2})$""")

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = EventRepository(AppDb.get(app).eventDao())

    val events: StateFlow<List<Event>> = repo.allEvents.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    fun addEvent(name: String, dateText: String, onResult: (String) -> Unit) {
        val raw = dateText.trim()
        if (name.isBlank()) {
            onResult("Введите название")
            return
        }

        val exact = runCatching { LocalDate.parse(raw) }.getOrNull()
        val dm = DAY_MONTH.matchEntire(raw)

        when {
            exact != null -> viewModelScope.launch {
                repo.add(name.trim(), exact)
                refresh()
                onResult("Сохранено")
            }

            dm != null -> {
                val day = dm.groupValues[1].toInt()
                val month = dm.groupValues[2].toInt()
                val generated = recurring(name.trim(), day, month)
                if (generated.isEmpty()) {
                    onResult("Некорректная дата")
                } else {
                    viewModelScope.launch {
                        repo.addAll(generated)
                        refresh()
                        onResult("Сохранено на 6 лет")
                    }
                }
            }

            else -> onResult("Дата в формате ДД.ММ или ГГГГ-ММ-ДД")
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

        text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { line ->
                val m = EVENT_LINE.matchEntire(line)
                if (m == null) {
                    skipped++
                    return@forEach
                }

                val name = m.groupValues[1].trim(' ', '|', ';')
                val rawDate = m.groupValues[2]
                val exact = runCatching { LocalDate.parse(rawDate) }.getOrNull()

                if (exact != null) {
                    result += Event(name = name, dateEpochDay = exact.toEpochDay())
                    return@forEach
                }

                val dm = DAY_MONTH.matchEntire(rawDate)
                val md = if (dm == null) MONTH_DAY.matchEntire(rawDate) else null
                val day: Int
                val month: Int

                when {
                    dm != null -> {
                        day = dm.groupValues[1].toInt()   // ДД
                        month = dm.groupValues[2].toInt() // ММ
                    }
                    md != null -> {
                        month = md.groupValues[1].toInt() // старый формат ММ-ДД
                        day = md.groupValues[2].toInt()
                    }
                    else -> {
                        skipped++
                        return@forEach
                    }
                }

                val generated = recurring(name, day, month)
                if (generated.isEmpty()) skipped++ else result.addAll(generated)
            }

        return result to skipped
    }

    private fun recurring(name: String, day: Int, month: Int): List<Event> {
        val result = mutableListOf<Event>()
        for (year in LocalDate.now().year..LocalDate.now().year + 5) {
            val date = runCatching { LocalDate.of(year, month, day) }.getOrNull()
            if (date != null) {
                result += Event(name = name, dateEpochDay = date.toEpochDay())
            }
        }
        return result
    }
}
