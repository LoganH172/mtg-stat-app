package com.example.mtgstatapp.composables

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType.Companion.PrimaryEditable
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mtgstatapp.R
import com.example.mtgstatapp.viewmodel.ViewModel
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import edu.csci4420.commander.proto.Match
import edu.csci4420.commander.proto.card
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

/*Intention is to have the home screen act as the player data screen.This way specific game data can be another screen
* with more granularity. The home screen will only show the most recent commander, date of last game, wins, losses, winrate,
* and possibly commander color breakdown if possible through Scryfall integration.*/
@Composable
fun HomeScreen(viewModel: ViewModel, modifier: Modifier){
    //Intialize current player's stats and match history (used for time and ensures other screens can just update)
    LaunchedEffect(viewModel.currentPlayer.playerId, viewModel.currentPlayerMatchHistory, viewModel.currentPlayerLatestCommander)
    {
        if (viewModel.currentPlayer.playerId.isNotEmpty())
        {
            viewModel.playerStats()
        }

    }
    //Future goal -> Break all complex elements into own composable function and let main call handle layout
    Box(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .fillMaxSize()
            .then(modifier)
    )
    {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.size(0.dp, 50.dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(400.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            )
            {
                LastCommanderImage(viewModel)
                ColorFrequencyPieChart(viewModel)
            }
            Spacer(modifier = Modifier.size(0.dp, 100.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            )
            {
                if (viewModel.currentPlayerLastTimePlayed == null){
                    Text("Loading...", fontWeight = FontWeight.W600)
                }
                else{

                    Text("Last Played:  ${viewModel.currentPlayerLastTimePlayed}",
                    fontWeight = FontWeight.W600)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            )
            {
                if (viewModel.currentPlayerWLRecord == null){
                    Text("Loading...", fontWeight = FontWeight.W600)
                }
                else
                {
                    Text("Wins: ${viewModel.currentPlayerWLRecord.wins}",
                    fontWeight = FontWeight.W600)

                    Text("Games Played: ${viewModel.currentPlayerWLRecord.gamesPlayed}",
                    fontWeight = FontWeight.W600)

                    Text("Winrate: ${viewModel.currentPlayerWLRecord.winPercentage}",
                    fontWeight = FontWeight.W600)
                }

            }

        }
        MatchFloatingDrawer(viewModel, modifier = Modifier.align(Alignment.BottomEnd))
        MatchDialogWindowController(viewModel)
    }
}
//Composable for floating action drawer when player clicks the floating action add button
@Composable
fun MatchFloatingDrawer(viewModel: ViewModel, modifier: Modifier){
        FloatingActionButtonMenu(
            modifier = modifier,
            expanded = viewModel.expandDrawer,
            button =
                {
                    ToggleFloatingActionButton(
                        checked = viewModel.expandDrawer,
                        onCheckedChange = { viewModel.expandDrawer = !viewModel.expandDrawer })
                    {
                        Icon(
                            painter = painterResource(R.drawable.rounded_add_24),
                            contentDescription = "Match Controls"
                        )
                    }
                })
        {
            FloatingActionButtonMenuItem(
                onClick = { viewModel.showDialog = true; viewModel.creatingMatch = true; viewModel.createMatch()},
                text = { Text("Create New Match") },
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.rounded_note_add_24),
                        contentDescription = "Create Match"
                    )
                }
            )
            FloatingActionButtonMenuItem(
                onClick = { viewModel.showDialog = true; viewModel.joiningMatch = true },
                text = { Text("Join Match") },
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.rounded_group_24),
                        contentDescription = "Join Match"
                    )
                }
            )
            if (viewModel.serverMatch.matchId.isNotEmpty()) {
                FloatingActionButtonMenuItem(
                    onClick = { viewModel.showDialog = true; viewModel.showingMatchRoom = true },
                    text = { Text("Match Room") },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.rounded_check_24),
                            contentDescription = "Match Room"
                        )
                    }
                )
            }
        }
    }


@Composable
fun MatchDialogWindowController(viewModel: ViewModel){
    if (viewModel.showDialog)
    {
        when{
            viewModel.creatingMatch ->{ CreateMatchDialog(viewModel) }
            viewModel.joiningMatch ->{JoinMatchDialog(viewModel)}
            viewModel.showingMatchRoom->{MatchRoomDialog(viewModel)}
        }
    }
}


