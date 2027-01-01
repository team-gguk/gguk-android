@file:OptIn(ExperimentalCoroutinesApi::class)

package team.mino.feature.roomform.form.vm

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import team.mino.core.domain.model.RoomColor
import team.mino.core.domain.model.RoomDescriptionValidation
import team.mino.core.domain.model.RoomDraft
import team.mino.core.domain.model.RoomNameValidation
import team.mino.core.domain.usecase.ValidateRoomDescriptionUseCase
import team.mino.core.domain.usecase.ValidateRoomNameUseCase
import team.mino.core.errorhandling.MinoDomainException
import team.mino.core.errorhandling.UncaughtErrorHandler
import team.mino.feature.roomform.fake.FakeRoomRepository
import team.mino.feature.roomform.fake.testRoom
import team.mino.feature.roomform.form.model.RoomFormDialog
import team.mino.feature.roomform.form.model.RoomFormMode
import java.io.IOException

class RoomFormViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val roomRepository = FakeRoomRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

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

    // US3. 만들기

    @Test
    fun `버튼을 누르면 확인창만 뜨고 취소하면 입력이 그대로 남는다`() {
        val viewModel = createFilledViewModel()
        val values = viewModel.state.value.values

        viewModel.processIntent(RoomFormIntent.SubmitClicked)
        assertEquals(RoomFormDialog.Save, viewModel.state.value.dialog)

        viewModel.processIntent(RoomFormIntent.DialogDismissed)
        assertNull(viewModel.state.value.dialog)
        assertEquals(values, viewModel.state.value.values)
        assertEquals(emptyList<RoomDraft>(), roomRepository.createdDrafts)
    }

    @Test
    fun `버튼이 꺼져 있으면 눌러도 확인창이 뜨지 않는다`() {
        val viewModel = createViewModel()

        viewModel.processIntent(RoomFormIntent.SubmitClicked)

        assertNull(viewModel.state.value.dialog)
    }

    @Test
    fun `확인하면 이름의 앞뒤 공백을 빼고 입력한 대로 만든 뒤 끝낸다`() =
        runTest(dispatcher) {
            val viewModel = createViewModel()
            val sideEffects = collect(viewModel.sideEffect)
            viewModel.enterName(" 민호야 잘하자 ")
            viewModel.enterDescription("팀 회식 장소 모음")
            viewModel.processIntent(RoomFormIntent.ColorSelected(RoomColor.CYAN))

            viewModel.submitAndConfirm()

            assertEquals(
                listOf(RoomDraft(name = "민호야 잘하자", description = "팀 회식 장소 모음", color = RoomColor.CYAN)),
                roomRepository.createdDrafts,
            )
            assertEquals(listOf(RoomFormSideEffect.Finish(RoomFormOutcome.Created("new-room"))), sideEffects)
        }

    @Test
    fun `저장하기를 여러 번 눌러도 방은 하나만 만든다`() {
        val gate = CompletableDeferred<Unit>()
        roomRepository.gate = gate
        val viewModel = createFilledViewModel()

        viewModel.submitAndConfirm()
        viewModel.processIntent(RoomFormIntent.SaveConfirmed)
        gate.complete(Unit)
        viewModel.processIntent(RoomFormIntent.SaveConfirmed)

        assertEquals(1, roomRepository.createdDrafts.size)
    }

    @Test
    fun `진행 표시는 1초가 지나야 보이고 확인창은 그대로 떠 있다`() =
        runTest(dispatcher) {
            roomRepository.gate = CompletableDeferred()
            val viewModel = createFilledViewModel()

            viewModel.submitAndConfirm()
            advanceTimeBy(999)
            runCurrent()
            assertTrue(viewModel.state.value.isSubmitting)
            assertFalse(viewModel.state.value.isProgressVisible)

            advanceTimeBy(1)
            runCurrent()
            assertTrue(viewModel.state.value.isProgressVisible)
            assertEquals(RoomFormDialog.Save, viewModel.state.value.dialog)
        }

    @Test
    fun `만드는 동안에는 뒤로가기와 취소, 입력을 처리하지 않는다`() =
        runTest(dispatcher) {
            roomRepository.gate = CompletableDeferred()
            val viewModel = createFilledViewModel()
            val sideEffects = collect(viewModel.sideEffect)
            viewModel.submitAndConfirm()
            val submitting = viewModel.state.value

            viewModel.processIntent(RoomFormIntent.BackClicked)
            viewModel.processIntent(RoomFormIntent.DialogDismissed)
            viewModel.processIntent(RoomFormIntent.SkipClicked)
            viewModel.enterName("다른 이름")

            assertEquals(submitting, viewModel.state.value)
            assertEquals(emptyList<RoomFormSideEffect>(), sideEffects)
        }

    @Test
    fun `만들지 못하면 확인창을 닫고 입력을 남기며 다시 만들 수 있다`() =
        runTest(dispatcher) {
            val gate = CompletableDeferred<Unit>()
            roomRepository.gate = gate
            roomRepository.createFailure = NetworkFailure
            val viewModel = createFilledViewModel()
            val sideEffects = collect(viewModel.sideEffect)
            val errors = collect(viewModel.domainErrors)
            val beforeSubmit = viewModel.state.value

            viewModel.submitAndConfirm()
            advanceTimeBy(1_500)
            gate.complete(Unit)

            assertEquals(beforeSubmit, viewModel.state.value)
            assertEquals(listOf<MinoDomainException>(NetworkFailure), errors)
            assertEquals(emptyList<RoomFormSideEffect>(), sideEffects)

            roomRepository.createFailure = null
            viewModel.submitAndConfirm()
            assertEquals(listOf(RoomFormSideEffect.Finish(RoomFormOutcome.Created("new-room"))), sideEffects)
        }

    @Test
    fun `1초 안에 실패하면 진행 표시가 나중에 켜지지 않는다`() =
        runTest(dispatcher) {
            roomRepository.createFailure = NetworkFailure
            val viewModel = createFilledViewModel()

            viewModel.submitAndConfirm()
            advanceTimeBy(2_000)

            assertFalse(viewModel.state.value.isProgressVisible)
        }

    @Test
    fun `예상하지 못한 오류가 나면 막은 상태를 풀고 공통 통로로 알린다`() =
        runTest(dispatcher) {
            val bug = IllegalStateException("bug")
            roomRepository.createFailure = bug
            roomRepository.updateFailure = bug
            val create = createFilledViewModel()
            val edit = createViewModel(roomId = "room-1").apply { enterName("다른 이름") }

            listOf(create, edit).forEach { viewModel ->
                val errors = collect(viewModel.domainErrors)
                val gate = CompletableDeferred<Unit>()
                roomRepository.gate = gate
                val beforeSubmit = viewModel.state.value

                viewModel.submitAndConfirm()
                advanceTimeBy(1_500)
                assertTrue(viewModel.state.value.isProgressVisible)
                gate.complete(Unit)

                assertEquals(beforeSubmit, viewModel.state.value)
                assertSame(bug, UncaughtErrorHandler.errors.first())
                assertEquals(emptyList<MinoDomainException>(), errors)
            }
        }

    // US4. 편집

    @Test
    fun `편집은 불러온 값으로 채우고 그 전에는 폼을 보이지 않는다`() {
        val gate = CompletableDeferred<Unit>()
        roomRepository.gate = gate
        roomRepository.room = testRoom(name = "야호", description = "야호호", color = RoomColor.RED)
        val viewModel = createViewModel(roomId = "room-1")

        assertTrue(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.isFormReady)

        gate.complete(Unit)

        val loaded = RoomFormValues(name = "야호", description = "야호호", color = RoomColor.RED)
        assertTrue(viewModel.state.value.isFormReady)
        assertEquals(loaded, viewModel.state.value.values)
        assertEquals(loaded, viewModel.state.value.initial)
        assertEquals(listOf("room-1"), roomRepository.requestedRoomIds)
    }

    @Test
    fun `불러오지 못하면 폼을 보이지 않고 다시 시도하면 채운다`() {
        roomRepository.getFailure = NetworkFailure
        val viewModel = createViewModel(roomId = "room-1")

        assertEquals(NetworkFailure, viewModel.state.value.loadError)
        assertFalse(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.isFormReady)

        roomRepository.getFailure = null
        viewModel.processIntent(RoomFormIntent.RetryLoadClicked)

        assertTrue(viewModel.state.value.isFormReady)
        assertEquals("민호야 잘하자", viewModel.state.value.values.name)
    }

    @Test
    fun `다시 시도를 여러 번 눌러도 한 번만 불러온다`() {
        roomRepository.getFailure = NetworkFailure
        val viewModel = createViewModel(roomId = "room-1")
        roomRepository.gate = CompletableDeferred()

        viewModel.processIntent(RoomFormIntent.RetryLoadClicked)
        viewModel.processIntent(RoomFormIntent.RetryLoadClicked)

        assertEquals(2, roomRepository.requestedRoomIds.size)
    }

    @Test
    fun `방 상세의 편집은 고친 것이 있을 때만 버튼이 켜진다`() {
        val viewModel = createViewModel(roomId = "room-1")
        assertFalse(viewModel.state.value.isSubmitEnabled)

        viewModel.enterName("민호야 더 잘하자")
        assertTrue(viewModel.state.value.isSubmitEnabled)

        viewModel.enterName("민호야 잘하자")
        assertFalse(viewModel.state.value.isSubmitEnabled)

        viewModel.enterName("")
        assertFalse(viewModel.state.value.isSubmitEnabled)
    }

    @Test
    fun `편집은 확인창 없이 그 방을 고치고 끝낸다`() =
        runTest(dispatcher) {
            listOf(false, true).forEach { isOnboarding ->
                roomRepository.updatedDrafts.clear()
                val viewModel = createViewModel(roomId = "room-1", isOnboarding = isOnboarding)
                val sideEffects = collect(viewModel.sideEffect)
                viewModel.enterName("민호야 더 잘하자")

                viewModel.processIntent(RoomFormIntent.SubmitClicked)

                assertNull(viewModel.state.value.dialog)
                assertEquals(
                    listOf(
                        "room-1" to
                            RoomDraft(
                                name = "민호야 더 잘하자",
                                description = "팀 회식 장소 모음",
                                color = RoomColor.CYAN,
                            ),
                    ),
                    roomRepository.updatedDrafts,
                )
                assertEquals(listOf(RoomFormSideEffect.Finish(RoomFormOutcome.Updated("room-1"))), sideEffects)
            }
            assertEquals(emptyList<RoomDraft>(), roomRepository.createdDrafts)
        }

    @Test
    fun `온보딩의 재편집은 고친 것이 없으면 요청 없이 끝낸다`() =
        runTest(dispatcher) {
            val viewModel = createViewModel(roomId = "room-1", isOnboarding = true)
            val sideEffects = collect(viewModel.sideEffect)
            assertTrue(viewModel.state.value.isSubmitEnabled)

            viewModel.processIntent(RoomFormIntent.SubmitClicked)

            assertEquals(emptyList<Pair<String, RoomDraft>>(), roomRepository.updatedDrafts)
            assertEquals(listOf(RoomFormSideEffect.Finish(RoomFormOutcome.Updated("room-1"))), sideEffects)
        }

    @Test
    fun `편집을 저장하지 못하면 고친 값을 남기고 다시 저장할 수 있다`() =
        runTest(dispatcher) {
            roomRepository.updateFailure = NetworkFailure
            val viewModel = createViewModel(roomId = "room-1")
            val sideEffects = collect(viewModel.sideEffect)
            val errors = collect(viewModel.domainErrors)
            viewModel.enterName("민호야 더 잘하자")
            val beforeSubmit = viewModel.state.value

            viewModel.processIntent(RoomFormIntent.SubmitClicked)
            assertEquals(beforeSubmit, viewModel.state.value)
            assertEquals(listOf<MinoDomainException>(NetworkFailure), errors)

            roomRepository.updateFailure = null
            viewModel.processIntent(RoomFormIntent.SubmitClicked)
            assertEquals(listOf(RoomFormSideEffect.Finish(RoomFormOutcome.Updated("room-1"))), sideEffects)
        }

    @Test
    fun `이름이 1자인 예전 방은 오류로 열리고 고쳐야 저장할 수 있다`() {
        roomRepository.room = testRoom(name = "방")
        val viewModel = createViewModel(roomId = "room-1")

        assertEquals(RoomNameValidation.Invalid, viewModel.state.value.nameValidation)
        assertFalse(viewModel.state.value.isSubmitEnabled)

        viewModel.enterName("방방")
        assertTrue(viewModel.state.value.isSubmitEnabled)
    }

    @Test
    fun `회색인 예전 방은 색을 고르지 않고 저장하면 회색을 유지한다`() {
        roomRepository.room = testRoom(color = RoomColor.GRAY)
        val viewModel = createViewModel(roomId = "room-1")
        assertEquals(RoomColor.GRAY, viewModel.state.value.values.color)

        viewModel.enterName("민호야 더 잘하자")
        viewModel.processIntent(RoomFormIntent.SubmitClicked)

        assertEquals(listOf(RoomColor.GRAY), roomRepository.updatedDrafts.map { (_, draft) -> draft.color })
    }

    // US5. 나가기

    @Test
    fun `바뀐 것이 없으면 뒤로 갈 때 바로 끝낸다`() =
        runTest(dispatcher) {
            val create = createViewModel()
            val edit = createViewModel(roomId = "room-1")

            listOf(create, edit).forEach { viewModel ->
                val sideEffects = collect(viewModel.sideEffect)

                viewModel.processIntent(RoomFormIntent.BackClicked)

                assertNull(viewModel.state.value.dialog)
                assertEquals(listOf(RoomFormSideEffect.Finish(RoomFormOutcome.Cancelled)), sideEffects)
            }
        }

    @Test
    fun `바뀐 것이 있으면 만들기와 편집에 맞는 확인창을 띄운다`() =
        runTest(dispatcher) {
            val expectedDialogs =
                mapOf(
                    createViewModel() to RoomFormDialog.ExitCreate,
                    createViewModel(roomId = "room-1") to RoomFormDialog.ExitEdit,
                )

            expectedDialogs.forEach { (viewModel, dialog) ->
                val sideEffects = collect(viewModel.sideEffect)
                viewModel.enterName("다른 이름")

                viewModel.processIntent(RoomFormIntent.BackClicked)

                assertEquals(dialog, viewModel.state.value.dialog)
                assertEquals(emptyList<RoomFormSideEffect>(), sideEffects)
            }
        }

    @Test
    fun `색만 바꿔도 확인창을 띄우고 모두 되돌리면 바로 끝낸다`() =
        runTest(dispatcher) {
            val viewModel = createViewModel()
            val sideEffects = collect(viewModel.sideEffect)

            viewModel.processIntent(RoomFormIntent.ColorSelected(RoomColor.CYAN))
            viewModel.processIntent(RoomFormIntent.BackClicked)
            assertEquals(RoomFormDialog.ExitCreate, viewModel.state.value.dialog)
            viewModel.processIntent(RoomFormIntent.DialogDismissed)

            viewModel.processIntent(RoomFormIntent.ColorSelected(RoomColor.RED))
            viewModel.processIntent(RoomFormIntent.BackClicked)
            assertNull(viewModel.state.value.dialog)
            assertEquals(listOf(RoomFormSideEffect.Finish(RoomFormOutcome.Cancelled)), sideEffects)
        }

    @Test
    fun `편집에서 이름을 지워 버튼이 꺼져 있어도 확인창을 띄운다`() {
        val viewModel = createViewModel(roomId = "room-1")
        viewModel.enterName("")

        viewModel.processIntent(RoomFormIntent.BackClicked)

        assertFalse(viewModel.state.value.isSubmitEnabled)
        assertEquals(RoomFormDialog.ExitEdit, viewModel.state.value.dialog)
    }

    @Test
    fun `확인창이 떠 있을 때의 뒤로가기는 확인창만 닫는다`() =
        runTest(dispatcher) {
            val viewModel = createFilledViewModel()
            val sideEffects = collect(viewModel.sideEffect)
            val values = viewModel.state.value.values

            listOf(RoomFormIntent.SubmitClicked, RoomFormIntent.BackClicked).forEach { open ->
                viewModel.processIntent(open)
                viewModel.processIntent(RoomFormIntent.BackClicked)

                assertNull(viewModel.state.value.dialog)
            }
            assertEquals(values, viewModel.state.value.values)
            assertEquals(emptyList<RoomFormSideEffect>(), sideEffects)
        }

    @Test
    fun `나가기를 누르면 저장하지 않고 취소로 끝낸다`() =
        runTest(dispatcher) {
            val create = createFilledViewModel()
            val edit = createViewModel(roomId = "room-1").apply { enterName("다른 이름") }

            listOf(create, edit).forEach { viewModel ->
                val sideEffects = collect(viewModel.sideEffect)
                viewModel.processIntent(RoomFormIntent.BackClicked)

                viewModel.processIntent(RoomFormIntent.ExitConfirmed)

                assertEquals(listOf(RoomFormSideEffect.Finish(RoomFormOutcome.Cancelled)), sideEffects)
            }
            assertEquals(emptyList<RoomDraft>(), roomRepository.createdDrafts)
            assertEquals(emptyList<Pair<String, RoomDraft>>(), roomRepository.updatedDrafts)
        }

    @Test
    fun `온보딩의 뒤로가기는 입력을 둔 채 앱을 백그라운드로 보낸다`() =
        runTest(dispatcher) {
            val create = createViewModel(isOnboarding = true)
            val edit = createViewModel(roomId = "room-1", isOnboarding = true)

            listOf(create, edit).forEach { viewModel ->
                val sideEffects = collect(viewModel.sideEffect)
                viewModel.enterName("다른 이름")
                val before = viewModel.state.value

                viewModel.processIntent(RoomFormIntent.BackClicked)

                assertEquals(before, viewModel.state.value)
                assertEquals(listOf<RoomFormSideEffect>(RoomFormSideEffect.MoveToBackground), sideEffects)
            }
        }

    @Test
    fun `온보딩에서 저장 확인창이 떠 있으면 뒤로가기는 확인창만 닫는다`() =
        runTest(dispatcher) {
            val viewModel = createViewModel(isOnboarding = true)
            val sideEffects = collect(viewModel.sideEffect)
            viewModel.enterName("민호야 잘하자")
            viewModel.processIntent(RoomFormIntent.SubmitClicked)

            viewModel.processIntent(RoomFormIntent.BackClicked)

            assertNull(viewModel.state.value.dialog)
            assertEquals(emptyList<RoomFormSideEffect>(), sideEffects)
        }

    @Test
    fun `건너뛰면 방을 만들지 않고 끝낸다`() =
        runTest(dispatcher) {
            val viewModel = createViewModel(isOnboarding = true)
            val sideEffects = collect(viewModel.sideEffect)
            viewModel.enterName("민호야 잘하자")

            viewModel.processIntent(RoomFormIntent.SkipClicked)

            assertEquals(listOf(RoomFormSideEffect.Finish(RoomFormOutcome.Skipped)), sideEffects)
            assertEquals(emptyList<RoomDraft>(), roomRepository.createdDrafts)
        }

    private fun createFilledViewModel(): RoomFormViewModel =
        createViewModel().apply {
            enterName("민호야 잘하자")
            enterDescription("팀 회식 장소 모음")
        }

    private fun RoomFormViewModel.submitAndConfirm() {
        processIntent(RoomFormIntent.SubmitClicked)
        processIntent(RoomFormIntent.SaveConfirmed)
    }

    private fun <T> TestScope.collect(flow: Flow<T>): List<T> {
        val values = mutableListOf<T>()
        backgroundScope.launch { flow.collect { values += it } }
        return values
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
            roomRepository = roomRepository,
        )

    private fun RoomFormViewModel.enterName(value: String) = processIntent(RoomFormIntent.NameChanged(value))

    private fun RoomFormViewModel.enterDescription(value: String) =
        processIntent(RoomFormIntent.DescriptionChanged(value))
}

private val NetworkFailure = MinoDomainException.Network(IOException())
