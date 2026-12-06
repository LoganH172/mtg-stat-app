package com.example.mtgstatapp.viewmodel

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.mtgstatapp.BuildConfig
import com.example.mtgstatapp.client.ClientService
import com.example.mtgstatapp.client.ScryfallHeader
import com.example.mtgstatapp.local.CardSnapshot
import com.example.mtgstatapp.local.HistorySnapshot
import com.example.mtgstatapp.local.LocalCache
import com.example.mtgstatapp.local.PendingResult
import com.example.mtgstatapp.local.ProfileSnapshot
import com.example.mtgstatapp.local.buildResultSubmission
import com.example.mtgstatapp.local.toEntity
import com.example.mtgstatapp.local.toProto
import edu.csci4420.commander.proto.Card
import edu.csci4420.commander.proto.CardFinish
import edu.csci4420.commander.proto.CardPrice
import edu.csci4420.commander.proto.ColorIdentity
import edu.csci4420.commander.proto.ColorIdentityRecord
import edu.csci4420.commander.proto.GetProfileStatsReply
import edu.csci4420.commander.proto.LeaderboardEntry
import edu.csci4420.commander.proto.ListLeaderboardReply
import edu.csci4420.commander.proto.ManaColor
import edu.csci4420.commander.proto.Match
import edu.csci4420.commander.proto.PlayerProfile
import edu.csci4420.commander.proto.SubmitMatchResultRequest
import edu.csci4420.commander.proto.WinLossRecord
import edu.csci4420.commander.proto.cardOrNull
import edu.csci4420.commander.proto.mostPlayedColorIdentityOrNull
import io.grpc.Status
import io.grpc.StatusException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlin.time.toJavaInstant

class ViewModel(application: Application): AndroidViewModel(application) {
    /*CLIENT INSTANCE*/
    private val client = ClientService(
        application, BuildConfig.COMMANDER_SERVER_HOST, 50051, BuildConfig.COMMANDER_SERVER_TLS
    )

    /*COIL3 CLIENT INSTANCE */
    private val coil = ScryfallHeader(application)

    /*IMAGE LOADER INSTANCE*/
    val imageLoader = coil.ScryfallImageHeader()

    /*LOCAL CACHE INSTANCE*/
    private val cache = LocalCache.getInstance(application).cacheDAO()

    private val localProfile = application.getSharedPreferences("local_profile", Context.MODE_PRIVATE)
    var hasSavedProfile by mutableStateOf(localProfile.contains("player_id"))
        private set
    var offlineProfile by mutableStateOf(false)
        private set
    var pendingResults by mutableStateOf<List<PendingResult>>(emptyList())
        private set
    var syncMessage by mutableStateOf<String?>(null)
        private set
    var profileStatsError by mutableStateOf<String?>(null)
        private set
    private var syncJob: Job? = null
    private var statsJob: Job? = null

    /*LOCAL DATA STORAGE*/
    var username by mutableStateOf("")
    var password by mutableStateOf("")


