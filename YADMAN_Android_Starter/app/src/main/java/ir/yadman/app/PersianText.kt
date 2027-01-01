package ir.yadman.app

internal fun normalizePersian(value: String): String = value.lowercase()
    .replace('ي', 'ی')
    .replace('ك', 'ک')
    .replace("ۀ", "ه")
    .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
