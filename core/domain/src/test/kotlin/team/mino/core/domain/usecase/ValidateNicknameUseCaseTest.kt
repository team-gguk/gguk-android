package team.mino.core.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Normalizer

class ValidateNicknameUseCaseTest {
    private val validateNickname = ValidateNicknameUseCase()

    @Test
    fun `TS-012 한 글자 닉네임은 무효다`() {
        assertFalse(validateNickname("민"))
    }

    @Test
    fun `FR-002 두 글자 닉네임은 유효하다`() {
        assertTrue(validateNickname("민호"))
    }

    @Test
    fun `TS-024 한글 자모는 유효하다`() {
        assertTrue(validateNickname("ㄱㄱ"))
        assertTrue(validateNickname("ㅏㅣ"))
    }

    @Test
    fun `TS-024 영문과 숫자를 섞으면 유효하다`() {
        assertTrue(validateNickname("abc1"))
    }

    @Test
    fun `TS-024 숫자만 있어도 유효하다`() {
        assertTrue(validateNickname("12"))
    }

    @Test
    fun `TS-024 내부 공백은 유효하다`() {
        assertTrue(validateNickname("민 호"))
    }

    @Test
    fun `TS-013 특수문자가 섞이면 무효다`() {
        assertFalse(validateNickname("민호!"))
    }

    @Test
    fun `TS-013 이모지가 섞이면 무효다`() {
        assertFalse(validateNickname("민호🎉"))
    }

    @Test
    fun `TS-021 15자는 유효하다`() {
        assertTrue(validateNickname("가".repeat(15)))
    }

    @Test
    fun `TS-017 16자는 무효다`() {
        assertFalse(validateNickname("가".repeat(16)))
    }

    @Test
    fun `FR-002 내부 공백도 글자 수에 넣는다`() {
        assertTrue(validateNickname("가".repeat(7) + " " + "가".repeat(7)))
        assertFalse(validateNickname("가".repeat(7) + "  " + "가".repeat(7)))
    }

    @Test
    fun `EC-008 앞뒤 공백을 빼고 판정한다`() {
        assertTrue(validateNickname("  민호  "))
        assertTrue(validateNickname(" " + "가".repeat(15) + " "))
        assertFalse(validateNickname(" 민 "))
    }

    @Test
    fun `EC-009 공백만 입력하면 무효다`() {
        assertFalse(validateNickname("   "))
    }

    @Test
    fun `EC-010 빈 값은 무효다`() {
        assertFalse(validateNickname(""))
    }

    /** 분해형 한글은 한 글자가 코드 유닛 2~3개라, 정규화하지 않으면 문자와 길이 판정이 모두 어긋난다. */
    @Test
    fun `FR-002 분해형 한글을 완성형과 같게 판정한다`() {
        assertEquals(6, "민한".toDecomposed().length)

        assertFalse(validateNickname("민".toDecomposed()))
        assertTrue(validateNickname("민호".toDecomposed()))
        assertTrue(validateNickname("한".repeat(15).toDecomposed()))
        assertFalse(validateNickname("한".repeat(16).toDecomposed()))
    }

    private fun String.toDecomposed(): String = Normalizer.normalize(this, Normalizer.Form.NFD)
}
