package team.mino.feature.roomform.form.vm

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import team.mino.core.domain.model.RoomColor
import team.mino.core.domain.model.RoomDescriptionValidation
import team.mino.core.domain.model.RoomNameValidation
import team.mino.core.domain.usecase.ValidateRoomDescriptionUseCase
import team.mino.core.domain.usecase.ValidateRoomNameUseCase
import team.mino.feature.roomform.form.model.RoomFormMode

class RoomFormViewModelTest {
    // US1. 방 정보 입력

    @Test
    fun `처음 연 폼은 비어 있고 빨강이 선택돼 있으며 버튼이 꺼져 있다`() {
        val state = createViewModel().state.value

        assertEquals(RoomFormValues(name = "", description = "", color = RoomColor.RED), state.values)
        assertEquals(RoomNameValidation.Blank, state.nameValidation)
        assertFalse(state.isSubmitEnabled)
    }

    @Test
    fun `방 이름만 입력해도 버튼이 켜진다`() {
        val viewModel = createViewModel()

        viewModel.enterName("민호야 잘하자")

        assertEquals("민호야 잘하자", viewModel.state.value.values.name)
        assertTrue(viewModel.state.value.isSubmitEnabled)
    }

    @Test
    fun `방 이름은 2자와 15자에서 유효하고 1자와 16자에서 오류다`() {
        val viewModel = createViewModel()

        val validations =
            listOf(1, 2, 15, 16).map { length ->
                viewModel.enterName("가".repeat(length))
                viewModel.state.value.nameValidation
            }

        assertEquals(
            listOf(
                RoomNameValidation.Invalid,
                RoomNameValidation.Valid,
                RoomNameValidation.Valid,
                RoomNameValidation.Invalid,
            ),
            validations,
        )
    }

    @Test
    fun `상한을 넘긴 입력도 자르지 않는다`() {
        val viewModel = createViewModel()
        val longName = "가".repeat(20)
        val longDescription = "나".repeat(40)

        viewModel.enterName(longName)
        viewModel.enterDescription(longDescription)

        assertEquals(longName, viewModel.state.value.values.name)
        assertEquals(longDescription, viewModel.state.value.values.description)
    }

    @Test
    fun `방 이름을 모두 지우면 버튼이 다시 꺼지고 설명은 남는다`() {
        val viewModel = createViewModel()
        viewModel.enterName("민호야 잘하자")
        viewModel.enterDescription("팀 회식 장소 모음")

        viewModel.enterName("")

        assertEquals(RoomFormValues(description = "팀 회식 장소 모음"), viewModel.state.value.values)
        assertFalse(viewModel.state.value.isSubmitEnabled)
    }

    @Test
    fun `다른 색을 고르면 바뀌고 같은 색을 다시 골라도 해제되지 않는다`() {
        val viewModel = createViewModel()

        viewModel.processIntent(RoomFormIntent.ColorSelected(RoomColor.CYAN))
        assertEquals(RoomColor.CYAN, viewModel.state.value.values.color)

        viewModel.processIntent(RoomFormIntent.ColorSelected(RoomColor.CYAN))
        assertEquals(RoomColor.CYAN, viewModel.state.value.values.color)
    }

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

    // US2. 입력 오류 고치기

    @Test
    fun `방 이름이 오류이면 다른 입력을 채워도 버튼이 꺼져 있다`() {
        val viewModel = createViewModel()

        viewModel.enterName("민호야 잘하자^^")
        viewModel.enterDescription("팀 회식 장소 모음")
        viewModel.processIntent(RoomFormIntent.ColorSelected(RoomColor.CYAN))

        assertEquals(RoomNameValidation.Invalid, viewModel.state.value.nameValidation)
        assertFalse(viewModel.state.value.isSubmitEnabled)
    }

    @Test
    fun `방 이름의 오류를 고치면 버튼이 켜진다`() {
        val viewModel = createViewModel()
        viewModel.enterName("민호야 잘하자^^")

        viewModel.enterName("민호야 잘하자")

        assertEquals(RoomNameValidation.Valid, viewModel.state.value.nameValidation)
        assertTrue(viewModel.state.value.isSubmitEnabled)
    }

    @Test
    fun `방 이름이 공백뿐이면 오류가 아니고 버튼만 꺼져 있다`() {
        val viewModel = createViewModel()

        viewModel.enterName("   ")

        assertEquals(RoomNameValidation.Blank, viewModel.state.value.nameValidation)
        assertFalse(viewModel.state.value.isSubmitEnabled)
    }

    @Test
    fun `방 설명이 31자이면 버튼이 꺼지고 30자로 줄이면 켜진다`() {
        val viewModel = createViewModel()
        viewModel.enterName("민호야 잘하자")

        viewModel.enterDescription("가".repeat(31))
        assertEquals(RoomDescriptionValidation.TooLong, viewModel.state.value.descriptionValidation)
        assertFalse(viewModel.state.value.isSubmitEnabled)

        viewModel.enterDescription("가".repeat(30))
        assertEquals(RoomDescriptionValidation.Valid, viewModel.state.value.descriptionValidation)
        assertTrue(viewModel.state.value.isSubmitEnabled)
    }

    /** 진입 인자는 시작 라우트의 프로퍼티 이름으로 핸들에 들어 있다. */
    private fun createViewModel(
        roomId: String? = null,
        isOnboarding: Boolean = false,
    ): RoomFormViewModel =
        RoomFormViewModel(
            savedStateHandle = SavedStateHandle(mapOf("roomId" to roomId, "isOnboarding" to isOnboarding)),
            validateRoomName = ValidateRoomNameUseCase(),
            validateRoomDescription = ValidateRoomDescriptionUseCase(),
        )

    private fun RoomFormViewModel.enterName(value: String) = processIntent(RoomFormIntent.NameChanged(value))

    private fun RoomFormViewModel.enterDescription(value: String) =
        processIntent(RoomFormIntent.DescriptionChanged(value))
}
