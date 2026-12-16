package com.azimulkabir.actua.data.receipts

import com.azimulkabir.actua.ui.components.PastedAmount
import java.time.LocalDate

/**
 * Reads the labelled details of a Chinese payment or order screen (WeChat Pay, Alipay, Taobao, JD, Meituan
 * and the like): "实付 ¥12.50", "支付时间 2026-11-26 17:05", "商户全称 示例便利店", "支付方式 示例银行(1234)".
 * A label and its value are read from the same row or, when the label stands alone, from the next row.
 * Every value is a suggestion; anything unclear is left null.
 */
internal object ChinesePaymentText {
    // Amounts actually paid, then order totals. Original prices, discounts and shipping are never read as the paid amount.
    private val paidLabels = listOf("实付金额", "实付款", "实付", "实际支付", "实际付款", "支付金额", "付款金额")
    private val orderTotalLabels = listOf("订单金额", "订单总额", "合计", "总计")
    private val notPaidLabels = listOf(
        "原价", "商品总价", "优惠", "立减", "折扣", "红包", "运费", "配送费", "包装费", "税额", "税费", "增值税", "税金",
        "数量", "订单号", "交易单号", "商户单号", "订单编号",
    )
    private val paymentTimeLabels = listOf("支付时间", "付款时间", "交易时间", "成交时间")
    private val orderTimeLabels = listOf("下单时间", "创建时间", "订单时间")
    // In order of preference: a full legal name says more than a store label.
    private val merchantLabels = listOf("商户全称", "收款方全称", "交易对方", "收款方", "商户名称", "商家", "店铺", "商户")
    private val payerLabels = listOf("支付方", "付款方", "付款人")
    private val methodLabels = listOf("支付方式", "付款方式")
    internal val taxLabels = listOf("税额", "税费", "增值税", "税金")
    internal val totalWords = paidLabels + orderTotalLabels + listOf("小计", "商品总价")
    internal val notItemWords = notPaidLabels + paidLabels + orderTotalLabels + listOf(
        "小计", "支付", "付款", "收款", "商户", "交易", "时间", "方式", "退款", "积分", "账单", "状态",
    )

    private val allLabels = (paidLabels + orderTotalLabels + notPaidLabels + paymentTimeLabels + orderTimeLabels +
        merchantLabels + payerLabels + methodLabels + listOf("商品", "当前状态", "支付状态", "备注", "收单机构", "账单分类"))
        .distinct().sortedByDescending { it.length }

    /** Screen headings and statuses that are never a merchant. */
    private val headings = listOf(
        "账单详情", "交易详情", "订单详情", "支付详情", "付款详情", "支付成功", "付款成功", "交易成功", "已支付",
        "全部账单", "当前状态", "查看账单", "联系商家", "申请退款",
    )

    private val labelSeparators = charArrayOf(' ', ':', '：', '\t', '　')
    private val number = Regex("""\d[\d,]*(?:\.\d+)?""")
    private val chineseDate = Regex("""(\d{4})\s*[-/.年]\s*(\d{1,2})\s*[-/.月]\s*(\d{1,2})""")
    private val loneAmount = Regex("""^[-−–—+]?\s*[¥￥]?\s*(\d[\d,]*\.\d{1,2}|\d[\d,]*)\s*元?$""")
    private val cardLast4 = Regex("""[(（]\s*(\d{4})\s*[)）]|尾号\s*(\d{4})""")

    // Checks the script directly: Android 9's ICU regex rejects \p{IsHan}.
    fun hasChinese(rows: List<String>): Boolean = rows.any { row ->
        row.codePoints().anyMatch { Character.UnicodeScript.of(it) == Character.UnicodeScript.HAN }
    }

    /**
     * Traditional forms of the characters in the labels, mapped one to one onto the simplified ones. The Chinese
     * model can read a simplified label with a traditional character (户 as 戶), and Taiwan and Hong Kong apps
     * use traditional labels. Only labels are compared this way; values keep the characters that were read.
     */
    private val simplified = mapOf(
        '戶' to '户', '單' to '单', '號' to '号', '稅' to '税', '額' to '额', '時' to '时', '間' to '间',
        '實' to '实', '際' to '际', '總' to '总', '計' to '计', '訂' to '订', '價' to '价', '運' to '运',
        '費' to '费', '優' to '优', '減' to '减', '數' to '数', '帳' to '账', '賬' to '账', '詳' to '详',
        '狀' to '状', '態' to '态', '對' to '对', '舖' to '铺', '鋪' to '铺', '稱' to '称',
        '從' to '从', '幣' to '币', '贈' to '赠', '紅' to '红', '積' to '积', '貨' to '货',
    )

