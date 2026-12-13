package com.example.ui.screens

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Login
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import com.example.data.remote.findActivity
import com.example.data.remote.onGoogleSignInClicked
import com.example.data.remote.signOutGoogle
import com.example.model.AbmsStrings
import com.example.model.AppLanguage
import com.example.ui.components.AbmsLogoImage
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.theme.AbmsSuccessGreen
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    lang: AppLanguage,
    googleUserEmail: String?,
    onToggleLanguage: () -> Unit,
    onLoginWithCodePin: suspend (String, String) -> Result<Unit>,
    onFingerprintSuccess: suspend () -> Result<Unit>,
    onOpenUserManual: () -> Unit,
    onGoogleAuthChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var employeeCode by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Language switch row only (NO ABMS text at top!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .border(1.dp, AbmsGold, RoundedCornerShape(4.dp))
                    .clickable(onClick = onToggleLanguage)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("login_language_toggle")
            ) {
                Text(
                    text = if (lang == AppLanguage.EN) "اردو / EN" else "EN / اردو",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // ONLY attached Logo in center, NO ABMS text separately on top
        AbmsLogoImage(
            size = 124.dp,
            modifier = Modifier.testTag("login_logo")
        )

        Spacer(Modifier.height(22.dp))

        // Employee Code
        OutlinedTextField(
            value = employeeCode,
            onValueChange = { employeeCode = it; errorMessage = null },
            label = { Text(AbmsStrings.t(lang, "Employee Code", "ایمپلائی کوڈ")) },
            placeholder = { Text("ABMS-AHMER-4829") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .testTag("login_employee_code_input")
        )

        Spacer(Modifier.height(10.dp))

        // PIN
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 8) pin = it; errorMessage = null },
            label = { Text(AbmsStrings.t(lang, "PIN", "پن")) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .testTag("login_pin_input")
        )

        if (!errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = errorMessage!!,
                color = AbmsAlertRed,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
        }
        if (!infoMessage.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = infoMessage!!,
                color = AbmsSuccessGreen,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(14.dp))

        // Login Button
        Button(
            onClick = {
                scope.launch {
                    val res = onLoginWithCodePin(employeeCode, pin)
                    res.onFailure { errorMessage = it.message ?: "Login failed" }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .height(48.dp)
                .testTag("login_submit_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = AbmsNavy,
                contentColor = AbmsGold
            )
        ) {
            Icon(Icons.Default.Login, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(AbmsStrings.t(lang, "Login", "لاگ ان"), fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(10.dp))

        // Fingerprint Login (Owner)
        OutlinedButton(
            onClick = {
                val activity = context.findActivity() as? FragmentActivity
                if (activity == null) {
                    errorMessage = "Biometric prompt requires activity"
                    return@OutlinedButton
                }
                val manager = BiometricManager.from(context)
                val canAuth = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
                    errorMessage = AbmsStrings.t(
                        lang,
                        "No fingerprint enrolled on this device. Please use Employee Code + PIN.",
                        "اس ڈیوائس پر فنگر پرنٹ سیٹ نہیں ہے۔ ایمپلائی کوڈ اور پن استعمال کریں۔"
                    )
                    return@OutlinedButton
                }
                val executor = ContextCompat.getMainExecutor(context)
                val prompt = BiometricPrompt(
                    activity,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            scope.launch {
                                onFingerprintSuccess().onFailure { errorMessage = it.message }
                            }
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            errorMessage = errString.toString()
                        }
                    }
                )
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle(AbmsStrings.t(lang, "Owner Fingerprint Login", "اونر فنگر پرنٹ لاگ ان"))
                    .setSubtitle(AbmsStrings.t(lang, "Verify biometric to unlock ABMS", "ABMS کھولنے کے لیے فنگر پرنٹ لگائیں"))
                    .setNegativeButtonText(AbmsStrings.t(lang, "Use PIN", "پن استعمال کریں"))
                    .build()
                prompt.authenticate(info)
            },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .height(48.dp)
                .testTag("login_fingerprint_button")
        ) {
            Icon(Icons.Default.Fingerprint, contentDescription = null, tint = AbmsGold)
            Spacer(Modifier.width(8.dp))
            Text(AbmsStrings.t(lang, "Fingerprint Login", "فنگر پرنٹ لاگ ان"))
        }

        Spacer(Modifier.height(10.dp))

        // Forgot PIN + User Manual row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { showForgotDialog = true },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("login_forgot_pin_button")
            ) {
                Icon(Icons.Default.LockReset, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(AbmsStrings.t(lang, "Forgot PIN", "پن بھول گئے"))
            }
        }

        Spacer(Modifier.height(10.dp))

        // Requirement 24: User Manual WITHOUT Login, no PIN needed
        Button(
            onClick = onOpenUserManual,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .height(52.dp)
                .testTag("login_user_manual_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = AbmsGold,
                contentColor = AbmsNavy
            )
        ) {
            Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = AbmsStrings.t(
                    lang,
                    "User Manual - How to Use ABMS - Urdu / English",
                    "یوزر مینول - ABMS استعمال کرنے کا طریقہ - اردو / انگلش"
                ),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(18.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(12.dp))

        // Cloud Sync Google Sign-In (Credential Manager GetSignInWithGoogleOption)
        if (googleUserEmail.isNullOrBlank()) {
            OutlinedButton(
                onClick = {
                    isGoogleLoading = true
                    errorMessage = null
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isGoogleLoading = false
                            infoMessage = AbmsStrings.t(lang, "Cloud Sync Connected", "کلاؤڈ سنک منسلک ہوگیا")
                            onGoogleAuthChanged()
                        },
                        onAuthError = { msg ->
                            isGoogleLoading = false
                            errorMessage = msg
                        },
                        scope = scope,
                        onAuthCancelled = { isGoogleLoading = false }
                    )
                },
                enabled = !isGoogleLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .height(48.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (isGoogleLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.CloudQueue, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(AbmsStrings.t(lang, "Sign in with Google (Cloud Auto-Sync)", "گوگل سائن ان (کلاؤڈ آٹو سنک)"))
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .border(1.dp, AbmsSuccessGreen, RoundedCornerShape(4.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CloudDone, contentDescription = null, tint = AbmsSuccessGreen)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${AbmsStrings.t(lang, "Cloud Sync:", "کلاؤڈ سنک:")} $googleUserEmail",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        signOutGoogle(credentialManager, scope) { onGoogleAuthChanged() }
                    }
                ) {
                    Text(AbmsStrings.t(lang, "Disconnect", "منقطع"))
                }
            }
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            title = { Text(AbmsStrings.t(lang, "Forgot PIN", "پن بحالی")) },
            text = {
                Text(
                    AbmsStrings.t(
                        lang,
                        "Staff PINs are managed by the Owner inside Settings -> Role Assign. Owner can unlock with Fingerprint Login or contact workspace admin.",
                        "اسٹاف کا پن اونر سیٹنگز -> رول اسائن سے تبدیل کر سکتا ہے۔ اونر فنگر پرنٹ سے لاگ ان کر سکتا ہے۔"
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { showForgotDialog = false }) {
                    Text(AbmsStrings.t(lang, "OK", "ٹھیک ہے"))
                }
            }
        )
    }
}
