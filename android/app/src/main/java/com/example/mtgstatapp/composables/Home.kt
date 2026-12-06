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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mtgstatapp.R
import com.example.mtgstatapp.viewmodel.ViewModel
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import edu.csci4420.commander.proto.Card
import edu.csci4420.commander.proto.CardFinish
import edu.csci4420.commander.proto.ColorIdentity
import edu.csci4420.commander.proto.ManaColor
import edu.csci4420.commander.proto.WinLossRecord
import okhttp3.internal.format
import java.text.NumberFormat
import java.util.Locale

@Composable
fun HomeScreen(viewModel: ViewModel, modifier: Modifier, onSignOut: () -> Unit) {
    LaunchedEffect(viewModel.currentPlayer.playerId) { viewModel.playerStats() }
    val stats = viewModel.currentPlayerWLRecord
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),) {

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(viewModel.currentPlayer.username, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = onSignOut) {
                    Text(if (viewModel.offlineProfile) "Sign in" else "Sign out")
                }
            }

            if (viewModel.offlineProfile) Text(modifier = Modifier.align(Alignment.CenterHorizontally),
                text = "Offline · showing data saved on this device")

            viewModel.profileStatsError?.let { Text(it) }

            WinLossChart(stats)

            Text(modifier = Modifier.align(Alignment.CenterHorizontally),
                text = viewModel.currentPlayerLastTimePlayed?.let {
                if (viewModel.currentPlayerMatchHistory.isEmpty()) it else "Last played · $it"
                } ?: "Loading match history…",
                style = MaterialTheme.typography.titleSmall)

            DashboardCarousel(viewModel)

            if (viewModel.pendingResults.isNotEmpty()) {
                Text("Saved results", style = MaterialTheme.typography.titleMedium)
                viewModel.syncMessage?.let { Text(it) }
                viewModel.pendingResults.forEach { pending ->
                    val room = viewModel.serverMatch.takeIf { it.matchId == pending.matchId }?.roomCode
                    Text(room?.takeIf(String::isNotBlank)?.let { "Room $it" } ?: "Match ${pending.matchId.take(8)}")
                    val error = pending.error
                    if (error == null) {
                        Text("Waiting to sync")
                    } else {
                        Text(error, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { viewModel.discardRejectedResult(pending.matchId) }) {
                            Text("Dismiss rejected result")
                        }
                    }
                }
                if (!viewModel.offlineProfile) {
                    OutlinedButton(onClick = viewModel::syncPendingResults) { Text("Sync results") }
                }
            }
        }
        MatchFloatingDrawer(viewModel, modifier = Modifier.align(Alignment.BottomEnd))
        MatchDialogWindowController(viewModel)
    }
}




