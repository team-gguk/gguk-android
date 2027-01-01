package team.mino.core.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test
import team.mino.core.domain.model.RoomDescriptionValidation

class ValidateRoomDescriptionUseCaseTest {
    private val validateRoomDescription = ValidateRoomDescriptionUseCase()

    @Test
    fun `비어 있어도 Valid다`() {
        assertEquals(RoomDescriptionValidation.Valid, validateRoomDescription(""))
    }

    @Test
    fun `30자까지 Valid다`() {
        assertEquals(RoomDescriptionValidation.Valid, validateRoomDescription("가".repeat(30)))
    }

    @Test
    fun `31자는 TooLong이다`() {
        assertEquals(RoomDescriptionValidation.TooLong, validateRoomDescription("가".repeat(31)))
    }

    @Test
    fun `공백도 글자로 센다`() {
        assertEquals(RoomDescriptionValidation.TooLong, validateRoomDescription(" ".repeat(31)))
    }

    @Test
    fun `이모지 묶음은 보이는 대로 한 글자로 센다`() {
        val family = "👨‍👩‍👧"
        assertEquals(RoomDescriptionValidation.Valid, validateRoomDescription(family.repeat(30)))
        assertEquals(RoomDescriptionValidation.TooLong, validateRoomDescription(family.repeat(31)))
    }
}
