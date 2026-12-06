package com.example.mtgstatapp.composables

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.mtgstatapp.R
import com.example.mtgstatapp.viewmodel.ViewModel
import edu.csci4420.commander.proto.Match

@Composable
fun GameScreen(viewModel: ViewModel, modifier: Modifier = Modifier) {
    val playerId = viewModel.currentPlayer.playerId
    val matches = viewModel.currentPlayerMatchHistory
    val loading = viewModel.isLoadingMatchHistory
    val error = viewModel.matchHistoryError

    //Launched effect to refresh match history
    LaunchedEffect(playerId) {
        viewModel.refreshMatchHistory()
    }

    Column(modifier = modifier.fillMaxSize().background(Color(0xFF1C4DA4))) {
        //Heading block
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            //Title
            Text("Match History", color = Color.White, style = MaterialTheme.typography.titleLarge)
            //Refresh button
            OutlinedButton(
                onClick = viewModel::refreshMatchHistory,
                enabled = playerId.isNotEmpty() && !loading && !viewModel.offlineProfile
            ) { Text("Refresh", color = Color.White) }
        }
        //Offline state indicator
        if (viewModel.offlineProfile) {
            Text("Offline · saved matches", modifier = Modifier.padding(horizontal = 16.dp), color = Color.White)
        }
        //Loading block that will show messaged in case of errors or no matches found
        if (matches.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when {
                    loading -> CircularProgressIndicator(color = Color.White)
                    error != null -> Text(error, color = Color.White)
                    playerId.isEmpty() -> Text("Sign in to see your matches", color = Color.White)
                    else -> Text("No completed matches yet", color = Color.White)
                }
            }
        } else {
            //If matches are not empty load and then display a lazyColumn with the GameCards
            if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            if (error != null) Text(error, modifier = Modifier.padding(16.dp), color = Color.White)
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(matches, key = { it.matchId }) { match ->
                    GameCard(match, playerId, viewModel.formatMatchTime(match), viewModel::findCardName)
                }
                //Load more match history
                if (viewModel.hasMoreMatchHistory && !viewModel.offlineProfile) {
                    item {
                        OutlinedButton(
                            onClick = viewModel::loadMoreMatchHistory,
                            enabled = !loading,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Load more matches", color = Color.White) }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameCard(match: Match, playerId: String, playedAt: String, lookupCard: suspend (String) -> String?) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "Match details")
    val winnerId = match.result.winnerPlayerId
    Card(
        onClick = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth().animateContentSize()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                //Display for each match if player won or loss
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (winnerId == playerId) "Win" else "Loss", style = MaterialTheme.typography.titleMedium)
                    Text(playedAt, style = MaterialTheme.typography.bodySmall)
                }
                Icon(
                    painter = painterResource(R.drawable.rounded_arrow_drop_down_24),
                    contentDescription = if (expanded) "Hide match details" else "Show match details",
                    modifier = Modifier.rotate(rotation)
                )
            }
            if (expanded) {
                match.participantsList.forEach { participant ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        //Game information per participant basis
                        Column(modifier = Modifier.weight(1f)) {
                            Text(participant.player.username, style = MaterialTheme.typography.bodyLarge)
                            Text(participant.commander.name.ifBlank { "Commander unavailable" })
                            if (participant.player.playerId == winnerId && match.result.hasMostValuableCardScryfallId()) {
                                ResultCardLabel("Most Valuable Card", match.result.mostValuableCardScryfallId, lookupCard)
                            }
                            match.result.losingCardsList.firstOrNull { it.playerId == participant.player.playerId }?.let {
                                ResultCardLabel("Losing Card", it.scryfallId, lookupCard)
                            }
                        }
                        if (participant.player.playerId == winnerId) {
                            Text("Winner", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}


//Result Cards to display option fields like most valuable or losing card
@Composable
private fun ResultCardLabel(label: String, printingId: String, lookupCard: suspend (String) -> String?) {
    var name by remember(printingId) { mutableStateOf<String?>(null) }
    LaunchedEffect(printingId) { name = lookupCard(printingId) }
    Text("$label · ${name ?: "Card details unavailable"}", style = MaterialTheme.typography.bodySmall)
}
