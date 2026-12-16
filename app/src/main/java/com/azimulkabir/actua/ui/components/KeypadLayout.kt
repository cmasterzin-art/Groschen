package com.azimulkabir.actua.ui.components

/** Which way the amount keypad orders its digit keys. */
enum class KeypadLayout(val stored: String) {
    /** 7-8-9 on the top row, like a calculator. */
    Calculator("calculator"),

    /** 1-2-3 on the top row, like the phone dialer. */
    Phone("phone");

    companion object {
        fun fromStored(value: String?): KeypadLayout = entries.firstOrNull { it.stored == value } ?: Calculator
    }
}

/** The pad's key rows for [layout]. Only the digit columns differ; operators and actions keep their places. */
internal fun calculatorPadRows(layout: KeypadLayout, withPaste: Boolean): List<List<String>> {
    val digits = when (layout) {
        KeypadLayout.Calculator -> listOf(listOf("7", "8", "9"), listOf("4", "5", "6"), listOf("1", "2", "3"))
        KeypadLayout.Phone -> listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
    }
    val operators = listOf(listOf("×", "÷"), listOf("+", "−"), listOf("⌫", "="))
    val last = if (withPaste) listOf(".", "0", "±", PASTE_KEY, "✓") else listOf(".", "0", "±", "✓")
    return digits.zip(operators) { d, o -> d + o } + listOf(last)
}
