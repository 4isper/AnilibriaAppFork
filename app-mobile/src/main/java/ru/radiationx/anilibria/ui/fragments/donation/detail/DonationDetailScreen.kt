package ru.radiationx.anilibria.ui.fragments.donation.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.radiationx.anilibria.R
import ru.radiationx.anilibria.model.asDataColorRes
import ru.radiationx.anilibria.model.asDataIconRes
import ru.radiationx.anilibria.ui.compose.AlibriaToolbar
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.compose.LocalAppComposeColors
import ru.radiationx.anilibria.ui.compose.rememberDrawableBitmap
import ru.radiationx.data.entity.domain.donation.DonationContentButton
import ru.radiationx.data.entity.domain.donation.DonationContentCaption
import ru.radiationx.data.entity.domain.donation.DonationContentDivider
import ru.radiationx.data.entity.domain.donation.DonationContentHeader
import ru.radiationx.data.entity.domain.donation.DonationContentItem
import ru.radiationx.data.entity.domain.donation.DonationContentSection
import ru.radiationx.data.entity.domain.donation.DonationDialog
import ru.radiationx.data.entity.domain.donation.yoomoney.YooMoneyDialog
import ru.radiationx.anilibria.ui.fragments.donation.yoomoney.DonationYooMoneyState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@Composable
fun DonationDetailScreen(
    content: List<DonationContentItem>,
    contentDialogs: List<DonationDialog>,
    dialogEvents: Flow<String>,
    yooMoneyState: DonationYooMoneyState,
    yooMoneyEvents: Flow<Unit>,
    yooMoneyCloseEvents: Flow<Unit>,
    onBackClick: () -> Unit,
    onButtonClick: (DonationContentButton) -> Unit,
    onDialogButtonClick: (DonationContentButton) -> Unit,
    onYooMoneyAmountSelect: (Int) -> Unit,
    onYooMoneyCustomAmount: (Int?) -> Unit,
    onYooMoneyPaymentType: (String) -> Unit,
    onYooMoneyAccept: () -> Unit,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    var dialogTag by rememberSaveable { mutableStateOf<String?>(null) }
    var showYooMoney by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(dialogEvents) {
        dialogEvents.collect { tag -> dialogTag = tag }
    }
    LaunchedEffect(yooMoneyEvents) {
        yooMoneyEvents.collect { showYooMoney = true }
    }
    LaunchedEffect(yooMoneyCloseEvents) {
        yooMoneyCloseEvents.collect { showYooMoney = false }
    }
    val uriHandler = remember(onLinkClick) {
        object : UriHandler {
            override fun openUri(uri: String) = onLinkClick(uri)
        }
    }
    CompositionLocalProvider(LocalUriHandler provides uriHandler) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.surface)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = 72.dp,
                    end = 16.dp,
                    bottom = 16.dp,
                ),
            ) {
                itemsIndexed(
                    items = content,
                    key = { index, item -> "$index:${item.hashCode()}" },
                ) { _, item ->
                    DonationItem(
                        item = item,
                        onButtonClick = onButtonClick,
                    )
                }
            }
            AlibriaToolbar(
                onBackClick = onBackClick,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .background(colors.surface.copy(alpha = 0.95f)),
            )
        }
        val activeDialog = contentDialogs.firstOrNull { it.tag == dialogTag }
        if (activeDialog != null) {
            DonationDialogSheet(
                dialog = activeDialog,
                onDismiss = { dialogTag = null },
                onButtonClick = { button ->
                    dialogTag = null
                    onDialogButtonClick(button)
                },
            )
        }
        if (showYooMoney && yooMoneyState.data != null) {
            YooMoneySheet(
                state = yooMoneyState,
                onDismiss = { showYooMoney = false },
                onAmountSelect = onYooMoneyAmountSelect,
                onCustomAmount = onYooMoneyCustomAmount,
                onPaymentType = onYooMoneyPaymentType,
                onAccept = onYooMoneyAccept,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun YooMoneySheet(
    state: DonationYooMoneyState,
    onDismiss: () -> Unit,
    onAmountSelect: (Int) -> Unit,
    onCustomAmount: (Int?) -> Unit,
    onPaymentType: (String) -> Unit,
    onAccept: () -> Unit,
) {
    val data = state.data ?: return
    val colors = LocalAppComposeColors.current
    var customText by rememberSaveable { mutableStateOf(state.customAmount?.toString().orEmpty()) }
    var helpVisible by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            val help = data.help
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = help != null) { helpVisible = !helpVisible },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = data.title,
                    color = colors.textPrimary,
                    fontSize = 20.sp,
                    modifier = Modifier.weight(1f),
                )
                if (help != null) {
                    val helpIcon = rememberDrawableBitmap(R.drawable.ic_help_circle_outline, sizeDp = 24)
                    if (helpIcon != null) {
                        Image(
                            bitmap = helpIcon,
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(colors.textSecondary),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
            if (help != null && helpVisible) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = help,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
            data.amounts?.let { amounts ->
                Spacer(Modifier.height(16.dp))
                Text(text = amounts.title, color = colors.textSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                if (amounts.items.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        amounts.items.forEach { amount ->
                            AmountButton(
                                amount = amount,
                                selected = state.amountType == DonationYooMoneyState.AmountType.PRESET &&
                                    state.selectedAmount == amount,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    customText = ""
                                    onAmountSelect(amount)
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = customText,
                    onValueChange = { newValue ->
                        val digits = newValue.filter { it.isDigit() }.take(9)
                        customText = digits
                        onCustomAmount(digits.toIntOrNull())
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(amounts.hint) },
                    suffix = { Text("₽") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
            }
            val supportedTypes = listOf(
                Triple(YooMoneyDialog.TYPE_ID_ACCOUNT, R.drawable.ic_logo_yoomoney, 0),
                Triple(YooMoneyDialog.TYPE_ID_CARD, R.drawable.ic_credit_card_outline, 0),
                Triple(YooMoneyDialog.TYPE_ID_MOBILE, R.drawable.ic_cellphone, 0),
            )
            val availableTypes = data.paymentTypes.items.filter { type ->
                supportedTypes.any { it.first == type.id }
            }
            if (availableTypes.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text(text = data.paymentTypes.title, color = colors.textSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    availableTypes.forEach { type ->
                        val iconRes = supportedTypes.first { it.first == type.id }.second
                        TypeButton(
                            iconRes = iconRes,
                            selected = state.selectedPaymentTypeId == type.id,
                            modifier = Modifier.weight(1f),
                            onClick = { onPaymentType(type.id) },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    availableTypes.forEach { type ->
                        Text(
                            text = type.title,
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (state.sending) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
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
                    onClick = onAccept,
                    enabled = state.acceptEnabled,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent,
                        disabledContainerColor = colors.divider,
                        disabledContentColor = colors.textSecondary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text(text = data.btDonateText, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, colors.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(text = data.btCancelText.uppercase(), fontSize = 14.sp)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AmountButton(
    amount: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(4.dp),
        color = if (selected) colors.accent.copy(alpha = 0.12f) else Color.Transparent,
        border = BorderStroke(1.dp, if (selected) colors.accent else colors.outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "$amount ₽",
                color = if (selected) colors.accent else colors.textPrimary,
                fontSize = 14.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TypeButton(
    iconRes: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalAppComposeColors.current
    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(4.dp),
        color = if (selected) colors.accent.copy(alpha = 0.12f) else Color.Transparent,
        border = BorderStroke(1.dp, if (selected) colors.accent else colors.outline),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            val icon = rememberDrawableBitmap(iconRes, sizeDp = 24)
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(if (selected) colors.accent else colors.textPrimary),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DonationDialogSheet(
    dialog: DonationDialog,
    onDismiss: () -> Unit,
    onButtonClick: (DonationContentButton) -> Unit,
) {
    val colors = LocalAppComposeColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
        ) {
            itemsIndexed(
                items = dialog.content,
                key = { index, item -> "dialog_${index}:${item.hashCode()}" },
            ) { _, item ->
                DonationItem(item = item, onButtonClick = onButtonClick)
            }
        }
        val cancelText = dialog.cancelText
        if (cancelText != null) {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, colors.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            ) {
                Text(text = cancelText.uppercase(), fontSize = 14.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun DonationItem(
    item: DonationContentItem,
    onButtonClick: (DonationContentButton) -> Unit,
) {
    when (item) {
        is DonationContentButton -> DonationButton(item, onButtonClick)
        is DonationContentCaption -> DonationCaption(item)
        is DonationContentDivider -> Spacer(Modifier.height(item.height.dp))
        is DonationContentHeader -> DonationHeader(item)
        is DonationContentSection -> DonationSection(item)
    }
}

@Composable
private fun DonationHeader(item: DonationContentHeader) {
    Text(
        text = item.text,
        color = LocalAppComposeColors.current.textPrimary,
        fontSize = 24.sp,
        lineHeight = 32.sp,
    )
}

@Composable
private fun DonationSection(item: DonationContentSection) {
    val colors = LocalAppComposeColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        item.title?.let { title ->
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 20.sp,
                lineHeight = 28.sp,
            )
        }
        item.subtitle?.let { subtitle ->
            Text(
                text = remember(subtitle) { AnnotatedString.fromHtml(subtitle) },
                color = colors.textPrimary,
                fontSize = 16.sp,
                lineHeight = 24.sp,
            )
        }
    }
}

@Composable
private fun DonationCaption(item: DonationContentCaption) {
    Text(
        text = remember(item.text) { AnnotatedString.fromHtml(item.text) },
        color = LocalAppComposeColors.current.textPrimary,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    )
}

@Composable
private fun DonationButton(
    item: DonationContentButton,
    onButtonClick: (DonationContentButton) -> Unit,
) {
    val colors = LocalAppComposeColors.current
    val brandColor = item.brand?.asDataColorRes()?.let { colorResource(it) } ?: colors.accent
    val iconRes = item.icon?.asDataIconRes()
    val iconBitmap = iconRes?.let { rememberDrawableBitmap(it, sizeDp = 18) }
    OutlinedButton(
        onClick = { onButtonClick(item) },
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
        shape = RoundedCornerShape(4.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = brandColor),
        border = BorderStroke(1.dp, colors.outline),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap,
                contentDescription = null,
                colorFilter = ColorFilter.tint(brandColor),
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(16.dp))
        }
        Text(
            text = item.text,
            color = brandColor,
            fontSize = 14.sp,
            textAlign = TextAlign.Start,
            modifier = Modifier.weight(1f),
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 780)
@Composable
private fun DonationDetailScreenPreview() {
    AppComposeTheme {
        DonationDetailScreen(
            content = listOf(
                DonationContentHeader("AniLiberty – творческое объединение, занимающееся озвучиванием аниме"),
                DonationContentCaption("На данный момент все средства пойдут на поддержку сайта, онлайн плеера."),
                DonationContentDivider(16),
                DonationContentSection("Немного фактов", "Подробности — на <a href=\"https://aniliberty.top\">сайте</a>."),
                DonationContentButton(
                    tag = "patreon",
                    text = "Оформить подписку на Patreon",
                    link = null,
                    brand = "patreon",
                    icon = "patreon",
                ),
            ),
            contentDialogs = emptyList(),
            dialogEvents = emptyFlow(),
            yooMoneyState = DonationYooMoneyState(),
            yooMoneyEvents = emptyFlow(),
            yooMoneyCloseEvents = emptyFlow(),
            onBackClick = {},
            onButtonClick = {},
            onDialogButtonClick = {},
            onYooMoneyAmountSelect = {},
            onYooMoneyCustomAmount = {},
            onYooMoneyPaymentType = {},
            onYooMoneyAccept = {},
            onLinkClick = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}