@Composable
fun CreateMatchDialog(viewModel: ViewModel){
    val clipboard = LocalContext.current.getSystemService(ClipboardManager::class.java)
    val roomCode = viewModel.serverMatch.roomCode
    Dialog(onDismissRequest = {viewModel.onDismiss()}){
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.6f),
            shape = RoundedCornerShape(8.dp))
        {
            Column(modifier = Modifier.fillMaxSize()){
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    IconButton({viewModel.onDismiss()}) {
                        Icon(painterResource(R.drawable.rounded_close_24),
                            contentDescription = "Close Dialog")
                    }
                }
                if (!viewModel.isUpdatingMatch && viewModel.matchError == null && roomCode.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 36.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SelectionContainer {
                            Text(
                                text = roomCode,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0x3C939393))
                                    .padding(12.dp),
                                fontWeight = FontWeight.W900
                            )
                        }

                        IconButton(onClick = {
                            clipboard?.setPrimaryClip(ClipData.newPlainText("Room code", roomCode))
                        }) {
                            Icon(painterResource(R.drawable.rounded_content_copy_24),
                                contentDescription = "Copy Room Code")
                        }
                    }
                }
                Spacer(modifier = Modifier.padding(16.dp))

                Row(modifier = Modifier.fillMaxWidth().padding(12.dp))
                {
                    val error = viewModel.matchError
                    when {
                        error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                        viewModel.isUpdatingMatch -> Text("Creating room…")
                        roomCode.isNotBlank() -> Text("Have the other players enter this code under Join Match.")
                    }
                }
            }
        }
    }
}