//Formats ColorIdentity into MTG color combination terms based on colors in list
private fun ColorIdentity.displayName(): String =
    when (colorsList) {
        // 0 Colors
        emptyList<Any>() -> "Colorless"

        // Mono-Color
        listOf(ManaColor.MANA_COLOR_WHITE) -> "Mono-White"
        listOf(ManaColor.MANA_COLOR_BLUE) -> "Mono-Blue"
        listOf(ManaColor.MANA_COLOR_BLACK) -> "Mono-Black"
        listOf(ManaColor.MANA_COLOR_RED) -> "Mono-Red"
        listOf(ManaColor.MANA_COLOR_GREEN) -> "Mono-Green"

        //2-Color Combinations
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_BLUE) -> "Azorius"
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_BLACK) -> "Orzhov"
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_RED) -> "Boros"
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_GREEN) -> "Selesnya"
        listOf(ManaColor.MANA_COLOR_BLUE, ManaColor.MANA_COLOR_BLACK) -> "Dimir"
        listOf(ManaColor.MANA_COLOR_BLUE, ManaColor.MANA_COLOR_RED) -> "Izzet"
        listOf(ManaColor.MANA_COLOR_BLUE, ManaColor.MANA_COLOR_GREEN) -> "Simic"
        listOf(ManaColor.MANA_COLOR_BLACK, ManaColor.MANA_COLOR_RED) -> "Rakdos"
        listOf(ManaColor.MANA_COLOR_BLACK, ManaColor.MANA_COLOR_GREEN) -> "Golgari"
        listOf(ManaColor.MANA_COLOR_RED, ManaColor.MANA_COLOR_GREEN) -> "Gruul"

        //3-Color Combinations
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_BLUE, ManaColor.MANA_COLOR_BLACK) -> "Esper"
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_BLUE, ManaColor.MANA_COLOR_RED) -> "Jeskai"
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_BLUE, ManaColor.MANA_COLOR_GREEN) -> "Bant"
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_BLACK, ManaColor.MANA_COLOR_RED) -> "Mardu"
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_BLACK, ManaColor.MANA_COLOR_GREEN) -> "Abzan"
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_RED, ManaColor.MANA_COLOR_GREEN) -> "Naya"
        listOf(ManaColor.MANA_COLOR_BLUE, ManaColor.MANA_COLOR_BLACK, ManaColor.MANA_COLOR_RED) -> "Grixis"
        listOf(ManaColor.MANA_COLOR_BLUE, ManaColor.MANA_COLOR_BLACK, ManaColor.MANA_COLOR_GREEN) -> "Sultai"
        listOf(ManaColor.MANA_COLOR_BLUE, ManaColor.MANA_COLOR_RED, ManaColor.MANA_COLOR_GREEN) -> "Temur"
        listOf(ManaColor.MANA_COLOR_BLACK, ManaColor.MANA_COLOR_RED, ManaColor.MANA_COLOR_GREEN) -> "Jund"

        // 4 Color Combinations
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_BLUE, ManaColor.MANA_COLOR_BLACK, ManaColor.MANA_COLOR_RED) -> "Yore-Tiller"
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_BLUE, ManaColor.MANA_COLOR_BLACK, ManaColor.MANA_COLOR_GREEN) -> "Witch-Maw"
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_BLUE, ManaColor.MANA_COLOR_RED, ManaColor.MANA_COLOR_GREEN) -> "Ink-Treader"
        listOf(ManaColor.MANA_COLOR_WHITE, ManaColor.MANA_COLOR_BLACK, ManaColor.MANA_COLOR_RED, ManaColor.MANA_COLOR_GREEN) -> "Dune-Brood"
        listOf(ManaColor.MANA_COLOR_BLUE, ManaColor.MANA_COLOR_BLACK, ManaColor.MANA_COLOR_RED, ManaColor.MANA_COLOR_GREEN) -> "Glint-Eye"

        //All colors
        listOf(
            ManaColor.MANA_COLOR_WHITE,
            ManaColor.MANA_COLOR_BLUE,
            ManaColor.MANA_COLOR_BLACK,
            ManaColor.MANA_COLOR_RED,
            ManaColor.MANA_COLOR_GREEN
        ) -> "WUBRG"

        else -> "Unknown"
    }

