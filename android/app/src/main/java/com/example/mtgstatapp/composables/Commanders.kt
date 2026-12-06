package com.example.mtgstatapp.composables

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.example.mtgstatapp.R
import com.example.mtgstatapp.viewmodel.ViewModel
import edu.csci4420.commander.proto.Card
import java.text.NumberFormat

/*LazyColumn holds Cards that can scroll when there are over the limit without*/
@Composable
fun MyCommanderScreen(viewModel: ViewModel, modifier: Modifier = Modifier) {
    val commanders = viewModel.currentPlayerCommanderList
    LazyColumn(
        modifier.fillMaxSize().background(Color(0xFF1C4DA4)),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("My Commanders", color = Color.White, style = MaterialTheme.typography.titleLarge)
        }
        //Loading message
        if (commanders.isEmpty()) {
            item {
                val message = if (viewModel.isLoadingMatchHistory) "Loading commanders…" else "No commanders from saved matches"
                Text(message, color = Color.White)
            }
        }
        //Pull Cards for each commander
        items(commanders, key = { it.scryfallId }) { commander ->
            CommanderCard(viewModel, commander)
        }
        //Button to load more history
        if (viewModel.hasMoreMatchHistory && !viewModel.offlineProfile) {
            item {
                OutlinedButton(
                    onClick = viewModel::loadMoreMatchHistory,
                    enabled = !viewModel.isLoadingMatchHistory
                ) { Text("Load more matches", color = Color.White) }
            }
        }
    }
}

/*Card that will expand to show that specific commander's wins, losses, games played and winrate */
@Composable
private fun CommanderCard(viewModel: ViewModel, commander: Card) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "Commander stats")

    Card(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth().animateContentSize()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            //Row to make image and name of card appear in line arranged with one another
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val imageUrl = viewModel.imageFromScryfall(commander)
                if (imageUrl.isNotBlank()) {
                    //Image Composable
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(imageUrl).build(),
                        imageLoader = viewModel.imageLoader,
                        contentDescription = commander.name,
                        modifier = Modifier.width(70.dp).aspectRatio(244f / 340f)
                    )
                }
                //Commander Name
                Text(commander.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                //Dropdown arrow
                Icon(
                    modifier = Modifier.rotate(rotation),
                    painter = painterResource(R.drawable.rounded_arrow_drop_down_24),
                    contentDescription = if (expanded) "Hide commander stats" else "Show commander stats"
                )
            }
            //Expanded text fields
            if (expanded) {
                val stats = viewModel.commanderWinLoss(commander)
                val winRate = NumberFormat.getPercentInstance().format(stats.winrate.toDouble() / 100)
                Text("${stats.wins} wins · ${stats.losses} losses")
                if (stats.gamesPlayed == 1){
                    Text("${stats.gamesPlayed} time played · $winRate win rate")
                }
                else
                {
                    Text("${stats.gamesPlayed} times played · $winRate win rate")
                }

                if (viewModel.hasMoreMatchHistory) Text("Based on downloaded matches")
            }
        }
    }
}
