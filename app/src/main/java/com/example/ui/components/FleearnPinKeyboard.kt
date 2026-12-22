package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.ui.theme.FleearnMagentaBright
import com.example.ui.theme.LocalFleearnColors
import com.example.ui.theme.LocalFleearnFontFamily

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun findDialogWindow(view: View): Window? {
    var parent = view.parent
    while (parent != null) {
        if (parent is DialogWindowProvider) return parent.window
        parent = parent.parent
    }
    return null
}

/**
 * Blocks screenshots & screen recordings (FLAG_SECURE) on both the host Activity window
 * and any enclosing Dialog window while [enabled] is true.
 */
@Composable
fun PinScreenSecureEffect(enabled: Boolean) {
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(enabled, context, view) {
        if (!enabled) return@DisposableEffect onDispose {}
        val activityWindow = context.findActivity()?.window
        val dialogWindow = findDialogWindow(view)

        val actFlags = activityWindow?.attributes?.flags ?: 0
        val hadActSecure = (actFlags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        if (!hadActSecure) {
            activityWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }

        val dlgFlags = dialogWindow?.attributes?.flags ?: 0
        val hadDlgSecure = (dlgFlags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        if (dialogWindow != null && !hadDlgSecure) {
            dialogWindow.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }

        onDispose {
            if (!hadActSecure) {
                activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            if (dialogWindow != null && !hadDlgSecure) {
                dialogWindow.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
}

/**
 * Custom PIN input field that suppresses the system keyboard and opens the dedicated
 * white-and-black PIN keypad instead.
 */
@Composable
fun FleearnPinInputField(
    value: String,
    placeholder: String,
    isActive: Boolean,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    isError: Boolean = false,
    supportingText: String? = null,
    outlinedStyle: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null,
    testTag: String? = null
) {
    val ext = LocalFleearnColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val borderColor = when {
        isError -> MaterialTheme.colorScheme.error
        isActive -> FleearnMagentaBright
        outlinedStyle -> MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        else -> ext.glassBorder
    }
    val containerBg = when {
        outlinedStyle -> Color.Transparent
        ext.isDark -> Color(0xFF191115)
        else -> MaterialTheme.colorScheme.surface
    }
    val maskedDisplay = remember(value) {
        if (value.isEmpty()) "" else "\u25CF".repeat(value.length)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    isError -> MaterialTheme.colorScheme.error
                    isActive -> FleearnMagentaBright
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(bottom = 5.dp)
            )
        }
        Surface(
            shape = RoundedCornerShape(if (outlinedStyle) 12.dp else 16.dp),
            color = containerBg,
            tonalElevation = 0.dp,
            border = BorderStroke(if (isActive || isError) 1.5.dp else 1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(if (outlinedStyle) 12.dp else 16.dp))
                .clickable(role = Role.Button) {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    onActivate()
                }
                .let { if (testTag != null) it.testTag(testTag) else it }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = if (outlinedStyle) Alignment.CenterStart else Alignment.Center
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = if (isActive) "Enter PIN using keypad below" else placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            textAlign = if (outlinedStyle) TextAlign.Start else TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = maskedDisplay,
                            fontFamily = LocalFleearnFontFamily.current,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 6.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = if (outlinedStyle) TextAlign.Start else TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (trailingContent != null) {
                    Spacer(Modifier.width(8.dp))
                    trailingContent()
                }
            }
        }
        if (!supportingText.isNullOrBlank()) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, top = 4.dp)
            )
        }
    }
}

/**
 * Pure white PIN keypad with black 0-9 digits, Delete button, and Next Arrow button.
 * Automatically blocks screenshots & screen recordings while visible.
 */
@Composable
fun FleearnCustomPinKeyboard(
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    PinScreenSecureEffect(enabled = true)

    Surface(
        color = Color.White,
        shadowElevation = 14.dp,
        border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("custom_pin_keyboard")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val rows = listOf(
                listOf('1', '2', '3'),
                listOf('4', '5', '6'),
                listOf('7', '8', '9')
            )
            rows.forEach { rowDigits ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowDigits.forEach { digit ->
                        PinDigitKey(
                            digit = digit,
                            onClick = { onDigit(digit) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF3F3F3),
                    border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button, onClick = onDelete)
                        .testTag("pin_key_delete")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Backspace,
                            contentDescription = "Delete PIN digit",
                            tint = Color.Black,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                PinDigitKey(
                    digit = '0',
                    onClick = { onDigit('0') },
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF3F3F3),
                    border = BorderStroke(1.dp, Color(0xFFCCCCCC)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button, onClick = onNext)
                        .testTag("pin_key_next")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Next",
                            tint = Color.Black,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinDigitKey(
    digit: Char,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E2E2)),
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("pin_key_$digit")
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
            Text(
                text = digit.toString(),
                color = Color.Black,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/**
 * Dialog shell that hosts PIN inputs alongside the docked white-and-black PIN keypad
 * in the same window layer with FLAG_SECURE active and IME inset support.
 */
@Composable
fun FleearnPinCapableDialog(
    onDismissRequest: () -> Unit,
    pinKeyboardVisible: Boolean,
    onDismissPinKeyboard: () -> Unit,
    onPinDigit: (Char) -> Unit,
    onPinDelete: () -> Unit,
    onPinNext: () -> Unit,
    title: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        PinScreenSecureEffect(enabled = pinKeyboardVisible)
        BackHandler(enabled = pinKeyboardVisible) {
            onDismissPinKeyboard()
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (pinKeyboardVisible) onDismissPinKeyboard() else onDismissRequest()
                    }
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .imePadding()
                    .padding(
                        start = 18.dp,
                        end = 18.dp,
                        top = 16.dp,
                        bottom = if (pinKeyboardVisible) 276.dp else 20.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    border = BorderStroke(1.dp, LocalFleearnColors.current.glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        ProvideTextStyle(
                            MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        ) {
                            title()
                        }
                        Spacer(Modifier.height(14.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            content = content
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (dismissButton != null) {
                                dismissButton()
                                Spacer(Modifier.width(8.dp))
                            }
                            confirmButton()
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = pinKeyboardVisible,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                FleearnCustomPinKeyboard(
                    onDigit = onPinDigit,
                    onDelete = onPinDelete,
                    onNext = onPinNext
                )
            }
        }
    }
}