private fun ManaColor.swatchColor(): Color = when (this) {
    ManaColor.MANA_COLOR_WHITE -> Color(0xFFD9C98D)
    ManaColor.MANA_COLOR_BLUE -> Color(0xFF006DB3)
    ManaColor.MANA_COLOR_BLACK -> Color(0xFF16002F)
    ManaColor.MANA_COLOR_RED -> Color(0xFFAF2321)
    ManaColor.MANA_COLOR_GREEN -> Color(0xFF4A8A3D)
    else -> Color(0xFF9E9E9E)
}
@Composable
fun ColorFrequencyPieChart(viewModel: ViewModel){

    val playedColor = viewModel.currentPlayerColorSplit.filter { it.gamesPlayed > 0 }
    val totalPlayedColor = playedColor.sumOf{it.gamesPlayed}.toFloat()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        if (totalPlayedColor <= 0)
        {
            Text("No color data found")
        }
        else {
            Text("Colors Played by Frequency", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.padding(12.dp))
            Canvas(modifier = Modifier.size(240.dp)) {
                var startAngle = -90f

                playedColor.forEach { stat ->
                    val sweepAngle = (stat.gamesPlayed / totalPlayedColor) * 360f
                    drawArc(
                        color = when (stat.colorCode) {
                            "W" -> Color(0xFFD9C98D)
                            "U" -> Color(0xFF006DB3)
                            "B" -> Color(0xFF16002F)
                            "R" -> Color(0xFFAF2321)
                            "G" -> Color(0xFF4A8A3D)
                            else -> Color(0xFF9E9E9E)
                        },
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        size = Size(size.width, size.height),
                        style = Stroke(width = 80.0f, cap = StrokeCap.Butt)
                    )
                    startAngle += sweepAngle
                }
            }
            playedColor.forEach { color->
                Row(modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(modifier = Modifier
                            .size(16.dp)
                            .background(
                                color = when (color.colorCode) {
                                    "W" -> Color(0xFFD9C98D)
                                    "U" -> Color(0xFF006DB3)
                                    "B" -> Color(0xFF16002F)
                                    "R" -> Color(0xFFAF2321)
                                    "G" -> Color(0xFF4A8A3D)
                                    else -> Color(0xFF9E9E9E) },
                                shape = RoundedCornerShape(4.dp))
                        )
                        Text(color.colorName)
                    }
                    Text("%.0f%%".format(color.colorSplit))
                }
            }
        }
    }

}
@Composable
private fun WinLossChart(stats: WinLossRecord) {
    val winColor = MaterialTheme.colorScheme.primary
    val lossColor = MaterialTheme.colorScheme.tertiary
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(84.dp)) {
            if (stats.gamesPlayed == 0L) {
                drawCircle(emptyColor)
            } else {
                val wins = (stats.winPercentage * 3.6).toFloat().coerceIn(0f, 360f)
                drawArc(winColor, -90f, wins, useCenter = true)
                drawArc(lossColor, -90f + wins, 360f - wins, useCenter = true)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.End) {
            Text("${stats.wins} wins", color = winColor)
            Text("${stats.losses} losses", color = lossColor)
            val winRate = NumberFormat.getPercentInstance().format(stats.winPercentage / 100)
            Text("${stats.gamesPlayed} games")
            Text("${winRate} win rate")
        }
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
            if (!viewModel.offlineProfile) {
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
            }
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
    val pending = viewModel.pendingResults.firstOrNull { it.matchId == match.matchId }
    val players = match.participantsList
    val winnerId = viewModel.winningPlayerID
    val canSubmit = pending == null && players.any { it.player.playerId == winnerId }
        && players.all { it.hasCommander() }
    var chooseCommander by remember(match.matchId) { mutableStateOf(false) }
    var targetPlayer by remember(match.matchId, winnerId) { mutableStateOf<String?>(null) }
    var selectedCards by remember(match.matchId, winnerId) { mutableStateOf<Map<String, Card>>(emptyMap()) }

    LaunchedEffect(match.matchId) { viewModel.getMatch(match.matchId) }

    Dialog(onDismissRequest = viewModel::onDismiss) {
        Surface(
            Modifier.fillMaxWidth().fillMaxHeight(0.82f),
            shape = RoundedCornerShape(8.dp)
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (isComplete) "Completed match" else "Room ${match.roomCode}")
                    IconButton(viewModel::onDismiss) {
                        Icon(painterResource(R.drawable.rounded_close_24), contentDescription = "Close dialog")
                    }
                }
                viewModel.matchError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (pending != null) Text(pending.error ?: "Result saved on this device. Waiting to sync.")
                if (!isComplete && !viewModel.offlineProfile && pending == null) {
                    OutlinedButton(onClick = { chooseCommander = true }, enabled = !viewModel.isUpdatingMatch) {
                        Text("Choose your commander")
                    }
                }
                players.forEach { participant ->
                    val participantId = participant.player.playerId
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(participant.player.username)
                            Text(participant.commander.name.ifBlank { "Commander pending" })
                            if (isComplete && match.result.winnerPlayerId == participantId) Text("Winner")
                        }
                        if (isHost && !isComplete && pending == null) {
                            Checkbox(
                                checked = winnerId == participantId,
                                onCheckedChange = { viewModel.winningPlayerID = if (it) participantId else "" },
                                enabled = !viewModel.isUpdatingMatch,
                                modifier = Modifier.semantics {
                                    contentDescription = "Mark ${participant.player.username} as winner"
                                }
                            )
                        }
                    }
                }
                if (isHost && !isComplete && pending == null && winnerId.isNotBlank() && !viewModel.offlineProfile) {
                    Text("Optional result cards", style = MaterialTheme.typography.titleSmall)
                    players.forEach { participant ->
                        val id = participant.player.playerId
                        val label = if (id == winnerId) "Most Valuable Card" else "Losing Card · ${participant.player.username}"
                        OutlinedButton(onClick = { targetPlayer = id }, enabled = !viewModel.isUpdatingMatch) {
                            Text(selectedCards[id]?.let { "$label · ${it.name}" } ?: label)
                        }
                    }
                }
                if (!isComplete) {
                    if (!viewModel.offlineProfile) {
                        OutlinedButton(
                            onClick = { viewModel.getMatch(match.matchId) },
                            enabled = !viewModel.isUpdatingMatch
                        ) { Text("Refresh room") }
                    }
                    if (isHost && pending == null) {
                        Button(
                            onClick = {
                                viewModel.submitMatch(match.matchId, winnerId, selectedCards.mapValues { it.value.scryfallId })
                            },
                            enabled = canSubmit && !viewModel.isUpdatingMatch
                        ) { Text(if (viewModel.offlineProfile) "Save result to sync" else "Submit match") }
                    }
                }
            }
        }
    }
    if (chooseCommander) {
        CardPicker(
            viewModel, "Choose your commander", commandersOnly = true,
            onDismiss = { chooseCommander = false },
            onSelected = {
                chooseCommander = false
                viewModel.selectCommander(match.matchId, it.scryfallId)
            }
        )
    }
    targetPlayer?.let { id ->
        val title = if (id == winnerId) "Most Valuable Card" else "Losing Card"
        CardPicker(
            viewModel, title, commandersOnly = false,
            onDismiss = { targetPlayer = null },
            onSelected = {
                selectedCards = selectedCards + (id to it)
                targetPlayer = null
            },
            onClear = if (id in selectedCards) {
                {
                    selectedCards = selectedCards - id
                    targetPlayer = null
                }
            } else null
        )
    }
}

