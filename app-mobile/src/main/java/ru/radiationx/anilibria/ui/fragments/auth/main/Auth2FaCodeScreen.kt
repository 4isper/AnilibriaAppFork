package ru.radiationx.anilibria.ui.fragments.auth.main

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap

@Composable
fun Auth2FaCodeScreen(
    state: Auth2FaCodeScreenState,
    onCodeChange: (String) -> Unit,
    onSignIn: () -> Unit,
    onReadClipboard: () -> String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    val context = LocalContext.current
    var code by rememberSaveable { mutableStateOf("") }
    var codeVisible by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(top = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val logo = rememberDrawableBitmap(R.drawable.ic_logo_alib, sizeDp = 96)
            if (logo != null) {
                Image(
                    bitmap = logo,
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(colorResource(R.color.alib_red)),
                    modifier = Modifier.size(96.dp),
                )
            }
            Spacer(Modifier.height(40.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, top = 8.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { newValue ->
                        code = newValue
                        onCodeChange(newValue)
                    },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text(stringResource(R.string.auth_2fa)) },
                    visualTransformation = if (codeVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        val eye = rememberDrawableBitmap(R.drawable.ic_eye, sizeDp = 24)
                        IconButton(
                            onClick = { codeVisible = !codeVisible },
                            modifier = Modifier.size(48.dp),
                        ) {
                            if (eye != null) {
                                Image(
                                    bitmap = eye,
                                    contentDescription = if (codeVisible) "Скрыть код" else "Показать код",
                                    colorFilter = ColorFilter.tint(colors.textSecondary),
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.outline,
                        focusedLabelColor = colors.accent,
                        unfocusedLabelColor = colors.textSecondary,
                        cursorColor = colors.accent,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                val pasteIcon = rememberDrawableBitmap(R.drawable.ic_content_paste_24, sizeDp = 24)
                IconButton(
                    onClick = {
                        val value = onReadClipboard()
                            .replace(" ", "")
                            .trim()
                        if (value.isNotEmpty() && value.length == 6 && value.all { it.isDigit() }) {
                            code = value
                            onCodeChange(value)
                        } else {
                            Toast.makeText(
                                context,
                                "Неправильный формат 2fa кода",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Вставить из буфера обмена" },
                ) {
                    if (pasteIcon != null) {
                        Image(
                            bitmap = pasteIcon,
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(colors.textPrimary),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
            if (state.sending) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                        .height(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(36.dp),
                        color = colors.accent,
                        strokeWidth = 3.dp,
                    )
                }
            } else {
                Button(
                    onClick = onSignIn,
                    enabled = state.actionEnabled,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent,
                        disabledContainerColor = colors.divider,
                        disabledContentColor = colors.textSecondary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                        .height(48.dp),
                ) {
                    Text(text = stringResource(R.string.auth_signin).uppercase(), fontSize = 14.sp)
                }
            }
        }
    }
}
