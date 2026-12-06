package com.example.mtgstatapp.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.mtgstatapp.viewmodel.ViewModel
import edu.csci4420.commander.proto.Card
import io.grpc.StatusException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList

/*Dialog to pick commander before match submission. Shows for each player in the room to ensure players and
* commanders are linked*/
@Composable
fun CardPicker(
    viewModel: ViewModel,
    title: String,
    commandersOnly: Boolean,
    onDismiss: () -> Unit,
    onSelected: (Card) -> Unit,
    onClear: (() -> Unit)? = null
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Card>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(query) {
        results = emptyList()
        searched = false
        error = null
        loading = query.trim().length >= 2
        if (!loading) return@LaunchedEffect
        delay(350)
        try {
            results = viewModel.searchCards(query.trim(), commandersOnly).toList()
        } catch (e: StatusException) {
            error = e.status.description ?: "Card search failed. Try again when connected."
        }
        searched = true
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search by card name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                when {
                    loading -> CircularProgressIndicator(Modifier.padding(8.dp))
                    error != null -> Text(error.orEmpty())
                    searched && results.isEmpty() -> Text("No cards found")
                    else -> Unit
                }
                LazyColumn(Modifier.heightIn(max = 240.dp)) {
                    items(results, key = { it.scryfallId }) { card ->
                        TextButton(onClick = { onSelected(card) }, modifier = Modifier.fillMaxWidth()) {
                            Text(card.name)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = onClear?.let { clear ->
            { TextButton(onClick = clear) { Text("Clear selection") } }
        }
    )
}
