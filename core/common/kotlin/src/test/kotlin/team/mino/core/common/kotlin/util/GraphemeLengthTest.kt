package team.mino.core.common.kotlin.util

import org.junit.Assert.assertEquals
import org.junit.Test

class GraphemeLengthTest {
    @Test
    fun `빈 문자열은 0이다`() {
        assertEquals(0, "".graphemeLength())
    }

    @Test
    fun `한글과 공백은 한 글자씩 센다`() {
        assertEquals(10, "팀 회식 장소 모음".graphemeLength())
    }

    @Test
    fun `서로게이트 쌍 이모지는 한 글자로 센다`() {
        assertEquals(7, "팀 회식 🍺🍻".graphemeLength())
    }

    @Test
    fun `ZWJ로 이어진 이모지는 한 글자로 센다`() {
        assertEquals(3, "👨‍👩‍👧👨‍👩‍👧👨‍👩‍👧".graphemeLength())
    }

    @Test
    fun `국기와 피부색 이모지는 한 글자로 센다`() {
        assertEquals(1, "🇰🇷".graphemeLength())
        assertEquals(1, "👍🏻".graphemeLength())
    }

    @Test
    fun `결합 문자는 앞 글자와 묶어 센다`() {
        assertEquals(1, "e\u0301".graphemeLength())
        assertEquals(1, "\u1100\u1161\u11A8".graphemeLength())
    }

    @Test
    fun `여러 스레드에서 동시에 세도 값이 섞이지 않는다`() {
        val texts = List(200) { index -> "🍺".repeat(index) }

        val lengths = texts.parallelStream().map { it.graphemeLength() }.toList()

        assertEquals(List(200) { it }, lengths)
    }
}