@Composable
fun LastCommanderImage(viewModel: ViewModel) {
    val commander = viewModel.currentPlayerLatestCommander
    if (commander.scryfallId.isBlank()) return

    LaunchedEffect(commander.scryfallId, commander.availableFinishesList, viewModel.offlineProfile) {
        viewModel.commanderPricing(commander)
    }
    var face by remember(commander.scryfallId) { mutableStateOf(0) }
    val imageUrl = viewModel.imageFromScryfall(commander, face)
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText("Last commander · ${commander.name}",
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Visible,
            autoSize = TextAutoSize.StepBased(
                minFontSize = 10.sp,
                maxFontSize = 24.sp,
            ))
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(imageUrl).build(),
                imageLoader = viewModel.imageLoader,
                contentDescription = commander.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .width(200.dp)
                    .aspectRatio(488f/680f)
                    .clip(RoundedCornerShape(8.dp))
            )
            if (commander.imageUrlsCount > 1) {
                OutlinedButton(onClick = { face = (face + 1) % commander.imageUrlsCount }) { Text("Show other face") }
            }
        }
        Text("Scryfall daily reference prices", style = MaterialTheme.typography.titleSmall)
        val finishes = commander.availableFinishesList.filter {
            it != CardFinish.CARD_FINISH_UNSPECIFIED && it != CardFinish.UNRECOGNIZED
        }
        when {
            viewModel.isLoadingCommanderPrices -> Text("Loading prices…")
            finishes.isEmpty() -> Text("Price unavailable")
            else -> finishes.forEach { finish ->
                val price = viewModel.commanderPriceList.firstOrNull { it.finish == finish }
                val name = with(viewModel) { finish.displayName() }
                Text(if (price == null) "$name · Price unavailable" else
                    "$name · ${price.currencyCode} ${price.amount} · Retrieved ${viewModel.formatPriceTime(price.retrievedAtUnixSeconds)}")
            }
        }
    }
}
@Composable
fun ColorIdentityRecordDisplay(viewModel: ViewModel){
    if (viewModel.currentPlayerColorIdentityRecord.isNotEmpty()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Record by color identity",
                style = MaterialTheme.typography.titleMedium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
            ) {
                Text(
                    text = "Most played color identity · ",
                    style = MaterialTheme.typography.titleSmall
                )
                val colors = viewModel.currentPlayerMostPlayerColorIdentity?.colorsList
                if (colors?.isEmpty() == true) {
                    Box(
                        Modifier.size(16.dp).background(
                            Color(0xFF9E9E9E),
                            RoundedCornerShape(4.dp)
                        )
                    )
                } else {
                    colors?.forEach { color ->
                        Box(
                            Modifier.size(16.dp).background(
                                color.swatchColor(),
                                RoundedCornerShape(4.dp)
                            )
                        )
                    }
                }
                viewModel.currentPlayerMostPlayerColorIdentity?.let {
                    Text(
                        text = it.displayName(),
                        style = MaterialTheme.typography.titleSmall
                    )
                }


            }

            viewModel.currentPlayerColorIdentityRecord.forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val colors = entry.colorIdentity.colorsList
                        if (colors.isEmpty()) {
                            Box(
                                Modifier.size(16.dp).background(
                                    Color(0xFF9E9E9E),
                                    RoundedCornerShape(4.dp)
                                )
                            )
                        } else {
                            colors.forEach { color ->
                                Box(
                                    Modifier.size(16.dp).background(
                                        color.swatchColor(),
                                        RoundedCornerShape(4.dp)
                                    )
                                )
                            }
                        }
                        Text(entry.colorIdentity.displayName())
                    }
                    Text(" ${entry.record.wins} W · ${entry.record.losses} L")
                }
            }
        }
    }
}

@Composable
fun DashboardCarousel(viewModel: ViewModel){
    val pages = buildList<@Composable () -> Unit> {
        add {LastCommanderImage(viewModel)}
        add {ColorFrequencyPieChart(viewModel)}
        add {ColorIdentityRecordDisplay(viewModel)}
    }

    val pagerState = rememberPagerState(pageCount = {pages.size})

    Column(modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            pageSpacing = 16.dp,
        ) { pageIndex ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    pages[pageIndex]()
                }
            }
            
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically)
        {
            repeat(pages.size) { index ->
                val isSelected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .size(if (isSelected) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f))
                )
            }
        }
    }
}