    private fun simplify(text: String): String = text.map { simplified[it] ?: it }.joinToString("")

    /** The longest known label [row] starts with, so "付款方式" is never read as "付款方". */
    private fun labelOf(row: String): String? = simplify(row).let { row -> allLabels.firstOrNull { row.startsWith(it) } }

    /** The value after each row labelled with one of [labels], in row order. */
    private fun values(rows: List<String>, labels: List<String>): List<Pair<String, String>> =
        rows.mapIndexedNotNull { index, row ->
            val label = labelOf(row)?.takeIf { it in labels } ?: return@mapIndexedNotNull null
            val inline = row.substring(label.length).trim(*labelSeparators)
            val value = inline.ifEmpty {
                rows.getOrNull(index + 1)?.takeIf { labelOf(it) == null }?.trim().orEmpty()
            }
            value.takeIf { it.isNotEmpty() }?.let { label to it }
        }

    /** The first value for the most preferred label in [labels] that has one. */
    private fun preferred(rows: List<String>, labels: List<String>): String? {
        val found = values(rows, labels)
        return labels.firstNotNullOfOrNull { label -> found.firstOrNull { it.first == label }?.second }
    }

    // --- Amount ------------------------------------------------------------------------------------------------

    fun paidCents(rows: List<String>, decimalPlaces: Int): Long? =
        inlinePaidCents(rows, decimalPlaces)
            ?: preferred(rows, paidLabels)?.let { amountIn(it, decimalPlaces) }
            ?: preferred(rows, orderTotalLabels)?.let { amountIn(it, decimalPlaces) }
            ?: unlabelledAmount(rows, decimalPlaces)

    /**
     * The amount right after a paid label anywhere in a row, so "共优惠¥4.33 实付：¥24.57" reads 24.57 although the
     * discount comes first on the same row. Only an amount directly after the label counts.
     */
    private fun inlinePaidCents(rows: List<String>, decimalPlaces: Int): Long? =
        paidLabels.firstNotNullOfOrNull { label ->
            val pattern = Regex(Regex.escape(label) + """[\s:：]*[¥￥]?\s*(\d[\d,]*(?:\.\d+)?)""")
            rows.firstNotNullOfOrNull { row ->
                pattern.find(simplify(row))?.let { match ->
                    PastedAmount.parseCents(match.groupValues[1].replace(",", ""), decimalPlaces)?.takeIf { it > 0 }
                }
            }
        }

    /**
     * The amount in a labelled value: the number next to ¥, ￥ or 元 when there is one, otherwise the only number
     * with decimals, otherwise the only number. A label makes a whole number such as "¥12" an amount.
     */
    internal fun amountIn(value: String, decimalPlaces: Int): Long? {
        val matches = number.findAll(value).toList()
        val marked = matches.filter { match ->
            val before = value.substring(0, match.range.first).trimEnd().lastOrNull()
            val after = value.substring(match.range.last + 1).trimStart().firstOrNull()
            before == '¥' || before == '￥' || after == '元'
        }
        val pick = marked.singleOrNull()
            ?: matches.filter { '.' in it.value }.singleOrNull()
            ?: matches.singleOrNull()
            ?: return null
        return PastedAmount.parseCents(pick.value.replace(",", ""), decimalPlaces)?.takeIf { it > 0 }
    }

    /**
     * A screen such as WeChat Pay's bill details shows the paid amount large with no label ("-12.50"). It is used
     * only when exactly one such amount is on the screen and it does not follow a price, discount or fee label.
     */
    private fun unlabelledAmount(rows: List<String>, decimalPlaces: Int): Long? {
        val amounts = rows.withIndex().mapNotNull { (index, row) ->
            val match = loneAmount.find(row.trim()) ?: return@mapNotNull null
            val marked = row.any { it in "¥￥元-−–—" }
            if (!marked) return@mapNotNull null
            if (rows.getOrNull(index - 1)?.let(::labelOf) in notPaidLabels) return@mapNotNull null
            PastedAmount.parseCents(match.groupValues[1].replace(",", ""), decimalPlaces)?.takeIf { it > 0 }
        }.distinct()
        return amounts.singleOrNull()
    }

    // --- Date --------------------------------------------------------------------------------------------------

