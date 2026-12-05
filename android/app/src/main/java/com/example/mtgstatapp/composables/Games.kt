package com.example.mtgstatapp.composables

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.mtgstatapp.R
import com.example.mtgstatapp.viewmodel.ViewModel
import edu.csci4420.commander.proto.Card
import edu.csci4420.commander.proto.PlayerProfile

/*Currently placeholder text, but will show game data sourced from database in LazyList with Card composables
* for each game. Data to include would be players, their associated commanders and who won. Playgroups should be
* implemented to allow for filtering by playgroup.*/

@Composable
fun GameScreen(viewModel: ViewModel){
    Column(
        modifier = Modifier
            .background(Color(0xFF1C4DA4))
            .fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {

        GameCard(viewModel)

    }
}

//Reusable and mutable game card to be called from LazyColumn, for each game of current player
//Can "dropdown" for more granular view
@Composable
fun GameCard(viewModel : ViewModel){

    viewModel.currentPlayerMatchHistory.forEach { match ->
        var expandedView  by remember{ mutableStateOf(false) }
        val rotation by animateFloatAsState(
            targetValue = if (expandedView) 180f else 0f,
            label = "Dropdown"
        )
        viewModel.getMatch(match.matchId)
        val winnerUsername = remember(match) {
            match.participantsList.find {
                it.player.playerId == match.result.winnerPlayerId
            }?.player?.username ?: match.result.winnerPlayerId
        }
        var players: List<PlayerProfile> = emptyList()
        var commanders : List<Card> = emptyList()
        match.participantsList.forEach {
            participant -> players += participant.player
            commanders += participant.commander
        }

        Card(modifier = Modifier
            .heightIn(max = 280.dp)
            .fillMaxWidth()
            .animateContentSize()
            .clickable{expandedView = !expandedView}
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Text(with(viewModel){match.createdAtUnixSeconds.timeFormatter()})
                Icon(
                    modifier = Modifier.rotate(rotation),
                    painter = painterResource(R.drawable.rounded_arrow_drop_down_24),
                    contentDescription = "Dropdown arrow")

            }

            if (expandedView)
            {
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("PLAYERS")
                        players.forEach { player -> Column(modifier = Modifier.fillMaxWidth()) {
                            Text(player.username)
                        }
                        }
                    }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("COMMANDERS")
                        commanders.forEach { commander -> Column(modifier = Modifier.fillMaxWidth()) {
                            Text(commander.name)
                        }
                        }
                    }
                    Spacer(modifier = Modifier.padding(16.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("WINNING PLAYER : ${winnerUsername}")
                    }
                }
            }
        }
    }
}