package ru.radiationx.anilibria.ui.fragments.donation.detail

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ru.radiationx.anilibria.ui.compose.AppComposeTheme
import ru.radiationx.anilibria.ui.fragments.donation.yoomoney.DonationYooMoneyState
import ru.radiationx.data.entity.domain.donation.yoomoney.YooMoneyDialog

@RunWith(AndroidJUnit4::class)
class YooMoneySheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val state = DonationYooMoneyState(
        data = YooMoneyDialog(
            title = "Перевод на ЮMoney",
            help = "ЮMoney — бывший сервис Яндекс.Деньги",
            amounts = YooMoneyDialog.Amounts(
                title = "Сумма перевода",
                hint = "Своё значение",
                defaultValue = 100,
                items = listOf(100, 300, 500),
            ),
            paymentTypes = YooMoneyDialog.PaymentTypes(
                title = "Способ оплаты",
                selectedId = YooMoneyDialog.TYPE_ID_CARD,
                items = listOf(
                    YooMoneyDialog.PaymentType(YooMoneyDialog.TYPE_ID_ACCOUNT, "Кошелёк\nЮMoney"),
                    YooMoneyDialog.PaymentType(YooMoneyDialog.TYPE_ID_CARD, "Банковская\nкарта"),
                    YooMoneyDialog.PaymentType(YooMoneyDialog.TYPE_ID_MOBILE, "Баланс\nмобильного"),
                ),
            ),
            form = YooMoneyDialog.YooMoneyForm("receiver", "target", null, null),
            btDonateText = "Пожертвовать",
            btCancelText = "Отмена",
        ),
        selectedAmount = 100,
        selectedPaymentTypeId = YooMoneyDialog.TYPE_ID_CARD,
        acceptEnabled = true,
    )

    @Test
    fun showsFormAndHandlesCallbacks() {
        var cancelled = 0
        var accepted = 0
        var selectedAmount = 0
        var selectedType = ""
        composeRule.setContent {
            AppComposeTheme {
                YooMoneySheet(
                    state = state,
                    onDismiss = { cancelled++ },
                    onAmountSelect = { selectedAmount = it },
                    onCustomAmount = {},
                    onPaymentType = { selectedType = it },
                    onAccept = { accepted++ },
                )
            }
        }

        composeRule.onNodeWithText("Перевод на ЮMoney").assertIsDisplayed()
        composeRule.onNodeWithText("100 ₽").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(100, selectedAmount) }
        composeRule.onNodeWithText("Пожертвовать").assertIsDisplayed().assertIsEnabled().performClick()
        composeRule.runOnIdle { assertEquals(1, accepted) }
        composeRule.onNodeWithText("Отмена").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(1, cancelled) }
    }
}
