package ir.yadman.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PersianTextTest {
    @Test
    fun normalizesArabicYehAndKaf() {
        assertEquals("کیف یاس", normalizePersian("كيف ياس"))
    }

    @Test
    fun removesArabicDiacritics() {
        assertEquals("سلام", normalizePersian("سَلامٌ"))
    }

    @Test
    fun normalizesPersianHehVariant() {
        assertEquals("خانه", normalizePersian("خانۀ"))
    }
}
