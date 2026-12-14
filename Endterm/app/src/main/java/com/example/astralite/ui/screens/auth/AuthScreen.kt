package com.example.astralite.ui.screens.auth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.astralite.ui.viewmodel.AuthUiState
import com.example.astralite.ui.viewmodel.AuthViewModel

@Composable
fun AuthScreen(state: AuthUiState, vm: AuthViewModel) {
    var register by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Text("✦ AstraLite", style = MaterialTheme.typography.displaySmall)
        Text("Your space for reflection", style = MaterialTheme.typography.bodyLarge)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (register) "Create account" else "Welcome back", style = MaterialTheme.typography.headlineSmall)
                if (register) OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true, enabled = !state.isLoading)
                OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Email") }, singleLine = true, enabled = !state.isLoading, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Password") }, singleLine = true, enabled = !state.isLoading, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                if (register) OutlinedTextField(confirm, { confirm = it }, Modifier.fillMaxWidth(), label = { Text("Confirm password") }, singleLine = true, enabled = !state.isLoading, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = { if (register) vm.register(name, email, password, confirm) else vm.login(email, password) }, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) {
                    if (state.isLoading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary) else Text(if (register) "Sign up" else "Sign in")
                }
                TextButton(onClick = { register = !register; password = ""; confirm = ""; vm.clearError() }, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) { Text(if (register) "Already registered? Sign in" else "New here? Create account") }
            }
        }
        OutlinedButton(onClick = vm::continueAsGuest, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) { Text("Continue as guest") }
        Text("Explore zodiac signs without an account. Personal features require sign-in.", style = MaterialTheme.typography.bodySmall)
    }
}
