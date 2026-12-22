package org.ocsigram.lite.ui.auth

fun sanitizePhone(raw: String): String {
    val plus = if (raw.trimStart().startsWith("+")) "+" else ""
    val digitsAndSeparators = raw.filter { it.isDigit() || it in setOf(' ', '(', ')', '-') }
    return plus + digitsAndSeparators.replace("+", "")
}

fun normalizePhone(raw: String): String =
    "+" + raw.filter(Char::isDigit)

fun isPhoneValid(raw: String): Boolean {
    val digitCount = raw.count(Char::isDigit)
    return digitCount in 5..15
}
