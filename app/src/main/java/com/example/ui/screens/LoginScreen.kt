package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.remote.onGoogleSignInClicked
import com.example.data.remote.signOutGoogle
import com.example.model.AbmsAuthSecurity
import com.example.model.AbmsStrings
import com.example.model.AppLanguage
import com.example.ui.components.AbmsCard
import com.example.ui.components.AbmsLogoImage
import com.example.ui.components.AbmsSectionHeading
import com.example.ui.components.abmsGoldButtonColors
import com.example.ui.theme.AbmsAlertRed
import com.example.ui.theme.AbmsDarkBorder
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.theme.AbmsNavySurface
import com.example.ui.theme.AbmsSuccessGreen
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    lang: AppLanguage,
    googleUserEmail: String?,
    onToggleLanguage: () -> Unit,
    onLoginWithCodePin: suspend (String, String) -> Result<Unit>,
    @Suppress("UNUSED_PARAMETER") onFingerprintSuccess: suspend () -> Result<Unit>,
    onOpenUserManual: () -> Unit,
    onGoogleAuthChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    // Pre-filled Email; Password box strictly empty; clean background without user's name
    var loginEmailOrId by rememberSaveable { mutableStateOf(AbmsAuthSecurity.OWNER_EMAIL) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbmsNavy)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Language switch row only (Clean background — NO user name anywhere)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(AbmsNavySurface)
                    .border(1.dp, AbmsGold, RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleLanguage)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("login_language_toggle")
            ) {
                Text(
                    text = if (lang == AppLanguage.EN) "اردو / EN" else "EN / اردو",
                    style = MaterialTheme.typography.labelMedium,
                    color = AbmsGold,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        // Clean Center Logo
        AbmsLogoImage(
            size = 120.dp,
            modifier = Modifier.testTag("login_logo")
        )

        Spacer(Modifier.height(22.dp))

        // Uniform #13233F Card with Gold Heading & Gold+Black Login Button
        AbmsCard(
            modifier = Modifier.widthIn(max = 480.dp),
            borderColor = AbmsGold.copy(alpha = 0.5f)
        ) {
            AbmsSectionHeading(
                text = AbmsStrings.t(lang, "ACCOUNT LOGIN", "اکاؤنٹ لاگ ان")
            )

            OutlinedTextField(
                value = loginEmailOrId,
                onValueChange = { loginEmailOrId = it; errorMessage = null },
                label = { Text(AbmsStrings.t(lang, "Email / User ID", "ای میل / یوزر آئی ڈی")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_employee_code_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it; errorMessage = null },
                label = { Text(AbmsStrings.t(lang, "Password", "پاس ورڈ")) },
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.testTag("login_password_toggle")
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = AbmsStrings.t(lang, "Toggle Password Visibility", "پاس ورڈ دکھائیں"),
                            tint = AbmsGold
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_pin_input")
            )

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage!!,
                    color = AbmsAlertRed,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (!infoMessage.isNullOrBlank()) {
                Text(
                    text = infoMessage!!,
                    color = AbmsSuccessGreen,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Gold + Black Text Primary Button
            Button(
                onClick = {
                    scope.launch {
                        val res = onLoginWithCodePin(loginEmailOrId, password)
                        res.onFailure { errorMessage = it.message ?: "Login failed" }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("login_submit_button"),
                colors = abmsGoldButtonColors()
            ) {
                Icon(Icons.Default.Login, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(AbmsStrings.t(lang, "Login", "لاگ ان"), fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { showForgotDialog = true },
                border = BorderStroke(1.dp, AbmsDarkBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AbmsGold),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("login_forgot_pin_button")
            ) {
                Icon(Icons.Default.LockReset, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(AbmsStrings.t(lang, "Forgot Password", "پاس ورڈ بھول گئے"))
            }
        }

        Spacer(Modifier.height(12.dp))

        // Help & Cloud Backup Card (#13233F) - All ABMS features stay strictly locked until Login succeeds
        AbmsCard(
            modifier = Modifier.widthIn(max = 480.dp)
        ) {
            Button(
                onClick = onOpenUserManual,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("login_user_manual_button"),
                colors = abmsGoldButtonColors()
            ) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = AbmsStrings.t(
                        lang,
                        "User Manual (Urdu / English)",
                        "یوزر مینول (اردو / انگلش)"
                    ),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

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
                    border = BorderStroke(1.dp, AbmsDarkBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AbmsGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isGoogleLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = AbmsGold)
                    } else {
                        Icon(Icons.Default.CloudQueue, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(AbmsStrings.t(lang, "Cloud Auto-Sync", "کلاؤڈ آٹو سنک"))
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AbmsSuccessGreen, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CloudDone, contentDescription = null, tint = AbmsSuccessGreen)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = AbmsStrings.t(lang, "Cloud Sync Connected", "کلاؤڈ سنک منسلک ہے"),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            signOutGoogle(credentialManager, scope) { onGoogleAuthChanged() }
                        }
                    ) {
                        Text(AbmsStrings.t(lang, "Disconnect", "منقطع"), color = AbmsGold)
                    }
                }
            }
        }
    }

    if (showForgotDialog) {
        AlertDialog(
            onDismissRequest = { showForgotDialog = false },
            containerColor = AbmsNavySurface,
            titleContentColor = AbmsGold,
            textContentColor = Color.White,
            title = { Text(AbmsStrings.t(lang, "Password Help", "پاس ورڈ رہنمائی"), color = AbmsGold, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    AbmsStrings.t(
                        lang,
                        "Staff passwords and access permissions are managed by the Owner inside Settings -> Role Assign.",
                        "اسٹاف کے پاس ورڈ اور اختیارات اونر سیٹنگز -> رول اسائن سے تبدیل کر سکتا ہے۔"
                    )
                )
            },
            confirmButton = {
                Button(onClick = { showForgotDialog = false }, colors = abmsGoldButtonColors()) {
                    Text(AbmsStrings.t(lang, "OK", "ٹھیک ہے"), fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
