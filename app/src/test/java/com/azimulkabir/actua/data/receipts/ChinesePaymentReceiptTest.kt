package com.azimulkabir.actua.data.receipts

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic Chinese payment and order screens (#1861); no real screenshots or names. */
class ChinesePaymentReceiptTest {
    private val today = LocalDate.of(2026, 11, 29)

    private fun parse(vararg rows: String, payees: List<String> = emptyList()) =
        ReceiptTextParser.parse(rows.toList(), decimalPlaces = 2, today = today, knownPayees = payees)

    /** A WeChat Pay style bill: the amount large with no label, then label and value rows. */
    private val billDetails = arrayOf(
        "17:05", "账单详情", "示例便利店", "-25.80", "当前状态 支付成功",
        "支付时间 2026年11月26日 17:05:12", "商品 示例商品", "商户全称 示例便利店有限公司",
        "支付方式 示例银行储蓄卡(1234)", "交易单号 4200001234567890123456789012", "商户单号 20261126170512000001",
    )

    @Test fun readsAnUnlabelledPaidAmountDateAndMerchantFromABill() {
        val receipt = parse(*billDetails)

        assertEquals(2580L, receipt.totalCents)
        assertEquals(LocalDate.of(2026, 11, 26), receipt.date)
        assertEquals("示例便利店有限公司", receipt.payee)
        assertEquals(listOf("示例银行储蓄卡(1234)"), receipt.paymentMethods)
    }

    @Test fun aWideDashBeforeTheUnlabelledAmountIsRead() {
        assertEquals(2580L, parse("示例便利店", "—25.80").totalCents)
        assertEquals(2580L, parse("示例便利店", "–25.80").totalCents)
    }

    @Test fun anExistingPayeeInTheMerchantNameIsUsed() {
        assertEquals("示例便利店", parse(*billDetails, payees = listOf("示例便利店", "示例")).payee)
    }

    @Test fun theAmountActuallyPaidBeatsOriginalPriceDiscountShippingAndOrderTotal() {
        val receipt = parse(
            "订单详情", "店铺：示例旗舰店", "商品总价 ¥128.00", "运费 ¥8.00", "优惠 -¥20.00", "立减 ¥5.00",
            "订单金额 ¥116.00", "实付款 ¥111.00", "下单时间 2026-11-20 09:30:00", "付款时间 2026-11-21 10:00:00",
        )

        assertEquals(11100L, receipt.totalCents)
        assertEquals("示例旗舰店", receipt.payee)
        assertEquals(LocalDate.of(2026, 11, 21), receipt.date)
    }

    @Test fun paidAmountWinsWhenDiscountSharesItsRow() {
        val rows = ReceiptLayout.rows(listOf(
            RecognizedLine("共优惠¥4.33", 0, 0, 200, 40),
            RecognizedLine("实付：¥24.57（免运费）", 700, 0, 1160, 40),
            RecognizedLine("合计拼单价", 0, 300, 250, 340),
            RecognizedLine("¥28.9", 1050, 300, 1160, 340),
            RecognizedLine("平台优惠", 0, 360, 200, 400),
            RecognizedLine("-¥4.33", 1030, 360, 1160, 400),
        ))

        assertEquals(2457L, ReceiptTextParser.parse(rows, decimalPlaces = 2, today = today).totalCents)
    }

    @Test fun paidAmountIsReadAfterAnythingToItsLeftOnTheRow() {
        assertEquals(8722L, parse("共减¥1.78 | 优惠解析 > 实付款¥87.22").totalCents)
        assertEquals(8722L, parse("示例商品 实付款 ¥87.22", "合计 ¥89.00").totalCents)
    }

    @Test fun anOrderTotalIsUsedWhenNothingSaysWhatWasPaid() {
        assertEquals(4250L, parse("合计 ￥42.50", "原价 ￥50.00").totalCents)
        assertEquals(9900L, parse("订单金额", "99.00元").totalCents)
    }

    @Test fun labelsAndValuesOnTheNextRowAreRead() {
        val receipt = parse("实付", "¥36.50", "交易时间", "2026/11/25 12:00", "交易对方", "美团")

        assertEquals(3650L, receipt.totalCents)
        assertEquals(LocalDate.of(2026, 11, 25), receipt.date)
        assertEquals("美团", receipt.payee)
    }

    @Test fun aLabelledWholeYuanAmountIsRead() {
        assertEquals(1200L, parse("支付金额 ¥12").totalCents)
        assertEquals(3000L, parse("付款金额 30元").totalCents)
    }

    @Test fun anUnclearOrUnlabelledAmountIsNotGuessed() {
        // Two different prominent amounts: neither is chosen.
        assertNull(parse("示例便利店", "-12.00", "-15.00").totalCents)
        // An amount after a discount label is not the paid amount.
        assertNull(parse("优惠", "-¥5.00").totalCents)
        // Order numbers and bare integers are not amounts.
        assertNull(parse("订单号 202611260001", "数量 2").totalCents)
    }

    @Test fun thePaymentDateBeatsTheOrderDate() {
        assertEquals(
            LocalDate.of(2026, 11, 22),
            parse("下单时间 2026-11-20 08:00", "支付时间 2026-11-22 08:05").date,
        )
        assertEquals(LocalDate.of(2026, 11, 20), parse("下单时间 2026-11-20 08:00").date)
    }

    @Test fun traditionalFormsOfLabelsAreRead() {
        // As read from a synthetic simplified screen, with 戶 for 户, and labels from a traditional-script app.
        val receipt = parse("商戶全称 示例便利店有限公司", "實付金額 NT$120.00", "付款時間 2026-11-24 18:00")

        assertEquals("示例便利店有限公司", receipt.payee)
        assertEquals(12000L, receipt.totalCents)
        assertEquals(LocalDate.of(2026, 11, 24), receipt.date)
    }

        @Test fun headingsAndStatusesAreNotMerchants() {
        assertNull(parse("账单详情", "支付成功", "-9.90").payee)
    }

    @Test fun payerAndPaymentMethodAreReadSeparatelyFromTheMerchant() {
        val receipt = parse("收款方 示例书店", "付款方: 示例甲", "付款方式: 示例银行信用卡 尾号5678", "实付 ¥58.00")

        assertEquals("示例书店", receipt.payee)
        assertEquals("示例甲", receipt.payer)
        assertEquals(listOf("示例银行信用卡 尾号5678"), receipt.paymentMethods)
    }

    @Test fun aBankCardUnderAPaymentChannelIsThePaymentMethod() {
        assertEquals(
            listOf("示例银行信用卡"),
            parse("实付: ¥16.13", "支付方式 多多支付", "示例银行信用卡(****)支付¥16.13", "支付时间 2026-11-26 09:00").paymentMethods,
        )
        assertEquals(
            listOf("示例银行储蓄卡(1234)"),
            parse("支付方式", "云闪付", "示例银行储蓄卡(1234)", "订单编号 123456").paymentMethods,
        )
    }

    @Test fun aPaymentChannelIsKeptWhenNoCardFollowsInTheSameBlock() {
        assertEquals(listOf("云闪付"), parse("支付方式 云闪付", "付款时间 2026-11-19 10:00").paymentMethods)
        assertEquals(listOf("云闪付"), parse("支付方式 云闪付", "订单编号 示例银行1234").paymentMethods)
        assertEquals(listOf("微信支付"), parse("支付方式 微信支付", "示例商品", "示例银行活动", "满减").paymentMethods)
    }

    @Test fun aCardInThePaymentMethodValueIsNotReplaced() {
        assertEquals(listOf("示例银行储蓄卡(1234)"), parse("支付方式 示例银行储蓄卡(1234)", "示例其他银行信用卡").paymentMethods)
    }

    @Test fun aCombinedPaymentListsEachFundingSource() {
        assertEquals(listOf("零钱", "示例银行(1234)"), parse("支付方式 零钱+示例银行(1234)").paymentMethods)
    }

    @Test fun chineseTaxAndItemsAreOfferedWithoutChangingThePaidTotal() {
        val receipt = parse(
            "店铺 示例超市", "示例苹果 x2 ¥12.00", "示例牛奶 ¥8.50", "示例面包 6.00元",
            "税额 ¥1.20", "合计 ¥26.50", "实付 ¥26.50",
        )

        assertEquals(2650L, receipt.totalCents)
        assertEquals(120L, receipt.taxCents)
        assertEquals(
            listOf(ReceiptItem("示例苹果 x2", 1200L), ReceiptItem("示例牛奶", 850L), ReceiptItem("示例面包", 600L)),
            receipt.items,
        )
    }

    @Test fun taxIdentifierRowsAreNotTax() {
        assertNull(parse("纳税人识别号 91110000000000000X", "税号 91110000000000000X", "实付 ¥10.00").taxCents)
    }

    @Test fun englishReceiptsAreUnchanged() {
        val receipt = parse("GREEN LEAF MARKET", "2026-11-02 14:31", "Milk 2.50", "Bread 3.00", "TOTAL 5.50")

        assertEquals("GREEN LEAF MARKET", receipt.payee)
        assertEquals(550L, receipt.totalCents)
        assertTrue(receipt.paymentMethods.isEmpty())
        assertNull(receipt.payer)
    }
}
