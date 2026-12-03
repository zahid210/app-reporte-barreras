package com.example.reportebarreras.ui.login

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.reportebarreras.R

object LoginRoute {
    const val ROUTE = "login"
}

@Composable
fun LoginScreen(
    onLoginSuccess: (userEmail: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = viewModel()
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(40.dp))

            Image(
                painter = painterResource(id = R.drawable.logo_uncp),
                contentDescription = "Logo de la Universidad Nacional del Centro del Perú",
                modifier = Modifier
                    .width(280.dp)
                    .height(65.dp),
                contentScale = ContentScale.Fit
            )

            Spacer(modifier = Modifier.height(40.dp))

            Image(
                painter = painterResource(id = R.drawable.logo_fis),
                contentDescription = "Logo de la Facultad de Ingeniería de Sistemas",
                modifier = Modifier.size(160.dp),
                contentScale = ContentScale.Fit
            )

            Spacer(modifier = Modifier.height(60.dp))

            BottomBorderInput(
                value = viewModel.user,
                onValueChange = { viewModel.onUserChange(it) },
                placeholder = "Correo electrónico",
                isEmail = true,
                heightDp = 50.dp,
                innerPaddingDp = 6.dp,
                leadingIcon = Icons.Filled.Person
            )

            Spacer(modifier = Modifier.height(25.dp))

            BottomBorderInput(
                value = viewModel.pass,
                onValueChange = { viewModel.onPassChange(it) },
                placeholder = "Contraseña",
                isPassword = true,
                heightDp = 50.dp,
                innerPaddingDp = 6.dp,
                leadingIcon = Icons.Filled.Lock
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (viewModel.errorMessage.isNotEmpty()) {
                    Text(
                        text = viewModel.errorMessage,
                        modifier = Modifier.semantics {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = viewModel.errorMessage
                        },
                        color = if (viewModel.isStatusError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            CustomButtonWithEffect(
                onClick = {
                    viewModel.login(onLoginSuccess = onLoginSuccess)
                },
                text = if (viewModel.isLoading) "CARGANDO..." else "INGRESAR",
                enabled = !viewModel.isLoading
            )

            Spacer(modifier = Modifier.height(15.dp))

            if (!viewModel.isLoading) {
                TextButton(
                    onClick = { viewModel.register() }
                ) {
                    Text(
                        "¿No tienes cuenta? Regístrate",
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(
                modifier = Modifier
                    .height(20.dp)
                    .navigationBarsPadding()
            )
        }
    }
}
