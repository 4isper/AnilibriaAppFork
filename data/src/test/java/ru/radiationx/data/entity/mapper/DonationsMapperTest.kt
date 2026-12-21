package ru.radiationx.data.entity.mapper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import ru.radiationx.data.entity.domain.donation.DonationCard
import ru.radiationx.data.entity.domain.donation.DonationContentButton
import ru.radiationx.data.entity.domain.donation.DonationContentCaption
import ru.radiationx.data.entity.domain.donation.DonationContentDivider
import ru.radiationx.data.entity.domain.donation.DonationContentHeader
import ru.radiationx.data.entity.domain.donation.DonationContentSection
import ru.radiationx.data.entity.domain.donation.DonationDialog
import ru.radiationx.data.entity.domain.donation.yoomoney.YooMoneyDialog
import ru.radiationx.data.entity.response.donation.DonationCardResponse
import ru.radiationx.data.entity.response.donation.DonationCardsResponse
import ru.radiationx.data.entity.response.donation.DonationContentItemResponse
import ru.radiationx.data.entity.response.donation.DonationDetailResponse
import ru.radiationx.data.entity.response.donation.DonationInfoResponse
import ru.radiationx.data.entity.response.donation.content.DonationContentButtonResponse
import ru.radiationx.data.entity.response.donation.content.DonationContentCaptionResponse
import ru.radiationx.data.entity.response.donation.content.DonationContentDividerResponse
import ru.radiationx.data.entity.response.donation.content.DonationContentHeaderResponse
import ru.radiationx.data.entity.response.donation.content.DonationContentSectionResponse
import ru.radiationx.data.entity.response.donation.content_data.DonationDialogResponse
import ru.radiationx.data.entity.response.donation.content_data.YooMoneyDialogResponse

class DonationsMapperTest {

    private fun item(
        type: String? = null,
        header: DonationContentHeaderResponse? = null,
        caption: DonationContentCaptionResponse? = null,
        section: DonationContentSectionResponse? = null,
        button: DonationContentButtonResponse? = null,
        divider: DonationContentDividerResponse? = null,
    ) = DonationContentItemResponse(type, header, caption, section, button, divider)

    private fun yooMoneyResponse(amounts: YooMoneyDialogResponse.Amounts? = null) =
        YooMoneyDialogResponse(
            title = "ЮMoney",
            help = "Помощь",
            amounts = amounts,
            paymentTypes = YooMoneyDialogResponse.PaymentTypes(
                title = "Способ оплаты",
                selectedId = "card",
                items = listOf(
                    YooMoneyDialogResponse.PaymentType("card", "Карта"),
                    YooMoneyDialogResponse.PaymentType("account", "Счёт"),
                ),
            ),
            form = YooMoneyDialogResponse.YooMoneyForm(
                receiver = "410000",
                target = "target",
                shortDesc = "Короткое описание",
                label = "label",
            ),
            btDonateText = "Перевести",
            btCancelText = "Отмена",
        )

    @Test
    fun `full donation info maps cards, all content types, dialog and yoomoney`() {
        val content = listOf(
            item(type = "header", header = DonationContentHeaderResponse("Заголовок")),
            item(type = "caption", caption = DonationContentCaptionResponse("Подпись")),
            item(type = "section", section = DonationContentSectionResponse("Раздел", "Подраздел")),
            item(
                type = "button",
                button = DonationContentButtonResponse("tag", "Кнопка", "https://pay", "yoomoney", "icon"),
            ),
            item(type = "divider", divider = DonationContentDividerResponse(16)),
            item(type = "unknown"),
            item(type = null),
        )
        val response = DonationInfoResponse(
            cards = DonationCardsResponse(
                newDonations = DonationCardResponse("Новый сбор", "Подробности"),
                release = DonationCardResponse("Сбор релиза", null),
            ),
            detail = DonationDetailResponse(
                content = content,
                yooMoneyDialog = yooMoneyResponse(
                    amounts = YooMoneyDialogResponse.Amounts(
                        title = "Сумма",
                        hint = "Подсказка",
                        defaultValue = 100,
                        items = listOf(50, 100, 200),
                    )
                ),
                contentDialogs = listOf(
                    DonationDialogResponse(
                        tag = "dialog-tag",
                        content = listOf(item(type = "caption", caption = DonationContentCaptionResponse("В диалоге"))),
                        cancelText = "Закрыть",
                    )
                ),
            ),
        )

        val info = response.toDomain()

        assertEquals(DonationCard("Новый сбор", "Подробности"), info.cardNewDonations)
        assertEquals(DonationCard("Сбор релиза", null), info.cardRelease)
        assertEquals(
            listOf(
                DonationContentHeader("Заголовок"),
                DonationContentCaption("Подпись"),
                DonationContentSection("Раздел", "Подраздел"),
                DonationContentButton("tag", "Кнопка", "https://pay", "yoomoney", "icon"),
                DonationContentDivider(16),
            ),
            info.detailContent
        )
        assertEquals(
            listOf(
                DonationDialog(
                    tag = "dialog-tag",
                    content = listOf(DonationContentCaption("В диалоге")),
                    cancelText = "Закрыть",
                )
            ),
            info.contentDialogs
        )
        val yooMoney = requireNotNull(info.yooMoneyDialog)
        assertEquals("ЮMoney", yooMoney.title)
        assertEquals("Помощь", yooMoney.help)
        assertEquals(
            YooMoneyDialog.Amounts("Сумма", "Подсказка", 100, listOf(50, 100, 200)),
            yooMoney.amounts
        )
        assertEquals(
            YooMoneyDialog.PaymentTypes(
                title = "Способ оплаты",
                selectedId = "card",
                items = listOf(
                    YooMoneyDialog.PaymentType("card", "Карта"),
                    YooMoneyDialog.PaymentType("account", "Счёт"),
                ),
            ),
            yooMoney.paymentTypes
        )
        assertEquals(
            YooMoneyDialog.YooMoneyForm("410000", "target", "Короткое описание", "label"),
            yooMoney.form
        )
        assertEquals("Перевести", yooMoney.btDonateText)
        assertEquals("Отмена", yooMoney.btCancelText)
    }

    @Test
    fun `optional donation parts may be missing`() {
        val response = DonationInfoResponse(
            cards = DonationCardsResponse(newDonations = null, release = null),
            detail = DonationDetailResponse(
                content = emptyList(),
                yooMoneyDialog = yooMoneyResponse(amounts = null).copy(help = null),
                contentDialogs = emptyList(),
            ),
        )

        val info = response.toDomain()

        assertNull(info.cardNewDonations)
        assertNull(info.cardRelease)
        assertEquals(emptyList<Any>(), info.detailContent)
        assertEquals(emptyList<Any>(), info.contentDialogs)
        assertNull(info.yooMoneyDialog?.amounts)
        assertNull(info.yooMoneyDialog?.help)
    }

    @Test
    fun `missing payload for known content type fails fast`() {
        val broken = item(type = "button", button = null)
        assertThrows(IllegalArgumentException::class.java) {
            broken.toDomain()
        }
    }
}
