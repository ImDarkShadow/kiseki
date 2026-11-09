package com.kiseki.app.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiseki.app.ui.theme.KisekiColors
import com.kiseki.app.ui.viewmodel.VaultViewModel
import kotlinx.coroutines.launch

@Composable
fun CreateVaultScreen(
    viewModel: VaultViewModel,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KisekiColors.Background)
            .padding(horizontal = 24.dp)
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(48.dp))

        // Logo / Icon
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(KisekiColors.SurfaceContainerLow, CircleShape)
                .border(1.dp, KisekiColors.OutlineVariant.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.LockOpen,
                contentDescription = null,
                tint = KisekiColors.Primary,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Create Your Vault",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = KisekiColors.OnBackground
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Your journal is encrypted on-device.\nOnly you hold the key.",
            fontSize = 14.sp,
            color = KisekiColors.Outline,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(36.dp))

        // Password input
        Text(
            text = "VAULT PASSWORD",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.5.sp,
            color = KisekiColors.Outline,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        )

        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                errorMessage = null
            },
            placeholder = { Text("At least 8 characters", color = KisekiColors.Outline.copy(alpha = 0.6f)) },
            leadingIcon = {
                Icon(Icons.Default.Key, contentDescription = null, tint = KisekiColors.Outline)
            },
            trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (showPassword) "Hide password" else "Show password",
                        tint = KisekiColors.Outline
                    )
                }
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = KisekiColors.SurfaceContainerLow,
                unfocusedContainerColor = KisekiColors.SurfaceContainerLow,
                focusedBorderColor = KisekiColors.Primary,
                unfocusedBorderColor = KisekiColors.OutlineVariant.copy(alpha = 0.4f),
                focusedTextColor = KisekiColors.OnSurface,
                unfocusedTextColor = KisekiColors.OnSurface
            )
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Confirm input
        Text(
            text = "CONFIRM PASSWORD",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.5.sp,
            color = KisekiColors.Outline,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        )

        OutlinedTextField(
            value = confirm,
            onValueChange = {
                confirm = it
                errorMessage = null
            },
            placeholder = { Text("Re-enter your password", color = KisekiColors.Outline.copy(alpha = 0.6f)) },
            leadingIcon = {
                Icon(Icons.Default.Check, contentDescription = null, tint = KisekiColors.Outline)
            },
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = KisekiColors.SurfaceContainerLow,
                unfocusedContainerColor = KisekiColors.SurfaceContainerLow,
                focusedBorderColor = KisekiColors.Primary,
                unfocusedBorderColor = KisekiColors.OutlineVariant.copy(alpha = 0.4f),
                focusedTextColor = KisekiColors.OnSurface,
                unfocusedTextColor = KisekiColors.OnSurface
            )
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Security Info Badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(KisekiColors.SurfaceContainerLow, RoundedCornerShape(8.dp))
                .border(1.dp, KisekiColors.OutlineVariant.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Shield, contentDescription = null, tint = KisekiColors.Primary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Secured with AES-256 and Argon2id hardware key derivation",
                fontSize = 13.sp,
                color = KisekiColors.OnSurfaceVariant,
                lineHeight = 18.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Warning
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(KisekiColors.Error.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
                .border(1.dp, KisekiColors.Error.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = KisekiColors.Error, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "There is no password recovery. If you forget your password, your journal cannot be recovered.",
                fontSize = 13.sp,
                color = KisekiColors.Error,
                lineHeight = 19.sp
            )
        }

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = errorMessage!!,
                color = KisekiColors.Error,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Create Button
        Button(
            onClick = {
                if (password.length < 8) {
                    errorMessage = "Password too short. Minimum 8 characters."
                    return@Button
                }
                if (password != confirm) {
                    errorMessage = "Passwords do not match."
                    return@Button
                }
                creating = true
                scope.launch {
                    val result = viewModel.createVault(password)
                    creating = false
                    result.onFailure {
                        errorMessage = it.message ?: "Failed to create vault"
                    }
                }
            },
            enabled = !creating,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = KisekiColors.Primary,
                contentColor = KisekiColors.OnPrimary
            )
        ) {
            if (creating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = KisekiColors.OnPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Create Vault",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "STORED LOCALLY ON YOUR DEVICE",
            fontSize = 11.sp,
            color = KisekiColors.Outline,
            letterSpacing = 2.sp
        )

        Spacer(modifier = Modifier.height(48.dp))
    }
}
