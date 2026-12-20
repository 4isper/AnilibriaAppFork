package ru.radiationx.anilibria.ui.fragments.auth.otp

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors

/**
 * Диалог привязки устройства по OTP-коду (замена taiwa-фрагмента).
 */
@Composable
fun OtpAcceptDialog(
    state: OtpAcceptScreenState,
    onAcceptClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    var code by rememberSaveable { mutableStateOf("") }
    var helpVisible by rememberSaveable { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.divider),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Привязать устройство",
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { helpVisible = !helpVisible }
                        .padding(start = 16.dp, top = 16.dp, end = 16.dp),
                )
                if (helpVisible) {
                    Text(
                        text = "Вы можете авторизоваться на другом устройстве. Для этого выберите 'Войти по коду' и введите этот код в поле ниже. На данный момент это поддерживается в приложении для Android TV.",
                        color = colors.textSecondary,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp),
                    )
                }
                when {
                    state.success -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Устройство успешно привязано",
                            color = colors.textPrimary,
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center,
                        )
                    }

                    state.progress -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(40.dp),
                            color = colors.accent,
                            strokeWidth = 3.dp,
                        )
                    }

                    else -> OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, top = 24.dp, end = 16.dp),
                        label = { Text("Введите код с устройства") },
                        isError = state.error != null,
                        supportingText = state.error?.let { error -> { Text(error) } },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(
                            color = colors.textPrimary,
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center,
                        ),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            keyboardType = KeyboardType.Text,
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.outline,
                            errorBorderColor = colors.accent,
                            focusedLabelColor = colors.accent,
                            unfocusedLabelColor = colors.textSecondary,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            cursorColor = colors.accent,
                        ),
                    )
                }
                OutlinedButton(
                    onClick = { onAcceptClick(code) },
                    enabled = !state.progress && !state.success,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(48.dp),
                ) {
                    Text(text = "Привязать".uppercase(), fontSize = 14.sp)
                }
            }
        }
    }
}