    /** The payment date, else the order date, else the first Chinese-format date on the screen. */
    fun date(rows: List<String>, today: LocalDate): LocalDate? {
        fun parse(text: String?): LocalDate? = text?.let(chineseDate::find)?.let { match ->
            runCatching {
                LocalDate.of(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt())
            }.getOrNull()
        }?.takeIf { it <= today && it.year >= 2000 }
        return values(rows, paymentTimeLabels).firstNotNullOfOrNull { parse(it.second) }
            ?: values(rows, orderTimeLabels).firstNotNullOfOrNull { parse(it.second) }
            ?: rows.filter { '年' in it }.firstNotNullOfOrNull(::parse)
    }

    // --- Merchant, payer and payment method --------------------------------------------------------------------

    /** The labelled merchant or recipient; short names such as "美团" are kept. */
    fun merchant(rows: List<String>): String? = preferred(rows, merchantLabels)
        ?.trimEnd('>', '›', ' ')
        ?.takeIf { value -> value.count(Char::isLetter) >= 2 && headings.none { it in value } }
        ?.replace(Regex("""\s+"""), " ")
        ?.take(60)

    /** Whether [row] is a heading, status or label row that cannot be a merchant name. */
    fun isNotAPayee(row: String): Boolean = labelOf(row) != null || headings.any { it in row }

    fun payer(rows: List<String>): String? = preferred(rows, payerLabels)?.takeIf { value -> value.any(Char::isLetterOrDigit) }

    /** Payment channels and wallets: they say how the money moved, not which card or account funded it. */
    private val channelNames = listOf("多多支付", "云闪付", "支付宝", "微信支付", "京东支付", "美团支付", "抖音支付", "快手支付")

    /** A bank card such as "民生银行信用卡(****)": a bank name followed by a card type or digits, so "示例银行活动" is not one. */
    private val bankCard = run {
        val digits = """[(（]\s*[\d*＊xX\s]{0,4}\s*[)）]"""
        Regex("""[\u4e00-\u9fffA-Za-z]*?银行(?:(?:信用卡|储蓄卡|借记卡|银行卡)(?:$digits)?|$digits)""")
    }

    /** How many rows under a payment method label are searched for a card. */
    private const val CARD_LOOKAHEAD = 2

    /** The bank card named in the rows under the payment method value at [valueIndex], if any, without masked digits. */
    private fun cardBelow(rows: List<String>, valueIndex: Int): String? {
        for (index in valueIndex + 1..valueIndex + CARD_LOOKAHEAD) {
            val row = rows.getOrNull(index)?.trim() ?: return null
            if (labelOf(row) != null) return null
            val card = bankCard.find(row)?.value?.replace(Regex("""[(（][^\d)）]*[)）]"""), "")?.trim()
            if (!card.isNullOrEmpty()) return card
        }
        return null
    }

    /**
     * Each funding source: one per labelled row, and a combined payment such as "零钱+示例银行" splits into its
     * parts. "组合支付" (combined payment) without the parts stays one entry that names no single source.
     * A channel such as "多多支付" or "云闪付" is only a fallback: when a bank card is named on the rows under it
     * ("民生银行信用卡(****)支付¥16.13"), that card is the payment method instead.
     */
    fun paymentMethods(rows: List<String>): List<String> =
        rows.indices.flatMap { index ->
            val label = labelOf(rows[index])?.takeIf { it in methodLabels } ?: return@flatMap emptyList()
            val inline = rows[index].substring(label.length).trim(*labelSeparators)
            val valueIndex = if (inline.isNotEmpty()) index else index + 1
            val value = inline.ifEmpty { rows.getOrNull(valueIndex)?.takeIf { labelOf(it) == null }?.trim().orEmpty() }
            val parts = value.split('+', '＋', '、').map(String::trim).filter { it.isNotEmpty() }
            val card = cardBelow(rows, valueIndex).takeIf { parts.isNotEmpty() && parts.all { part -> part in channelNames } }
            if (card != null) listOf(card) else parts
        }.distinct()

    /** The card's last four digits in a payment method such as "示例银行储蓄卡(1234)" or "尾号1234". */
    fun cardLast4(method: String): String? =
        cardLast4.find(method)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }

    /** The method without its card digits and card type, e.g. "示例银行" from "示例银行储蓄卡(1234)". */
    fun fundingSourceName(method: String): String =
        cardLast4.replace(method, "")
            .replace(Regex("""储蓄卡|借记卡|信用卡|银行卡"""), "")
            .trim()
}
