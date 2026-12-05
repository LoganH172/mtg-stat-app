package com.example.mtgstatapp.composables

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.example.mtgstatapp.R
import com.example.mtgstatapp.viewmodel.ViewModel
import edu.csci4420.commander.proto.Card
import edu.csci4420.commander.proto.PlayerProfile
import kotlin.collections.forEach

/*Currently placeholder text, but will show game data sourced from database in LazyList with Card composables
* for each game. Data to include would be players, their associated commanders and who won. Playgroups should be
* implemented to allow for filtering by playgroup.*/
@Composable
fun MyCommanderScreen(viewModel : ViewModel){
    Column(
        modifier = Modifier
            .background(Color(0xFF1C4DA4))
            .fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally)
    {
        CommanderCard(viewModel)
    }
}


//Commander card, similar to game card but takes in commander data and shows per commander basis
@Composable
fun CommanderCard(viewModel : ViewModel){

    viewModel.currentPlayerCommanderList.forEach { commander ->
        var expandedView  by remember{ mutableStateOf(false) }
        val rotation by animateFloatAsState(
            targetValue = if (expandedView) 180f else 0f,
            label = "Dropdown"
        )

        Card(modifier = Modifier
            .heightIn(max = 280.dp)
            .fillMaxWidth()
            .animateContentSize()
            .clickable{expandedView = !expandedView}
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                CommanderCardIcon(viewModel, commander)
                Text(commander.name)
                Icon(
                    modifier = Modifier.rotate(rotation),
                    painter = painterResource(R.drawable.rounded_arrow_drop_down_24),
                    contentDescription = "Dropdown arrow")

            }

            if (expandedView)
            {
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()))
                {

                    Column(modifier = Modifier.fillMaxWidth())
                    {
                        Text("WINS: ${viewModel.commanderWinLoss(commander).wins}")
                    }

                    Column(modifier = Modifier.fillMaxWidth())
                    {
                        Text("LOSSES: ${viewModel.commanderWinLoss(commander).losses}")
                    }
                    Column(modifier = Modifier.fillMaxWidth())
                    {
                        Text("WINRATE: ${viewModel.commanderWinLoss(commander).winrate}")
                    }
                    Column(modifier = Modifier.fillMaxWidth())
                    {
                        Text("TIMES PLAYED: ${viewModel.commanderWinLoss(commander).gamesPlayed}")
                    }
                }
            }
        }
    }
}

@Composable
fun CommanderCardIcon(viewModel: ViewModel, commander: Card){
    val imageURL = viewModel.imageFromScryfall(commander)
    val context = LocalContext.current
    if (imageURL.isBlank()) {
        Text("No commander data")
    } else {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(imageURL)
                .build(),
            imageLoader = viewModel.imageLoader,
            contentDescription = commander.name,
            modifier = Modifier
                .width(70.dp)
                .aspectRatio(244f / 340f)
        )
    }
}