    /*GRPC DATA STORAGE*/
    var currentPlayer by mutableStateOf(PlayerProfile.getDefaultInstance())
    //Breaks the GetProfileStatsReply into its parts for easier parsing
    var currentPlayerWLRecord by mutableStateOf(WinLossRecord.getDefaultInstance())
    var currentPlayerColorIdentityRecord by mutableStateOf<List<ColorIdentityRecord>>(emptyList())
    var currentPlayerMostPlayerColorIdentity: ColorIdentity? by mutableStateOf(ColorIdentity.getDefaultInstance())
    //Each page of the leaderboard is comprised of a list of leaderboard entries
    var leaderboardPage by mutableStateOf<List<LeaderboardEntry>>(emptyList())
        private set
    //State monitoring of leaderboard
    var isLoadingLeaderboard by mutableStateOf(false)
        private set
    var leaderboardError by mutableStateOf<String?>(null)
        private set
    //Job to build leaderboard
    private var leaderboardJob: Job? = null
    private var nextLeaderboardToken by mutableStateOf("")
    val hasMoreLeaderboard: Boolean get() = nextLeaderboardToken.isNotEmpty()
    //Saves the response from client as list of matches for the player
    var currentPlayerMatchHistory by mutableStateOf<List<Match>>(emptyList())
        private set
    //State variables to monitor state of match history
    var isLoadingMatchHistory by mutableStateOf(false)
        private set
    var matchHistoryError by mutableStateOf<String?>(null)
        private set
    private var nextMatchHistoryToken by mutableStateOf("")
    val hasMoreMatchHistory: Boolean
        get() = nextMatchHistoryToken.isNotEmpty()
    //Job for match history
    private var matchHistoryJob: Job? = null
    //Job for commander details when getting card information
    private var commanderDetailsJob: Job? = null
    //Pricing information jon
    private var commanderPriceJob: Job? = null
    //Request ID for creating a match, can store to ensure that game is created even when offline
    var storedRequestID by mutableStateOf("")
    //The match that is either created, set to be joined or submitted as
    var serverMatch by mutableStateOf(Match.getDefaultInstance())
    //Each player requires a singular card as a commander per match
    var commanderID by mutableStateOf("")
    //Room code generated by server for joining a match
    var roomCodeTextField by mutableStateOf("")
    //Job for searching
    private var cardSearchJob: Job? = null
    private val _cardSearchReturn = MutableStateFlow<List<Card>>(emptyList())
    //Flow of cards from server
    val cardSearchReturn: StateFlow<List<Card>> = _cardSearchReturn.asStateFlow()
    //Card searching parameters
    var cardSearchQuery by mutableStateOf("")
    //Stored state variables of time played, last commander, all commanders
    var currentPlayerLatestCommander by mutableStateOf(Card.getDefaultInstance())
    var currentPlayerLastTimePlayed : String? by mutableStateOf(null)
    var currentPlayerCommanderList : List<Card> by mutableStateOf(emptyList())
    //Pricing for current commander
    var commanderPriceList by mutableStateOf<List<CardPrice>>(emptyList())
        private set
    var isLoadingCommanderPrices by mutableStateOf(false)
        private set
    //Color split for player
    var currentPlayerColorSplit by mutableStateOf<List<ColorStats>>(emptyList())


    /*UI CONTROL*/
    var expandDrawer by mutableStateOf(false)
    var showDialog by mutableStateOf(false)
    var creatingMatch by mutableStateOf(false)
    var joiningMatch by mutableStateOf(false)
    var showingMatchRoom by mutableStateOf(false)
    var isUpdatingMatch by mutableStateOf(false)
        private set
    var matchError by mutableStateOf<String?>(null)
        private set
    var passwordVisible by mutableStateOf(false)
    var isRegistering by mutableStateOf(false)
        private set
    var isAuthenticating by mutableStateOf(false)
        private set
    var authError by mutableStateOf<String?>(null)
        private set
    var winningPlayerID by mutableStateOf("")





    /*CLIENT FUNCTIONS*/
    //Unused but a part of the greeter function, which demonstrated gRPC
    fun greet(name: String) {
        viewModelScope.launch {
            try {
                val reply = client.sayHello(name)
                Log.d("CommanderGRPC", "Server response: $reply")
            } catch (e: StatusException) {
                Log.e("CommanderGRPC", "RPC failed: ${e.status}", e)
            }
        }
    }

    //Authentication mode state
    fun switchAuthMode() {
        isRegistering = !isRegistering
        authError = null
    }

