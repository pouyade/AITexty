package com.dpouya.messages.ml

import java.util.Locale
import kotlin.text.iterator

object TextPreprocessor {
    private val urlRegex = Regex("""(https?://\S+|www\.\S+)""", RegexOption.IGNORE_CASE)
    private val digitRegex = Regex("""\d+""")
    // Python training uses re.compile(r"[\w]{2,}", re.UNICODE).
    private val tokenRegex = Regex("""[\p{L}\p{N}_]{2,}""")

    private val digitMap = mapOf(
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9',
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9'
    )

    fun normalize(input: String): String {
        var text = input.lowercase(Locale.ROOT)
            .replace('ي', 'ی')
            .replace('ى', 'ی')
            .replace('ك', 'ک')

        text = buildString {
            for (ch in text) append(digitMap[ch] ?: ch)
        }

        text = urlRegex.replace(text, " urltoken ")
        text = digitRegex.replace(text, " numbertoken ")
        text = text.replace("ـ", "")
        // Remove Arabic diacritic marks (Unicode non-spacing marks).
        text = buildString {
            for (ch in text) {
                if (Character.getType(ch) != Character.NON_SPACING_MARK.toInt()) {
                    append(ch)
                }
            }
        }
        return text.replace('\u200c', ' ')
    }

    fun tokenize(input: String): List<String> =
        tokenRegex.findAll(normalize(input)).map { it.value }.toList()
}
