package com.example.mtgstatapp.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.mtgstatapp.composables.navigation.NavigationRoutes
import com.example.mtgstatapp.R
import com.example.mtgstatapp.viewmodel.ViewModel

@Composable
fun LoginScreen(viewModel: ViewModel, navHostController: NavHostController) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally)
    {
        //Username field
        OutlinedTextField(
            enabled = !viewModel.isAuthenticating,
            shape = RoundedCornerShape(12.dp),
            value = viewModel.username,
            onValueChange = { viewModel.username = it },
            label = {
                Text("Username")
            })

        Spacer(modifier = Modifier.padding(8.dp))


        //Password field with transformations to hide and obscure password
        OutlinedTextField(
            enabled = !viewModel.isAuthenticating,
            shape = RoundedCornerShape(12.dp),
            value = viewModel.password,
            onValueChange = { viewModel.password = it },
            visualTransformation =
                if (viewModel.passwordVisible)
                    VisualTransformation.None
                else
                    PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password
            ),
            trailingIcon = {
                //Visibiltiy toggle
                IconButton(onClick = {
                    viewModel.passwordVisible = !viewModel.passwordVisible
                }) {
                    val icon: Painter
                    if (viewModel.passwordVisible)
                        icon = painterResource(R.drawable.rounded_visibility_24)
                    else
                        icon = painterResource(R.drawable.rounded_visibility_off_24)
                    Icon(
                        painter = icon,
                        contentDescription = "Change Password Visibility"
                    )
                }
            },
            label = {
                Text("Password")
            }
        )

        Spacer(modifier = Modifier.padding(20.dp))

        //If there is an error display it
        viewModel.authError?.let { error ->
            Text(
                text = error,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.error
            )
        }

        //Lock button until it is authenticated and fields are not blank
        Button(
            enabled = !viewModel.isAuthenticating &&
                viewModel.username.isNotBlank() && viewModel.password.isNotBlank(),
            onClick = {
                viewModel.authenticate {
                    navHostController.navigate(NavigationRoutes.MAIN.name) {
                        launchSingleTop = true
                    }
                }
            }
        ) {
            //Flip text depending on state
            Text(
                when {
                    viewModel.isAuthenticating -> "Please wait…"
                    viewModel.isRegistering -> "Register"
                    else -> "Login"
                }
            )
        }

        //Button to allow for registering or flipping back to login
        TextButton(
            enabled = !viewModel.isAuthenticating,
            onClick = viewModel::switchAuthMode
        ) {
            Text(
                if (viewModel.isRegistering) "Already have an account? Log in"
                else "New user? Register"
            )
        }
        //If there is a saved profile you can boot into offline mode
        if (viewModel.hasSavedProfile) {
            TextButton(
                enabled = !viewModel.isAuthenticating,
                onClick = {
                    viewModel.openSavedProfile {
                        navHostController.navigate(NavigationRoutes.MAIN.name) { launchSingleTop = true }
                    }
                }
            ) { Text("Open saved profile offline") }
        }
    }
}
