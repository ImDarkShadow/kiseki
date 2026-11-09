package com.kiseki.app.ui.screens.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.kiseki.app.data.crypto.BiometricLockManager
import com.kiseki.app.ui.theme.KisekiColors
import com.kiseki.app.ui.viewmodel.VaultViewModel
import com.kiseki.app.ui.viewmodel.WrongPasswordException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun UnlockVaultScreen(
    viewModel: VaultViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()

    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var biometricLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var biometricAvailable by remember { mutableStateOf(false) }

    val shakeOffset = remember { Animatable(0f) }

    fun triggerShake() {
        scope.launch {
            shakeOffset.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = 300
                    0f at 0
                    (-15f) at 50
                    15f at 100
                    (-10f) at 150
                    10f at 200
                    (-5f) at 250
                    0f at 300
                }
            )
        }
    }

    fun executeUnlock(pass: String) {
        if (pass.isBlank()) return
        loading = true
        errorMessage = null
        scope.launch {
            val result = viewModel.unlockVault(pass)
            loading = false
            result.onFailure {
                if (it is WrongPasswordException) {
                    errorMessage = "Incorrect master key. Try again."
                } else {
                    errorMessage = it.message ?: "Unlock failed"
                }
                triggerShake()
            }
        }
    }

    fun triggerBiometrics() {
        if (activity == null) return
        biometricLoading = true
        errorMessage = null
        BiometricLockManager.authenticateWithBiometric(
            activity = activity,
            onSuccess = { masterPassword ->
                biometricLoading = false
                executeUnlock(masterPassword)
            },
            onError = { err ->
                biometricLoading = false
                if (err.isNotBlank()) {
                    errorMessage = err
                    triggerShake()
                }
            }
        )
    }

    LaunchedEffect(Unit) {
        val status = BiometricLockManager.canAuthenticate(context)
        biometricAvailable = status.enabledInApp
        if (status.enabledInApp && activity != null) {
            triggerBiometrics()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(KisekiColors.Background)
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(48.dp)
        ) {
            // Identity Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "軌跡",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraLight,
                    letterSpacing = 6.sp,
                    color = KisekiColors.Primary.copy(alpha = 0.9f)
                )
                Text(
                    text = "KISEKI",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 8.sp,
                    color = KisekiColors.Primary.copy(alpha = 0.45f)
                )
            }

            // Input & Buttons
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    placeholder = {
                        Text(
                            text = "Enter Master Key",
                            color = KisekiColors.Outline.copy(alpha = 0.5f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { executeUnlock(password) }),
                    singleLine = true,
                    textStyle = TextStyle(
                        textAlign = TextAlign.Center,
                        letterSpacing = 4.sp,
                        fontSize = 16.sp,
                        color = KisekiColors.OnSurface
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0x99121212),
                        unfocusedContainerColor = Color(0x99121212),
                        focusedBorderColor = if (errorMessage != null) KisekiColors.Error else KisekiColors.Primary,
                        unfocusedBorderColor = if (errorMessage != null) KisekiColors.Error.copy(alpha = 0.6f) else KisekiColors.OutlineVariant.copy(alpha = 0.5f)
                    )
                )

                Button(
                    onClick = { executeUnlock(password) },
                    enabled = !loading && password.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KisekiColors.Primary,
                        contentColor = KisekiColors.OnPrimary
                    )
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = KisekiColors.OnPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Unlock Vault",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.sp
                        )
                    }
                }

                if (biometricAvailable) {
                    OutlinedButton(
                        onClick = { triggerBiometrics() },
                        enabled = !biometricLoading && !loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, KisekiColors.OutlineVariant.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White.copy(alpha = 0.03f)
                        )
                    ) {
                        if (biometricLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = KisekiColors.Primary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = null,
                                    tint = KisekiColors.Primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Unlock with Fingerprint",
                                    color = KisekiColors.Primary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = KisekiColors.Error,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Footer
            Text(
                text = "Stored locally on this device",
                fontSize = 13.sp,
                color = KisekiColors.Outline.copy(alpha = 0.6f),
                textAlign = TextAlign.Center
            )
        }
    }
}
