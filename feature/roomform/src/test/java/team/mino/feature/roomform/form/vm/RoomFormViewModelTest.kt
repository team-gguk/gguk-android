package team.mino.feature.roomform.form.vm

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Test
import team.mino.feature.roomform.form.model.RoomFormMode

class RoomFormViewModelTest {
    @Test
    fun `진입 인자로 만들기와 편집, 온보딩 여부가 갈린다`() {
        assertEquals(RoomFormMode.Create(isOnboarding = false), createViewModel().state.value.mode)
        assertEquals(
            RoomFormMode.Create(isOnboarding = true),
            createViewModel(isOnboarding = true).state.value.mode,
        )
        assertEquals(
            RoomFormMode.Edit(roomId = "room-1", isOnboarding = false),
            createViewModel(roomId = "room-1").state.value.mode,
        )
        assertEquals(
            RoomFormMode.Edit(roomId = "room-1", isOnboarding = true),
            createViewModel(roomId = "room-1", isOnboarding = true).state.value.mode,
        )
    }

    /** 진입 인자는 시작 라우트의 프로퍼티 이름으로 핸들에 들어 있다. */
    private fun createViewModel(
        roomId: String? = null,
        isOnboarding: Boolean = false,
    ): RoomFormViewModel =
        RoomFormViewModel(
            savedStateHandle = SavedStateHandle(mapOf("roomId" to roomId, "isOnboarding" to isOnboarding)),
        )
}
