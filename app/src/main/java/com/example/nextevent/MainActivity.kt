package com.example.nextevent

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val UI_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scheduleDaily(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AddEventScreen(vm)
                }
            }
        }
    }
}

@Composable
fun AddEventScreen(vm: MainViewModel) {
    var name by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var bulk by remember { mutableStateOf("") }
    val context = LocalContext.current
    val events by vm.events.collectAsState()

    AddEventContent(
        name = name,
        onNameChange = { name = it },
        date = date,
        onDateChange = { date = it },
        bulk = bulk,
        onBulkChange = { bulk = it },
        events = events,
        onAddSingle = {
            vm.addEvent(name, date) { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                if (msg.startsWith("Сохранено")) {
                    name = ""
                    date = ""
                }
            }
        },
        onAddBatch = {
            vm.addBatch(bulk) { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                if (msg.startsWith("Добавлено")) bulk = ""
            }
        },
        onDelete = { id -> vm.delete(id) },
        onClear = {
            vm.clearAll()
            Toast.makeText(context, "История очищена", Toast.LENGTH_SHORT).show()
        }
    )
}

@Composable
private fun AddEventContent(
    name: String,
    onNameChange: (String) -> Unit,
    date: String,
    onDateChange: (String) -> Unit,
    bulk: String,
    onBulkChange: (String) -> Unit,
    events: List<Event>,
    onAddSingle: () -> Unit,
    onAddBatch: () -> Unit,
    onDelete: (Long) -> Unit,
    onClear: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Одно событие", style = MaterialTheme.typography.titleMedium)

        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("Название") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = date,
            onValueChange = onDateChange,
            label = { Text("Дата (ДД.ММ или ГГГГ-ММ-ДД)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(onClick = onAddSingle, modifier = Modifier.fillMaxWidth()) {
            Text("Добавить одно")
        }

        HorizontalDivider()

        Text("Сразу на несколько лет", style = MaterialTheme.typography.titleMedium)

        OutlinedTextField(
            value = bulk,
            onValueChange = onBulkChange,
            label = { Text("Название ДД.ММ") },
            placeholder = {
                Text("День рождения 12.03\nНовый год 01.01\nЮбилей 2030-08-15")
            },
            minLines = 4,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "ДД.ММ повторяется на текущий год и ещё 5 лет вперёд. Можно также «Название|ДД.ММ».",
            style = MaterialTheme.typography.bodySmall
        )

        Button(onClick = onAddBatch, modifier = Modifier.fillMaxWidth()) {
            Text("Добавить пакетом")
        }

        HorizontalDivider()

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "История (${events.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = onClear) {
                Text("Очистить")
            }
        }

        LazyColumn(modifier = Modifier.weight(1f)) {
            items(events, key = { it.id }) { event ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = "${LocalDate.ofEpochDay(event.dateEpochDay).format(UI_DATE_FMT)} — ${event.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onDelete(event.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Удалить")
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun AddEventContentPreview() {
    MaterialTheme {
        AddEventContent(
            name = "",
            onNameChange = {},
            date = "",
            onDateChange = {},
            bulk = "День рождения 12.03\nНовый год 01.01",
            onBulkChange = {},
            events = listOf(
                Event(1, "Новый год", LocalDate.of(2027, 1, 1).toEpochDay()),
                Event(2, "День рождения", LocalDate.of(2027, 3, 12).toEpochDay())
            ),
            onAddSingle = {},
            onAddBatch = {},
            onDelete = {},
            onClear = {}
        )
    }
}
