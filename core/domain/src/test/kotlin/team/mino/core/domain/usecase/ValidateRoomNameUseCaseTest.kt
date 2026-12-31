package team.mino.core.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test
import team.mino.core.domain.model.RoomNameValidation

class ValidateRoomNameUseCaseTest {
    private val validateRoomName = ValidateRoomNameUseCase()

    @Test
    fun `빈 문자열은 Blank다`() {
        assertEquals(RoomNameValidation.Blank, validateRoomName(""))
    }

    @Test
    fun `공백만 입력하면 Blank다`() {
        assertEquals(RoomNameValidation.Blank, validateRoomName("   "))
    }

    @Test
    fun `한 글자는 Invalid다`() {
        assertEquals(RoomNameValidation.Invalid, validateRoomName("민"))
    }

    @Test
    fun `두 글자부터 Valid다`() {
        assertEquals(RoomNameValidation.Valid, validateRoomName("민호"))
    }

    @Test
    fun `가운데 공백을 포함해 15자까지 Valid다`() {
        val fifteenChars = "민호야 잘하자 우리 함께가자"
        assertEquals(15, fifteenChars.length)
        assertEquals(RoomNameValidation.Valid, validateRoomName(fifteenChars))
    }

    @Test
    fun `16자는 Invalid다`() {
        assertEquals(RoomNameValidation.Invalid, validateRoomName("가".repeat(16)))
    }

    @Test
    fun `앞뒤 공백은 길이에 넣지 않는다`() {
        assertEquals(RoomNameValidation.Valid, validateRoomName("  ${"가".repeat(15)}  "))
        assertEquals(RoomNameValidation.Invalid, validateRoomName("  민  "))
    }

    @Test
    fun `한글과 공백으로 이루어진 이름은 Valid다`() {
        assertEquals(RoomNameValidation.Valid, validateRoomName("민호야 잘하자"))
    }

    @Test
    fun `영문과 숫자는 Valid다`() {
        assertEquals(RoomNameValidation.Valid, validateRoomName("MinoTeam"))
        assertEquals(RoomNameValidation.Valid, validateRoomName("12345"))
    }

    @Test
    fun `한글 자모는 Valid다`() {
        assertEquals(RoomNameValidation.Valid, validateRoomName("ㄱㄱ"))
        assertEquals(RoomNameValidation.Valid, validateRoomName("ㅏㅏ"))
        assertEquals(RoomNameValidation.Valid, validateRoomName("민호ㅇ"))
    }

    @Test
    fun `허용하지 않는 기호가 섞이면 Invalid다`() {
        assertEquals(RoomNameValidation.Invalid, validateRoomName("민호야 잘하자^^"))
    }

    @Test
    fun `이모지가 섞이면 Invalid다`() {
        assertEquals(RoomNameValidation.Invalid, validateRoomName("팀🎉"))
    }
}