    //Ensure server calls are authenticated before moving to main information
    fun authenticate(onAuthenticated: () -> Unit) {
        if (isAuthenticating || username.isBlank() || password.isBlank()) return
        isAuthenticating = true
        authError = null

        viewModelScope.launch {
            try {
                //Register or login
                val reply = if (isRegistering) {
                    client.registerNewPlayer(username, password)
                } else {
                    client.loginExistingPlayer(username, password)
                }
                //Error on session token or if the playerID is not intialized
                if (reply.sessionToken.isBlank() || reply.player.playerId.isBlank()) {
                    authError = "The server did not start a session. Try signing in again."
                    return@launch
                }

                //Set the active player to the authenticated player
                setActivePlayer(reply.player)
                //State variables and clear UI passing variables
                offlineProfile = false
                username = ""
                password = ""
                //Cache player information and snapshot of profile
                cacheSafely {
                    cache.cachePlayerInformation(reply.player.toEntity())
                    cache.ensureSnapshot(ProfileSnapshot(reply.player.playerId))
                    restoreCachedData(reply.player.playerId)
                    localProfile.edit().putString("player_id", reply.player.playerId).apply()
                    hasSavedProfile = true
                }
                onAuthenticated()
                //Sync any pending cache results
                syncPendingResults()
            }
            //Error catching if authenticating fails
            catch (e: StatusException) {
                val message = if (isRegistering) "Registration failed" else "Login failed"
                authError = e.status.description ?: "$message. Please try again."
                Log.e("CommanderGRPC", "$message: ${e.status}", e)
            } finally {
                isAuthenticating = false
            }
        }
    }

    //Offline mode profile
    fun openSavedProfile(onOpened: () -> Unit) {
        if (isAuthenticating) return
        val playerId = localProfile.getString("player_id", null) ?: return
        isAuthenticating = true
        authError = null
        viewModelScope.launch {
            try {
                val player = cache.getPlayer(playerId)
                if (player == null) {
                    authError = "No saved profile is available on this device."
                    return@launch
                }
                client.logout()
                setActivePlayer(player.toProto())
                offlineProfile = true
                password = ""
                restoreCachedData(playerId)
                onOpened()
            } catch (e: SQLiteException) {
                authError = "Could not open the saved profile."
                Log.w("CommanderGRPC", "Could not read offline profile", e)
            } finally {
                isAuthenticating = false
            }
        }
    }

    private suspend fun restoreCachedData(playerId: String) {
        val snapshot = cache.getSnapshot(playerId)
        snapshot?.stats?.let { applyProfileStats(GetProfileStatsReply.parseFrom(it)) }
        snapshot?.activeRoom?.let { serverMatch = Match.parseFrom(it) }
        snapshot?.leaderboard?.let { leaderboardPage = ListLeaderboardReply.parseFrom(it).entriesList }
        applyHistory(cache.getHistory(playerId).map { Match.parseFrom(it.match) }, playerId)
        pendingResults = cache.pendingResults(playerId)
    }