@Composable
fun JoinMatchDialog(viewModel: ViewModel){
    //Add text saying match joined, already in match, match unable to be joined, etc.
    Dialog(onDismissRequest = {viewModel.onDismiss()}){
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.6f),
            shape = RoundedCornerShape(8.dp))
        {
            Column(modifier = Modifier.fillMaxSize()){
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    IconButton({viewModel.onDismiss()}) {
                        Icon(painterResource(R.drawable.rounded_close_24),
                            contentDescription = "Close Dialog")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 36.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically)
                {
                    OutlinedTextField(
                        value = viewModel.roomCodeTextField,
                        onValueChange = {viewModel.roomCodeTextField = it},
                        label = {Text("Enter your room code")}
                    )
                }
                Spacer(modifier = Modifier.padding(16.dp))
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp))
                {
                    Button(
                        onClick = { viewModel.joinMatch(viewModel.roomCodeTextField) },
                        enabled = viewModel.roomCodeTextField.isNotBlank() && !viewModel.isUpdatingMatch
                    ) {
                        Text("Join Match")
                    }
                }
                viewModel.matchError?.let { Text(it, modifier = Modifier.padding(12.dp)) }
            }
        }
    }
}
@Composable
fun MatchRoomDialog(viewModel: ViewModel) {
    val match = viewModel.serverMatch
    val playerId = viewModel.currentPlayer.playerId
    val isHost = match.createdByPlayerId == playerId
    val isComplete = match.hasResult()
    val players = match.participantsList
    val canSubmit = players.any { it.player.playerId == viewModel.winningPlayerID }
        && players.all { it.hasCommander() }

    LaunchedEffect(match.matchId) {
        viewModel.getMatch(match.matchId)
    }

    Dialog(onDismissRequest = { viewModel.onDismiss() }) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f),
            shape = RoundedCornerShape(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isComplete) "Completed match" else "Room ${match.roomCode}")
                    IconButton({ viewModel.onDismiss() }) {
                        Icon(painterResource(R.drawable.rounded_close_24),
                            contentDescription = "Close Dialog")
                    }
                }
                viewModel.matchError?.let { Text(it) }
                if (!isComplete) {
                    CommanderSelectDropdown(viewModel)
                }
                players.forEach { participant ->
                    val participantId = participant.player.playerId
                    val commander = participant.commander.name.ifEmpty { "Commander pending" }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(participant.player.username)
                            Text(commander)
                            if (isComplete && match.result.winnerPlayerId == participantId) {
                                Text("Winner")
                            }
                        }
                        if (isHost && !isComplete) {
                            Checkbox(
                                checked = viewModel.winningPlayerID == participantId,
                                onCheckedChange = { checked ->
                                    viewModel.winningPlayerID = if (checked) participantId else ""
                                },
                                enabled = !viewModel.isUpdatingMatch
                            )
                        }
                    }
                }
                if (!isComplete) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.getMatch(match.matchId) },
                            enabled = !viewModel.isUpdatingMatch
                        ) { Text("Refresh room") }
                        if (isHost) {
                            Button(
                                onClick = { viewModel.submitMatch(match.matchId, viewModel.winningPlayerID) },
                                enabled = canSubmit && !viewModel.isUpdatingMatch
                            ) { Text("Submit match") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CommanderSelectDropdown(viewModel: ViewModel){


    var searchCommander by remember { mutableStateOf("") }
    var expandDropdown by remember { mutableStateOf(false) }
    val searchResults = viewModel.cardSearchReturn.collectAsState()
    //Changes on keyed values
    LaunchedEffect(searchCommander, expandDropdown) {
        //Ignore other rows
        if (!expandDropdown)
            return@LaunchedEffect
        //Ignore short requests
        if (searchCommander.trim().length < 2)
        {
            viewModel.cardSearch("", false, 10)
            return@LaunchedEffect
        }
        //Debounce keystrokes to allow for live feed effect
        delay(100.milliseconds)
        viewModel.cardSearch(searchCommander, true, 10)
    }

    ExposedDropdownMenuBox(
        expanded = expandDropdown && searchResults.value.isNotEmpty(),
        onExpandedChange = {expandDropdown = it}){
        OutlinedTextField(
            value = searchCommander,
            onValueChange = {
                searchCommander = it
                expandDropdown = true
            },
            enabled = !viewModel.isUpdatingMatch,
            label = { Text("Search for your commander") },
            modifier = Modifier
                .menuAnchor(PrimaryEditable, enabled = true)
                .fillMaxWidth())
        ExposedDropdownMenu(
            expanded = expandDropdown && searchResults.value.isNotEmpty(),
            onDismissRequest = {expandDropdown = false}) {

            searchResults.value.forEach { card ->
                DropdownMenuItem(
                    text = {Text(card.name)},
                    enabled = !viewModel.isUpdatingMatch,
                    onClick = {
                        searchCommander = card.name
                        expandDropdown = false
                        viewModel.selectCommander(viewModel.serverMatch.matchId, card.scryfallId)
                    }
                )
            }
        }
    }
}

@Composable
fun ColorFrequencyPieChart(viewModel: ViewModel){

    val playedColor = viewModel.currentPlayerColorSplit.filter { it.gamesPlayed > 0 }
    val totalPlayedColor = playedColor.sumOf{it.gamesPlayed}.toFloat()
    if (totalPlayedColor <= 0)
    {
        Text("No color data found")
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.size(160.dp)) {
            var startAngle = -90f

            playedColor.forEach { stat ->
                val sweepAngle = (stat.gamesPlayed / totalPlayedColor) * 360f
                drawArc(
                    color = colorPicker(stat.colorCode),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    size = Size(size.width, size.height),
                    style = Stroke(width = 60.0f, cap = StrokeCap.Butt)
                )
                startAngle += sweepAngle
            }
        }
    }

}

fun colorPicker(code: String): Color = when (code) {
    "W" -> Color(0xFFC3B270)
    "U" -> Color(0xFF006DB3)
    "B" -> Color(0xFF16002F)
    "R" -> Color(0xFFAF2321)
    "G" -> Color(0xFF4A8A3D)
    "C" -> Color(0xFF9E9E9E)
    else -> Color.LightGray
}

@Composable
fun LastCommanderImage(viewModel: ViewModel) {
    val commander = viewModel.currentPlayerLatestCommander
    LaunchedEffect(commander.scryfallId, commander.availableFinishesList) {
        if (commander.scryfallId.isNotEmpty()) {
            viewModel.commanderPricing(commander)
        }
    }
    var face by remember(commander.scryfallId) { mutableStateOf(0) }
    var imageURL = viewModel.imageFromScryfall(commander, face)
    val context = LocalContext.current
    if (imageURL.isBlank()) {
        Text("No commander data")

    }
    else
    { //Show front face
        Column() {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageURL)
                    .build(),
                imageLoader = viewModel.imageLoader,
                contentDescription = viewModel.currentPlayerLatestCommander.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .weight(1f)
                    .aspectRatio(488f / 680f)
                    .clip(RoundedCornerShape(12.dp))
            )

            //If dual-faced commander, allow for transforming
            if (commander.imageUrlsCount > 1){
                Button(
                    onClick = {face = (face + 1) % commander.imageUrlsCount},
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally))
                { Text("Transform") }
            }

            Row() {
                viewModel.commanderPriceList.forEach { price->
                    Text("${with(viewModel){price.finish.displayName()}}: ${price.currencyCode} ${price.amount} ")
                }
            }
        }
    }
}

@Composable
fun ImageAndChartCarousel(viewModel: ViewModel){

}
//TODO(
// CREATE PAGER FOR COMMANDER IMAGE AND COLOR SPLIT
// ENSURE EVERYTHING IS RECOMPOSING WHEN UPDATED
// SELECTCOMMANDER BUG
// OTHER UI ADJUSTMENTS - LAZYCOLUMNS ON COMMANDER AND GAMES
// OFFLINE FUNCTIONALITY
// PLAYGROUPS)