package ru.radiationx.anilibria.ui.fragments.donation.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@Composable
fun DonationDetailScreen(
    content: List<DonationContentItem>,
    contentDialogs: List<DonationDialog>,
    dialogEvents: Flow<String>,
    onBackClick: () -> Unit,
    onButtonClick: (DonationContentButton) -> Unit,
    onDialogButtonClick: (DonationContentButton) -> Unit,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppComposeColors.current
    var dialogTag by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(dialogEvents) {
        dialogEvents.collect { tag -> dialogTag = tag }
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            ) {
                Text(text = cancelText, fontSize = 14.sp)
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
            onBackClick = {},
            onButtonClick = {},
            onDialogButtonClick = {},
            onLinkClick = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}
