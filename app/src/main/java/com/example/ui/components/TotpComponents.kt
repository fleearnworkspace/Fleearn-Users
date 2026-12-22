package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.example.core.crypto.TotpManager
import com.example.domain.model.TotpSetupPayload
import com.example.ui.theme.FleearnMagentaBright
import com.example.ui.theme.LocalFleearnColors
import com.example.ui.theme.LocalFleearnFontFamily
import kotlinx.coroutines.delay

@Composable
fun TotpQrCodeCanvas(
    otpAuthUri: String,
    modifier: Modifier = Modifier
) {
    val matrix = remember(otpAuthUri) {
        runCatching { TotpManager.generateQrMatrix(otpAuthUri, size = 48) }.getOrNull()
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, LocalFleearnColors.current.glassBorder),
        modifier = modifier.size(196.dp)
    ) {
        if (matrix.isNullOrEmpty()) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text("QR Unavailable", color = Color.Black, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            ) {
                val rows = matrix.size
                val cols = matrix.first().size
                val cellW = size.width / cols
                val cellH = size.height / rows
                for (y in 0 until rows) {
                    val row = matrix[y]
                    for (x in 0 until cols) {
                        if (row[x]) {
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset(x * cellW, y * cellH),
                                size = Size(cellW + 0.5f, cellH + 0.5f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GoogleAuthenticatorSetupDialog(
    setup: TotpSetupPayload,
    isLoading: Boolean,
    isInitialLinkMode: Boolean,
    errorBanner: String?,
    onVerifyAndLink: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val ext = LocalFleearnColors.current
    var code by remember { mutableStateOf("") }
    var copiedNotice by remember { mutableStateOf(false) }
    var remainingSecs by remember { mutableIntStateOf(TotpManager.remainingSecondsInStep()) }

    LaunchedEffect(Unit) {
        while (true) {
            remainingSecs = TotpManager.remainingSecondsInStep()
            delay(1000L)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Security, contentDescription = null, tint = FleearnMagentaBright)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isInitialLinkMode) "Link Google Authenticator" else "Google Authenticator 2FA",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Scan this QR code or enter the Base32 setup key inside Google Authenticator for UID ${setup.uid} (${setup.roleLabel}).",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                TotpQrCodeCanvas(otpAuthUri = setup.otpAuthUri)

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "MANUAL SETUP KEY (BASE32)",
                            style = MaterialTheme.typography.labelSmall,
                            color = FleearnMagentaBright
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = setup.secretBase32,
                            fontFamily = LocalFleearnFontFamily.current,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(setup.secretBase32))
                                    copiedNotice = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("totp_copy_key_btn")
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (copiedNotice) "Copied" else "Copy Key", fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, setup.otpAuthUri.toUri())
                                        context.startActivity(intent)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("totp_open_app_btn")
                            ) {
                                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Open App", fontSize = 12.sp)
                            }
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { remainingSecs / 30f },
                    color = FleearnMagentaBright,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Code rotates in ${remainingSecs}s (30s RFC 6238 window)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                errorBanner?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                if (isInitialLinkMode) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { if (it.length <= 6) code = it.filter(Char::isDigit) },
                        label = { Text("Enter 6-Digit Authenticator Code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("totp_verify_code_input")
                    )
                }
            }
        },
        confirmButton = {
            if (isInitialLinkMode && onVerifyAndLink != null) {
                FleearnPrimaryButton(
                    text = if (isLoading) "Verifying..." else "Verify & Enter Console",
                    enabled = !isLoading && code.length == 6,
                    onClick = { onVerifyAndLink(code) },
                    testTag = "totp_verify_link_btn"
                )
            } else {
                FleearnPrimaryButton(text = "Done", onClick = onDismiss)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isInitialLinkMode) "Cancel" else "Close")
            }
        }
    )
}
