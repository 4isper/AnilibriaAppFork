package ru.radiationx.anilibria.ui.fragments.auth.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.Flow
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.model.SocialAuthItemState
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    state: AuthScreenState,
    registrationEvent: Flow<Unit>,
    onSignIn: () -> Unit,
    onSkip: () -> Unit,
    onRegistrationClick: () -> Unit,
    onRegistrationToSiteClick: () -> Unit,
    onOpenSiteAccountClick: () -> Unit,
    onSocialClick: (SocialAuthItemState) -> Unit,
    onLoginChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    var login by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var showRegistration by rememberSaveable { mutableStateOf(false) }
    var pendingSocial by remember { mutableStateOf<SocialAuthItemState?>(null) }

    LaunchedEffect(registrationEvent) {
        registrationEvent.collect { showRegistration = true }
    }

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
            if (state.socialItems.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.auth_sign_with),
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(16.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(state.socialItems, key = { it.key }) { item ->
                        SocialAuthButton(item = item, onClick = { pendingSocial = item })
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.or),
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                )
                Spacer(Modifier.height(16.dp))
            }
            OutlinedTextField(
                value = login,
                onValueChange = { newLogin ->
                    login = newLogin
                    onLoginChange(newLogin)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                singleLine = true,
                label = { Text(stringResource(R.string.auth_login)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                colors = authFieldColors(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { newPassword ->
                    password = newPassword
                    onPasswordChange(newPassword)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                singleLine = true,
                label = { Text(stringResource(R.string.auth_password)) },
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    val eye = rememberDrawableBitmap(R.drawable.ic_eye, sizeDp = 24)
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.size(48.dp),
                    ) {
                        if (eye != null) {
                            Image(
                                bitmap = eye,
                                contentDescription = if (passwordVisible) "Скрыть пароль" else "Показать пароль",
                                colorFilter = ColorFilter.tint(colors.textSecondary),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                },
                colors = authFieldColors(),
            )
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                OutlinedButton(
                    onClick = onRegistrationClick,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text(text = "Регистрация".uppercase(), fontSize = 14.sp)
                }
                OutlinedButton(
                    onClick = onSkip,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, colors.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text(text = stringResource(R.string.auth_skip).uppercase(), fontSize = 14.sp)
                }
            }
        }
    }

    pendingSocial?.let { item ->
        AuthMessageSheet(
            message = "Обратите внимание, что в приложении возможна только авторизация, без регистрации аккаунта.\n\nЕсли ваши аккаунты не привязаны друг к другу, то зайдите в личный кабинет на сайте и привяжите их. ",
            onDismiss = { pendingSocial = null },
            buttons = listOf(
                "Продолжить" to {
                    pendingSocial = null
                    onSocialClick(item)
                },
                "Личный кабинет" to {
                    pendingSocial = null
                    onOpenSiteAccountClick()
                },
            ),
        )
    }

    if (showRegistration) {
        AuthMessageSheet(
            message = "Зарегистрировать аккаунт можно только на сайте.",
            onDismiss = { showRegistration = false },
            buttons = listOf(
                "Регистрация" to {
                    showRegistration = false
                    onRegistrationToSiteClick()
                },
                "Отмена" to { showRegistration = false },
            ),
        )
    }
}

@Composable
private fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalAppComposeColors.current.accent,
    unfocusedBorderColor = LocalAppComposeColors.current.outline,
    focusedLabelColor = LocalAppComposeColors.current.accent,
    unfocusedLabelColor = LocalAppComposeColors.current.textSecondary,
    cursorColor = LocalAppComposeColors.current.accent,
    focusedTextColor = LocalAppComposeColors.current.textPrimary,
    unfocusedTextColor = LocalAppComposeColors.current.textPrimary,
)

@Composable
private fun SocialAuthButton(
    item: SocialAuthItemState,
    onClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val color = item.colorRes?.let { colorResource(it) } ?: colors.textPrimary
    val icon = item.iconRes?.let { rememberDrawableBitmap(it, sizeDp = 18) }
    TextButton(onClick = onClick) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                colorFilter = ColorFilter.tint(color),
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = item.title.uppercase(),
            color = color,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthMessageSheet(
    message: String,
    onDismiss: () -> Unit,
    buttons: List<Pair<String, () -> Unit>>,
) {
    val colors = LocalAppComposeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Text(
            text = message,
            color = colors.textPrimary,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            buttons.forEach { (title, action) ->
                TextButton(onClick = action) {
                    Text(
                        text = title,
                        color = colors.accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