    //Cache in try or catch
    private suspend fun cacheSafely(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: SQLiteException) {
            Log.w("CommanderGRPC", "Could not update local cache", e)
        }
    }

    //Call the client for the player's stats, and other stats parsed from call in separate function
    fun playerStats() {
        val playerId = currentPlayer.playerId
        if (playerId.isBlank() || offlineProfile) return
        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            try {
                val stats = client.getProfileStats()
                if (!isActive || currentPlayer.playerId != stats.player.playerId) return@launch
                //Apply all profile stats to profile and state variables
                applyProfileStats(stats)
                profileStatsError = null
                cacheSafely { cache.saveStats(playerId, stats.toByteArray()) }
            } catch (e: StatusException) {
                profileStatsError = "Stats could not refresh. Showing last saved values."
                Log.w("CommanderGRPC", "Could not refresh player stats: ${e.status.code}")
            }
        }
        refreshMatchHistory()
    }

    //Sets all stats from the reply into state variables
    private fun applyProfileStats(stats: GetProfileStatsReply) {
        currentPlayerWLRecord = stats.overall
        currentPlayerColorIdentityRecord = stats.recordsByColorIdentityList.sortedBy{ entry->
            /*Fold accumulates the count into a single number. Foreach color it will shift and add the associated
            * integer value representative of the enum. For example if the count is 2, and the colors are WU it will first be
            * 0 * 10 + 1 = 1, then 1 * 10 + 2 = 12. This gives a  unique number for each color identity.*/
            entry.colorIdentity.colorsList.fold(0) { acc, color -> acc * 10 + color.number }

        }
        currentPlayerMostPlayerColorIdentity = stats.mostPlayedColorIdentityOrNull
        playerColorSplit(currentPlayerColorIdentityRecord, currentPlayerWLRecord.gamesPlayed)
    }

    fun refreshLeaderboard() = loadLeaderboard("")

    fun loadMoreLeaderboard() {
        if (hasMoreLeaderboard && !isLoadingLeaderboard) loadLeaderboard(nextLeaderboardToken)
    }

    private fun loadLeaderboard(pageToken: String) {
        val playerId = currentPlayer.playerId
        if (playerId.isEmpty() || offlineProfile) return
        leaderboardJob?.cancel()
        isLoadingLeaderboard = true
        leaderboardError = null
        leaderboardJob = viewModelScope.launch {
            try {
                val reply = client.leaderboardList(20, pageToken)
                if (!isActive || currentPlayer.playerId != playerId) return@launch
                leaderboardPage = if (pageToken.isEmpty()) reply.entriesList else
                    (leaderboardPage + reply.entriesList).distinctBy { it.player.playerId }
                nextLeaderboardToken = reply.nextPageToken
                val snapshot = ListLeaderboardReply.newBuilder().addAllEntries(leaderboardPage).build()
                cacheSafely { cache.saveLeaderboard(playerId, snapshot.toByteArray()) }
            } catch (e: StatusException) {
                leaderboardError = "Leaderboard could not refresh. Showing saved standings, if available."
            } finally {
                if (isActive) isLoadingLeaderboard = false
            }
        }
    }


    fun searchCards(query: String, commandersOnly: Boolean) = client.cardSearch(query, commandersOnly, 10)

    suspend fun findCardName(printingId: String): String? = getCardDetails(printingId)?.name

    //Calls client to get card information from Scryfall
    private suspend fun getCardDetails(printingId: String): Card? {
        if (printingId.isBlank()) return null
        var saved: Card? = null
        cacheSafely { saved = cache.getCard(printingId)?.let { Card.parseFrom(it.card) } }
        saved?.let { return it }
        if (offlineProfile) return null
        return try {
            client.cardGet(printingId).cardOrNull?.also { card ->
                cacheSafely { cache.saveCard(CardSnapshot(printingId, card.toByteArray())) }
            }
        } catch (e: StatusException) {
            null
        }
    }

    //Creates match on server with button press
    fun createMatch() {
        updateMatch("Could not create the match") {
            if (storedRequestID.isEmpty()) {
                storedRequestID = UUID.randomUUID().toString()
            }
            val match = client.matchCreation(storedRequestID)
            storedRequestID = ""
            match
        }
    }

    //Joins match based on room code
    fun joinMatch(roomCode : String) {
        updateMatch("Could not join the match") {
            val match = client.matchJoin(roomCode.trim())
            if (joiningMatch) {
                joiningMatch = false
                showingMatchRoom = true
            }
            match
        }
    }

    //Gets match from server
    fun getMatch(matchID: String) {
        if (offlineProfile || matchID.isBlank()) return
        updateMatch("Could not refresh the match") { client.matchGet(matchID) }
    }

    //Select commander from client
    fun selectCommander(matchID: String, commanderID: String) {
        updateMatch("Could not select a commander") { client.matchCommanderSelect(matchID, commanderID) }
    }

    //Submits matches to client and caches in a queue to then dequeue when synced
    fun submitMatch(matchID: String, winningPlayerID: String, cards: Map<String, String> = emptyMap()) {
        val playerId = currentPlayer.playerId
        if (isUpdatingMatch || serverMatch.matchId != matchID) return
        val request = buildResultSubmission(serverMatch, playerId, winningPlayerID, cards) ?: return
        isUpdatingMatch = true
        matchError = null
        viewModelScope.launch {
            try {
                cache.enqueueResult(
                    PendingResult(playerId, matchID, System.currentTimeMillis(), request.toByteArray())
                )
                if (currentPlayer.playerId != playerId) return@launch
                pendingResults = cache.pendingResults(playerId)
                syncMessage = if (offlineProfile) "Result saved on this device. Sign in to sync." else null
                syncPendingResults()
            } catch (e: SQLiteException) {
                matchError = "Could not save the result on this device."
                Log.w("CommanderGRPC", "Could not queue match result", e)
            } finally {
                isUpdatingMatch = false
            }
        }
    }

    //Syncs cached results when online
    fun syncPendingResults() {
        if (syncJob?.isActive == true || offlineProfile || client.sessionToken.isNullOrBlank()) return
        val playerId = currentPlayer.playerId
        syncJob = viewModelScope.launch {
            try {
                while (isActive && currentPlayer.playerId == playerId && !client.sessionToken.isNullOrBlank()) {
                    val ready = cache.pendingResults(playerId).filter { it.error == null }
                    if (ready.isEmpty()) return@launch
                    for (pending in ready) {
                        try {
                            val result = client.matchSubmit(SubmitMatchResultRequest.parseFrom(pending.request))
                            if (!isActive || currentPlayer.playerId != playerId) return@launch
                            if (serverMatch.matchId == result.matchId) {
                                serverMatch = result
                                cache.saveRoom(playerId, result.toByteArray())
                            }
                            cache.saveHistory(listOf(result.toHistorySnapshot(playerId)))
                            val savedHistory = cache.getHistory(playerId).map { Match.parseFrom(it.match) }
                            if (!isActive || currentPlayer.playerId != playerId) return@launch
                            applyHistory(savedHistory, playerId)
                            cache.removeResult(playerId, pending.matchId)
                            pendingResults = cache.pendingResults(playerId)
                            syncMessage = null
                            playerStats()
                        } catch (e: StatusException) {
                            when (e.status.code) {
                                Status.Code.UNAUTHENTICATED -> {
                                    syncMessage = "Session expired. Sign in again to sync your saved result."
                                    client.logout()
                                    return@launch
                                }
                                Status.Code.INVALID_ARGUMENT, Status.Code.PERMISSION_DENIED, Status.Code.NOT_FOUND,
                                Status.Code.FAILED_PRECONDITION, Status.Code.ALREADY_EXISTS -> {
                                    val error = e.status.description ?: "The server rejected the saved result."
                                    cache.setResultError(playerId, pending.matchId, error)
                                    pendingResults = cache.pendingResults(playerId)
                                }
                                else -> syncMessage = "Result saved on this device. Retrying when the server is reachable."
                            }
                        }
                    }
                    if (pendingResults.none { it.error == null }) return@launch
                    delay(8000)
                }
            } catch (e: SQLiteException) {
                syncMessage = "Could not read or update saved results. Use Sync results to retry."
                Log.w("CommanderGRPC", "Result sync failed", e)
            }
        }
    }

    //Removes rejected result from cache to ensure data is as fresh as possible
    fun discardRejectedResult(matchId: String) {
        val playerId = currentPlayer.playerId
        if (pendingResults.none { it.matchId == matchId && it.error != null }) return
        viewModelScope.launch {
            cacheSafely {
                cache.removeResult(playerId, matchId)
                if (currentPlayer.playerId == playerId) pendingResults = cache.pendingResults(playerId)
            }
        }
    }

    //Extension function to build a "snapshot" of the match history, to allow for caching minimal data.
    private fun Match.toHistorySnapshot(playerId: String) =
        HistorySnapshot(playerId, matchId, result.recordedAtUnixSeconds, toByteArray())

    private fun updateMatch(errorMessage: String, request: suspend () -> Match) {
        if (isUpdatingMatch || offlineProfile) return
        val playerId = currentPlayer.playerId
        isUpdatingMatch = true
        matchError = null
        viewModelScope.launch {
            try {
                val previous = serverMatch
                val match = request()
                if (!isActive || currentPlayer.playerId != playerId) return@launch
                if (serverMatch.matchId == match.matchId && serverMatch.hasResult() && !match.hasResult()) return@launch
                serverMatch = match
                cacheSafely { cache.saveRoom(playerId, match.toByteArray()) }
                if (match.hasResult() && (match.matchId != previous.matchId || !previous.hasResult())) {
                    playerStats()
                }
            } catch (e: StatusException) {
                matchError = e.status.description ?: errorMessage
                Log.e("CommanderGRPC", errorMessage, e)
            } finally {
                isUpdatingMatch = false
            }
        }
    }

    fun refreshMatchHistory() {
        loadMatchHistory("")
    }

    fun loadMoreMatchHistory() {
        if (hasMoreMatchHistory && !isLoadingMatchHistory) {
            loadMatchHistory(nextMatchHistoryToken)
        }
    }

    private fun loadMatchHistory(pageToken: String) {
        val playerId = currentPlayer.playerId
        if (playerId.isEmpty() || offlineProfile) return
        matchHistoryJob?.cancel()
        isLoadingMatchHistory = true
        matchHistoryError = null
        matchHistoryJob = viewModelScope.launch {
            try {
                val reply = client.matchHistory(0, pageToken)
                if (!isActive || currentPlayer.playerId != playerId) return@launch
                val merged = (reply.matchesList + currentPlayerMatchHistory)
                    .distinctBy { it.matchId }
                    .sortedWith(compareByDescending<Match> { it.result.recordedAtUnixSeconds }.thenByDescending { it.matchId })
                applyHistory(merged, playerId)
                nextMatchHistoryToken = reply.nextPageToken
                cacheSafely { cache.saveHistory(reply.matchesList.map { it.toHistorySnapshot(playerId) }) }
            } catch (e: StatusException) {
                if (isActive) matchHistoryError = "History could not refresh. Showing saved matches, if available."
                Log.e("CommanderGRPC", "Retrieving match history failed: ${e.status}", e)
            } finally {
                if (isActive) isLoadingMatchHistory = false
            }
        }
    }

    //Similar to applyStats and associates match history to state variables
    private fun applyHistory(matches: List<Match>, playerId: String) {
        currentPlayerMatchHistory = matches
        currentPlayerLastTimePlayed = matches.firstOrNull()?.let(::formatMatchTime) ?: "No matches yet"
        updateHistoryCommanders(playerId)
    }

    fun cardSearch(query: String, isCommander : Boolean, limit : Int = 10){

        //Uses jobs to allow for cancelling of request when new information is passed.
        //This ensures that neither local server or Scryfall is receiving too many requests.
        cardSearchJob?.cancel()
        _cardSearchReturn.value = emptyList()
        if (query.isBlank()) return

        cardSearchJob = viewModelScope.launch {
            try {
                //Collect as Flow and map each card to the StateFlow/List of Cards
                client.cardSearch(query, isCommander, limit).collect { card ->
                    _cardSearchReturn.update {currentList -> currentList + card}
                }
            }
            catch (e: StatusException){
                Log.e("CommanderGRPC", "Error searching for cards: ${e.status}", e)
            }
        }
    }

    //Passes client logout to viewModel for ease of use.
    fun logout(){
        client.logout()
        localProfile.edit().remove("player_id").apply()
        hasSavedProfile = false
        offlineProfile = false
        setActivePlayer(PlayerProfile.getDefaultInstance())
    }

    //Clears everything if player doesn't match and resets the player
    private fun setActivePlayer(player: PlayerProfile) {
        if (currentPlayer.playerId != player.playerId) {
            syncJob?.cancel()
            statsJob?.cancel()
            leaderboardJob?.cancel()
            leaderboardPage = emptyList()
            nextLeaderboardToken = ""
            leaderboardError = null
            isLoadingLeaderboard = false
            profileStatsError = null
            pendingResults = emptyList()
            syncMessage = null
            serverMatch = Match.getDefaultInstance()
            storedRequestID = ""
            currentPlayerWLRecord = WinLossRecord.getDefaultInstance()
            currentPlayerColorIdentityRecord = emptyList()
            currentPlayerMostPlayerColorIdentity = null
            onDismiss()
            matchHistoryJob?.cancel()
            commanderDetailsJob?.cancel()
            commanderPriceJob?.cancel()
            currentPlayerMatchHistory = emptyList()
            nextMatchHistoryToken = ""
            isLoadingMatchHistory = false
            matchHistoryError = null
            currentPlayerLastTimePlayed = null
            currentPlayerLatestCommander = Card.getDefaultInstance()
            currentPlayerCommanderList = emptyList()
            commanderPriceList = emptyList()
            currentPlayerColorSplit = emptyList()
        }
        currentPlayer = player
    }

    /*HELPER FUNCTIONS*/
    fun playerColorSplit(colorIdentityRecord: List<ColorIdentityRecord>, totalGames : Long)
    {
        //Look-up map that intializes colors to 0 games, will update with loops
        val gamesByColor = mutableMapOf(
            "W" to 0L, "U" to 0L, "B" to 0L, "R" to 0L, "G" to 0L, "C" to 0L
        )

        //Mapping loop
        colorIdentityRecord.forEach { colorIDRecord->
            val games = colorIDRecord.record.gamesPlayed
            val colors = colorIDRecord.colorIdentity.colorsList

            //Since colorless leaves list empty, map to C
            if (colors.isEmpty()) {
                gamesByColor["C"] = (gamesByColor["C"] ?: 0L) + games
            }
            //Otherwise map each ManaColor to the associated key, for each color present in the color identity
            else {
                colors.forEach { manaColor ->
                    val key = when (manaColor) {
                        ManaColor.MANA_COLOR_WHITE -> "W"
                        ManaColor.MANA_COLOR_BLUE -> "U"
                        ManaColor.MANA_COLOR_BLACK -> "B"
                        ManaColor.MANA_COLOR_RED -> "R"
                        ManaColor.MANA_COLOR_GREEN -> "G"
                        else -> null
                    }
                    //As long as the key is found, map to associated key and increase the game amounts
                    if (key != null) {
                        gamesByColor[key] = (gamesByColor[key] ?: 0L) + games
                    }
                }
            }
        }
        //Visual display order and mapping key to full normalized color name
        val displayOrder = listOf(
            "W" to "White",
            "U" to "Blue",
            "B" to "Black",
            "R" to "Red",
            "G" to "Green",
            "C" to "Colorless"
        )

        //Map each code, name  pair to a ColorStats object and use math to get the split of how
        // often that color appears across games and identities
        currentPlayerColorSplit = displayOrder.map { (code, name) ->
            val totalGamesForColor = gamesByColor[code] ?: 0L
            val colorPercentage = if (totalGames > 0L) (totalGamesForColor.toFloat() / totalGames.toFloat()) * 100f else 0f
            ColorStats(
                colorCode = code,
                colorName = name,
                gamesPlayed = totalGamesForColor,
                colorSplit = colorPercentage
            )
        }
    }
    //Runs on dismissing dialogs, to reset any variables used.
    fun onDismiss(){
        showDialog = false
        winningPlayerID = ""
        matchError = null
        creatingMatch = false
        joiningMatch = false
        showingMatchRoom = false
    }

    private fun updateHistoryCommanders(playerId: String) {
        commanderDetailsJob?.cancel()
        val cachedDetails = currentPlayerCommanderList
            .filter { it.imageUrlsCount > 0 || it.availableFinishesCount > 0 }
            .associateBy { it.scryfallId }
        val commanders = currentPlayerMatchHistory
            .mapNotNull { match ->
                match.participantsList.firstOrNull { it.player.playerId == playerId }?.commander
            }
            .filter { it.scryfallId.isNotEmpty() }
            .distinctBy { it.scryfallId }
        val latest = commanders.firstOrNull()
        currentPlayerLatestCommander = cachedDetails[latest?.scryfallId] ?: latest ?: Card.getDefaultInstance()
        currentPlayerCommanderList = commanders.map { cachedDetails[it.scryfallId] ?: it }
            .sortedBy { it.name.lowercase() }

        commanderDetailsJob = viewModelScope.launch {
            for (commander in commanders) {
                val printingId = commander.scryfallId
                if (printingId in cachedDetails) continue
                val details = getCardDetails(printingId) ?: continue
                if (!isActive || currentPlayer.playerId != playerId) return@launch
                currentPlayerCommanderList = currentPlayerCommanderList.map {
                    if (it.scryfallId == printingId) details else it
                }
                if (currentPlayerLatestCommander.scryfallId == printingId) {
                    currentPlayerLatestCommander = details
                }
            }
        }
    }

    //Returns data class object with associated commander stats per commander
    fun commanderWinLoss(commander: Card) : CommanderStats{
        var commanderWins = 0
        var commanderLosses = 0

        currentPlayerMatchHistory.forEach { match ->
            //Skips unsubmitted matches
            if (!match.hasResult())
                return@forEach

            //Since we are only looking from the perspective of the current player, we should skip all other players
            val currentMatchParticipant = match.participantsList.find {
                it.player.playerId == currentPlayer.playerId } ?: return@forEach


            //Match up called commander to passed commander
            if (currentMatchParticipant.commander.scryfallId == commander.scryfallId)
            {
                //If current player is winner increase wins otherwise losses
                if (currentMatchParticipant.player.playerId == match.result.winnerPlayerId)
                    commanderWins++
                else
                    commanderLosses++
            }
        }
        //Games played and winrate calculation
        var commanderGamesPlayed = commanderWins + commanderLosses
        var commanderWinrate = if (commanderGamesPlayed == 0 ) 0.0f else commanderWins.toFloat()/commanderGamesPlayed.toFloat() * 100

        return CommanderStats(
            wins = commanderWins,
            losses = commanderLosses,
            winrate = commanderWinrate,
            gamesPlayed = commanderGamesPlayed
        )

    }

    //Cancels old job, starts new job and retrieves data for the passed commander from the client
    fun commanderPricing(commander: Card) {
        commanderPriceJob?.cancel()
        commanderPriceList = emptyList()
        isLoadingCommanderPrices = false
        if (offlineProfile) return
        isLoadingCommanderPrices = true
        commanderPriceJob = viewModelScope.launch {
            try {
                commanderPriceList = commander.availableFinishesList
                    .filter { it != CardFinish.CARD_FINISH_UNSPECIFIED && it != CardFinish.UNRECOGNIZED }
                    .mapNotNull { finish ->
                        try {
                            val reply = client.cardGet(commander.scryfallId, finish)
                            if (reply.hasPrice()) reply.price else null
                        } catch (e: StatusException) {
                            null
                        }
                    }
            } finally {
                if (isActive) isLoadingCommanderPrices = false
            }
        }
    }

    //Format match time and retrieval time of price to be in a consistent display
    fun formatPriceTime(seconds: Long): String = seconds.timeFormatter(FormatStyle.MEDIUM, FormatStyle.SHORT)

    fun formatMatchTime(match: Match): String = match.result.recordedAtUnixSeconds.timeFormatter()

    //Time formatting to display last played game from timestamp.
    @OptIn(ExperimentalTime::class)
    fun Long.timeFormatter(
        dateStyle : FormatStyle = FormatStyle.LONG,
        timeStyle : FormatStyle = FormatStyle.MEDIUM) : String {
        val time = Instant.fromEpochSeconds(this)
        val timeAtTimeZone= time.toJavaInstant().atZone(ZoneId.systemDefault())
        val formatter = DateTimeFormatter.ofLocalizedDateTime(dateStyle, timeStyle)

        return timeAtTimeZone.format(formatter)
    }


    /*Proto definition saves image URLs, so this is a helper function to streamline calling with Coil
     and to ensure headers are in place. face defaults to front face, but can be overridden to show back
     Can expand to have offline functionality*/
    fun imageFromScryfall(card: Card, face: Int = 0 ) : String{
        if (card.imageUrlsCount == 0)
            return ""
        else
            return card.getImageUrls(face)

    }

    //Card Finishes display names from enum
    fun CardFinish.displayName() : String{
        when(this){
            CardFinish.CARD_FINISH_UNSPECIFIED -> return "Unspecified"
            CardFinish.CARD_FINISH_NONFOIL -> return "Nonfoil"
            CardFinish.CARD_FINISH_FOIL -> return "Foil"
            CardFinish.CARD_FINISH_ETCHED -> return "Etched Foil"
            CardFinish.UNRECOGNIZED -> return "Card finish not found"
        }
    }

    override fun onCleared() {
        super.onCleared()
        client.close()
    }
}
