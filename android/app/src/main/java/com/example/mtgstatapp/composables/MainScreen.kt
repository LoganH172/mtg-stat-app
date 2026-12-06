package com.example.mtgstatapp.composables

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.example.mtgstatapp.composables.navigation.NavBarScreens
import com.example.mtgstatapp.composables.navigation.NavigationRoutes
import com.example.mtgstatapp.viewmodel.ViewModel

/*Simple UI that swaps between screens for diffferent statistical view (Home -> Player specific, Commanders ->
Player's Commanders stats, History -> Game History, Leaderboard -> Global leaderboard for wins and winrate.*/
@Composable
fun MainContentScreen(viewModel: ViewModel, navHostController: NavHostController)
{
    var selectedIndex by rememberSaveable { mutableIntStateOf(0) }
    val returnToLogin = {
        navHostController.navigate(NavigationRoutes.LOGIN.name) {
            popUpTo(NavigationRoutes.LOGIN.name) { inclusive = true }
            launchSingleTop = true
        }
    }
    if (viewModel.currentPlayer.playerId.isBlank()) {
        LaunchedEffect(Unit) { returnToLogin() }
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar{
                NavBarScreens.entries.forEachIndexed { index, screens ->
                    NavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = {selectedIndex = index},
                        icon = {
                            Icon(
                                modifier = Modifier.size(36.dp),
                                painter = painterResource(screens.icon),
                                contentDescription = screens.contentDescription)
                        },
                        //Label may be removed once Icons are more set to save space
                        label = { Text(screens.label, fontSize = 12.sp)}

                    )
                }
            }
        }
    ){innerPadding -> Content(Modifier.padding(innerPadding), NavBarScreens.entries[selectedIndex], viewModel) {
        viewModel.logout()
        returnToLogin()
    }}

}

@Composable
private fun Content(modifier: Modifier, screen: NavBarScreens, viewModel: ViewModel, onSignOut: () -> Unit) {
    when (screen) {
        NavBarScreens.HOME -> HomeScreen(viewModel, modifier, onSignOut)
        NavBarScreens.COMMANDERS -> MyCommanderScreen(viewModel, modifier)
        NavBarScreens.GAMES -> GameScreen(viewModel, modifier)
        NavBarScreens.LEADERBOARD -> LeaderboardScreen(viewModel, modifier)
    }
}
