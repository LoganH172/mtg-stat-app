package com.example.mtgstatapp.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.mtgstatapp.viewmodel.ViewModel
import java.text.NumberFormat

@Composable
fun LeaderboardScreen(viewModel: ViewModel, modifier: Modifier = Modifier) {
    //Launched effect to refresh the leaderboard stat
    LaunchedEffect(viewModel.currentPlayer.playerId) { viewModel.refreshLeaderboard() }

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Leaderboard", style = MaterialTheme.typography.headlineSmall)
            OutlinedButton(
                onClick = viewModel::refreshLeaderboard,
                enabled = !viewModel.isLoadingLeaderboard && !viewModel.offlineProfile
            ) { Text("Refresh") }
        }
        //Loading
        if (viewModel.isLoadingLeaderboard) LinearProgressIndicator(Modifier.fillMaxWidth())
        val message = when {
            viewModel.offlineProfile -> "Offline · last saved standings"
            viewModel.leaderboardError != null -> viewModel.leaderboardError
            viewModel.leaderboardPage.isEmpty() && !viewModel.isLoadingLeaderboard -> "No players yet"
            else -> null
        }
        message?.let { Text(it, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }

        val percent = NumberFormat.getPercentInstance()
        //LazyColumn that shows Cards depending on who has the highest rank calculated from wins and winrate
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(viewModel.leaderboardPage, key = { it.player.playerId }) { entry ->
                Card(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("#${entry.rank}", style = MaterialTheme.typography.titleMedium)
                        Column(Modifier.weight(1f)) {
                            Text(entry.player.username, style = MaterialTheme.typography.titleMedium)
                            Text("${entry.overall.wins} W · ${entry.overall.losses} L · ${entry.overall.gamesPlayed} played")
                        }
                        Text(percent.format(entry.overall.winPercentage / 100))
                    }
                }
            }
            if (viewModel.hasMoreLeaderboard && !viewModel.offlineProfile) {
                item {
                    OutlinedButton(onClick = viewModel::loadMoreLeaderboard, enabled = !viewModel.isLoadingLeaderboard) {
                        Text("Load more")
                    }
                }
            }
        }
    }
}
