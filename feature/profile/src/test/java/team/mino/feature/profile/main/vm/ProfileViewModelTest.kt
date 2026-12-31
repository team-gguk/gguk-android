package team.mino.feature.profile.main.vm

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import team.mino.core.domain.model.Profile
import team.mino.core.domain.model.ProfileAvatar
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.usecase.SaveProfileUseCase
import team.mino.core.domain.usecase.ValidateNicknameUseCase
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.profile.fake.FakeProfileRepository
import team.mino.feature.profile.fake.FakeSessionRepository
import team.mino.feature.profile.main.model.ProfileEntryPoint
import java.io.IOException

/**
 * 프로필 설정 화면의 인텐트 처리를 판정한다.
 *
 * 계약은 `contracts/profile-screen-contract.md`가 소유하고, 상태의 필드·파생 값은 `data-model.md` §4가 소유한다.
 *
 * 온보딩과 마이페이지의 동작이 갈리므로 [createViewModel]에 진입 경로를 넘겨 나눠 본다. 경로와 무관한 케이스는
 * 저장된 값이 없는 온보딩으로 연다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    private val profileRepository = FakeProfileRepository()
    private val sessionRepository = FakeSessionRepository()
    private val validateNickname = ValidateNicknameUseCase()

    @Before
    fun setUp() {
        // viewModelScope가 Main에서 돌아 인텐트 처리가 즉시 실행되도록 한다.
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /** TS-001. 비활성인 저장은 눌러도 아무 일도 일어나지 않는다(UX-004, 화면 계약 §2). */
    @Test
    fun `진입 직후에는 저장과 지우기가 비활성이고 저장을 눌러도 요청하지 않는다`() =
        runTest {
            val viewModel = createViewModel()
            assertFalse(viewModel.state.value.isSaveEnabled)
            assertFalse(viewModel.state.value.isClearEnabled)

            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceUntilIdle()

            assertEquals(0, profileRepository.saveCallCount)
            assertFalse(viewModel.state.value.isSaving)
        }

    /** TS-002. 아바타를 고르지 않은 것은 저장을 막지 않는다(FR-004). */
    @Test
    fun `아바타를 고르지 않아도 닉네임이 유효해지면 저장이 활성된다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))

            val state = viewModel.state.value
            assertEquals("민호", state.nickname)
            assertEquals(ProfileAvatar.Default, state.avatar)
            assertTrue(state.isNicknameValid)
            assertTrue(state.isSaveEnabled)
        }

    @Test
    fun `아바타는 단일 선택이라 이전 선택을 교체한다`() =
        runTest {
            val viewModel = createViewModel()
            val first = ProfileAvatar.Person3
            val second = ProfileAvatar.Person7

            viewModel.processIntent(ProfileIntent.AvatarSelected(first))
            viewModel.processIntent(ProfileIntent.AvatarSelected(second))

            val state = viewModel.state.value
            assertEquals(second, state.avatar)
        }

    /** 성공한 뒤에도 `isSaving`이 남아야 화면이 닫히는 동안 다시 저장되지 않는다(화면 계약 §4의 3). */
    @Test
    fun `저장에 성공하면 SaveCompleted를 발행하고 저장 중 상태를 유지해 다시 저장하지 않는다`() =
        runTest {
            val viewModel = createViewModel()
            val sideEffects = collectSideEffects(viewModel)
            val avatar = ProfileAvatar.Person5

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.AvatarSelected(avatar))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceUntilIdle()

            assertEquals(Profile(nickname = "민호", avatar = avatar), profileRepository.savedProfile)
            assertEquals(listOf(ProfileSideEffect.SaveCompleted), sideEffects)
            assertTrue(viewModel.state.value.isSaving)

            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceUntilIdle()

            assertEquals(1, profileRepository.saveCallCount)
            assertEquals(listOf(ProfileSideEffect.SaveCompleted), sideEffects)
        }

    /** 등록할지 수정할지는 캐시가 아니라 화면을 연 경로가 정한다(FR-007, 화면 계약 §4). */
    @Test
    fun `온보딩에서 저장하면 프로필을 등록한다`() =
        runTest {
            val viewModel = createViewModel(ProfileEntryPoint.Onboarding)

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.AvatarSelected(ProfileAvatar.Person5))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceUntilIdle()

            assertEquals(1, profileRepository.registerCallCount)
            assertEquals(0, profileRepository.updateCallCount)
            assertEquals(Profile(nickname = "민호", avatar = ProfileAvatar.Person5), profileRepository.savedProfile)
        }

    @Test
    fun `마이페이지에서 저장하면 프로필을 수정한다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호짱"))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceUntilIdle()

            assertEquals(0, profileRepository.registerCallCount)
            assertEquals(1, profileRepository.updateCallCount)
            assertEquals(Profile(nickname = "민호짱", avatar = ProfileAvatar.Person5), profileRepository.savedProfile)
        }

    /**
     * 아바타는 선택 입력이라 고르지 않아도 저장된다. 그때 나가는 값은 **선택 12종 밖의 기본 아바타**다
     * (FR-015 · EC-002 · TS-023).
     *
     * [ProfileAvatar.Default]와만 비교해서는 판정이 서지 않는다 — 기본값이 어느 항목을 가리키는지는
     * 도메인이 언제든 옮길 수 있어, 12종 중 하나를 보내는 구현도 그 비교를 통과할 수 있다. 그래서 나간 값이
     * 목록 12종에 **속하지 않는다**는 것을 함께 본다.
     */
    @Test
    fun `아바타를 고르지 않고 저장하면 선택 12종이 아닌 기본 아바타가 나간다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            assertEquals(ProfileAvatar.Default, viewModel.state.value.avatar)

            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceUntilIdle()

            val saved = requireNotNull(profileRepository.savedProfile)
            assertEquals(ProfileAvatar.Default, saved.avatar)
            assertFalse(ProfileAvatar.selectable.contains(saved.avatar))
        }

    /** EC-004, UX-003. */
    @Test
    fun `저장 중에 다시 누른 저장은 요청을 만들지 않는다`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            profileRepository.saveGate = gate
            val viewModel = createViewModel()
            val sideEffects = collectSideEffects(viewModel)

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            assertTrue(viewModel.state.value.isSaving)

            viewModel.processIntent(ProfileIntent.SaveClicked)
            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(1, profileRepository.saveCallCount)
            assertEquals(listOf(ProfileSideEffect.SaveCompleted), sideEffects)
        }

    /** EC-004, UX-003. */
    @Test
    fun `저장 중에 누른 지우기는 입력을 지우지 않는다`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            profileRepository.saveGate = gate
            val viewModel = createViewModel()
            val avatar = ProfileAvatar.Person5

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.AvatarSelected(avatar))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            assertTrue(viewModel.state.value.isSaving)

            viewModel.processIntent(ProfileIntent.ClearClicked)

            val state = viewModel.state.value
            assertEquals("민호", state.nickname)
            assertEquals(avatar, state.avatar)
            assertTrue(state.isNicknameValid)

            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(Profile(nickname = "민호", avatar = avatar), profileRepository.savedProfile)
        }

    /** UX-003. 1초 안에 끝나는 저장에서 진행 표시가 깜빡이지 않아야 한다. */
    @Test
    fun `저장이 1초를 넘겨야 진행 표시가 보인다`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            profileRepository.saveGate = gate
            val viewModel = createViewModel()

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            assertFalse(viewModel.state.value.isSaveProgressVisible)

            advanceTimeBy(SAVE_PROGRESS_DELAY_MILLIS - 1)
            assertTrue(viewModel.state.value.isSaving)
            assertFalse(viewModel.state.value.isSaveProgressVisible)

            advanceTimeBy(2)
            assertTrue(viewModel.state.value.isSaving)
            assertTrue(viewModel.state.value.isSaveProgressVisible)

            gate.complete(Unit)
            advanceUntilIdle()
        }

    /** 성공한 뒤에도 `isSaving`은 켜져 있으므로, 진행 표시가 그 값만 보고 뒤늦게 켜지지 않는지 본다(UX-003). */
    @Test
    fun `1초 안에 저장에 성공하면 그 뒤로도 진행 표시가 보이지 않는다`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            profileRepository.saveGate = gate
            val viewModel = createViewModel()

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceTimeBy(SAVE_PROGRESS_DELAY_MILLIS / 2)
            gate.complete(Unit)
            advanceTimeBy(SAVE_PROGRESS_DELAY_MILLIS * 2)

            assertEquals(1, profileRepository.saveCallCount)
            assertFalse(viewModel.state.value.isSaveProgressVisible)
        }

    /** 화면 계약 §4의 4. */
    @Test
    fun `진행 표시가 보인 뒤 저장에 실패하면 저장 중 상태와 진행 표시가 함께 꺼진다`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            profileRepository.saveGate = gate
            profileRepository.saveFailure = MinoDomainException.Network(IOException("저장 실패"))
            val viewModel = createViewModel()

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceTimeBy(SAVE_PROGRESS_DELAY_MILLIS + 1)
            assertTrue(viewModel.state.value.isSaveProgressVisible)

            gate.complete(Unit)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.isSaving)
            assertFalse(viewModel.state.value.isSaveProgressVisible)
        }

    /** TS-006, FR-012. */
    @Test
    fun `저장에 실패하면 입력이 남고 다시 저장할 수 있다`() =
        runTest {
            val failure = MinoDomainException.Network(IOException("저장 실패"))
            profileRepository.saveFailure = failure
            val viewModel = createViewModel()
            val sideEffects = collectSideEffects(viewModel)
            val domainErrors = collectDomainErrors(viewModel)
            val avatar = ProfileAvatar.Person5

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.AvatarSelected(avatar))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals("민호", state.nickname)
            assertEquals(avatar, state.avatar)
            assertFalse(state.isSaving)
            assertFalse(state.isSaveProgressVisible)
            assertTrue(state.isSaveEnabled)
            assertTrue(sideEffects.isEmpty())
            assertEquals(1, domainErrors.size)
            assertSame(failure, domainErrors.first())

            profileRepository.saveFailure = null
            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceUntilIdle()

            assertEquals(2, profileRepository.saveCallCount)
            assertEquals(Profile(nickname = "민호", avatar = avatar), profileRepository.savedProfile)
            assertEquals(listOf(ProfileSideEffect.SaveCompleted), sideEffects)
        }

    /** TS-028, FR-020. 백그라운드로 보낼 뿐이라 돌아왔을 때 입력이 그대로 보여야 한다(EC-001). */
    @Test
    fun `온보딩에서 뒤로가기를 누르면 입력을 남긴 채 앱을 백그라운드로 보낸다`() =
        runTest {
            val viewModel = createViewModel(ProfileEntryPoint.Onboarding)
            val sideEffects = collectSideEffects(viewModel)
            val avatar = ProfileAvatar.Person5
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.AvatarSelected(avatar))

            viewModel.processIntent(ProfileIntent.BackClicked)
            advanceUntilIdle()

            assertEquals(listOf(ProfileSideEffect.MoveToBackground), sideEffects)
            assertEquals("민호", viewModel.state.value.nickname)
            assertEquals(avatar, viewModel.state.value.avatar)
        }

    /** TS-028. 저장 중에 무시하는 다른 인텐트와 달리 온보딩의 뒤로가기는 처리한다(화면 계약 §2). */
    @Test
    fun `온보딩에서는 저장 중에 뒤로가기를 눌러도 백그라운드로 보내고 저장을 이어 간다`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            profileRepository.saveGate = gate
            val viewModel = createViewModel(ProfileEntryPoint.Onboarding)
            val sideEffects = collectSideEffects(viewModel)
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            assertTrue(viewModel.state.value.isSaving)

            viewModel.processIntent(ProfileIntent.BackClicked)

            assertEquals(listOf(ProfileSideEffect.MoveToBackground), sideEffects)
            assertTrue(viewModel.state.value.isSaving)

            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(1, profileRepository.saveCallCount)
            assertEquals(
                listOf(ProfileSideEffect.MoveToBackground, ProfileSideEffect.SaveCompleted),
                sideEffects,
            )
        }

    /** TS-009, FR-013. */
    @Test
    fun `마이페이지에서 고치지 않고 뒤로가기를 누르면 저장하지 않고 바로 닫는다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            val sideEffects = collectSideEffects(viewModel)
            advanceUntilIdle()

            viewModel.processIntent(ProfileIntent.BackClicked)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.isLeaveDialogVisible)
            assertEquals(listOf(ProfileSideEffect.Close), sideEffects)
            assertEquals(0, profileRepository.saveCallCount)
            assertEquals(SAVED_PROFILE, profileRepository.savedProfile)
        }

    /** FR-013. 고친 적이 있는지가 아니라 지금 저장된 값과 다른지로 가른다. */
    @Test
    fun `마이페이지에서 고쳤다가 되돌리고 뒤로가기를 누르면 확인 없이 닫는다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            val sideEffects = collectSideEffects(viewModel)
            advanceUntilIdle()
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호짱"))
            viewModel.processIntent(ProfileIntent.NicknameChanged(SAVED_PROFILE.nickname))

            viewModel.processIntent(ProfileIntent.BackClicked)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.isLeaveDialogVisible)
            assertEquals(listOf(ProfileSideEffect.Close), sideEffects)
        }

    /** TS-030, EC-005, FR-013. */
    @Test
    fun `마이페이지에서 닉네임을 고치고 뒤로가기를 누르면 닫지 않고 취소 확인창을 연다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            val sideEffects = collectSideEffects(viewModel)
            advanceUntilIdle()
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호짱"))
            assertFalse(viewModel.state.value.isLeaveDialogVisible)

            viewModel.processIntent(ProfileIntent.BackClicked)
            advanceUntilIdle()

            assertTrue(viewModel.state.value.isLeaveDialogVisible)
            assertEquals("민호짱", viewModel.state.value.nickname)
            assertTrue(sideEffects.isEmpty())
        }

    /** FR-013. 아바타도 바꾼 내용이다. */
    @Test
    fun `마이페이지에서 아바타만 바꾸고 뒤로가기를 눌러도 취소 확인창을 연다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            val sideEffects = collectSideEffects(viewModel)
            advanceUntilIdle()
            viewModel.processIntent(ProfileIntent.AvatarSelected(ProfileAvatar.Person7))

            viewModel.processIntent(ProfileIntent.BackClicked)
            advanceUntilIdle()

            assertTrue(viewModel.state.value.isLeaveDialogVisible)
            assertTrue(sideEffects.isEmpty())
        }

    /** TS-030의 취소. 남은 내용은 여전히 바꾼 내용이라 다시 뒤로 가면 또 확인한다. */
    @Test
    fun `취소 확인창에서 취소하면 창만 닫히고 고친 내용이 남는다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            val sideEffects = collectSideEffects(viewModel)
            advanceUntilIdle()
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호짱"))
            viewModel.processIntent(ProfileIntent.AvatarSelected(ProfileAvatar.Person7))
            viewModel.processIntent(ProfileIntent.BackClicked)
            assertTrue(viewModel.state.value.isLeaveDialogVisible)

            viewModel.processIntent(ProfileIntent.LeaveDismissed)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertFalse(state.isLeaveDialogVisible)
            assertEquals("민호짱", state.nickname)
            assertEquals(ProfileAvatar.Person7, state.avatar)
            assertTrue(state.isSaveEnabled)
            assertTrue(sideEffects.isEmpty())

            viewModel.processIntent(ProfileIntent.BackClicked)
            assertTrue(viewModel.state.value.isLeaveDialogVisible)
        }

    /** TS-030의 나가기. */
    @Test
    fun `취소 확인창에서 나가면 저장하지 않고 닫는다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            val sideEffects = collectSideEffects(viewModel)
            advanceUntilIdle()
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호짱"))
            viewModel.processIntent(ProfileIntent.BackClicked)
            assertTrue(viewModel.state.value.isLeaveDialogVisible)

            viewModel.processIntent(ProfileIntent.LeaveConfirmed)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.isLeaveDialogVisible)
            assertEquals(listOf(ProfileSideEffect.Close), sideEffects)
            assertEquals(0, profileRepository.saveCallCount)
            assertEquals(SAVED_PROFILE, profileRepository.savedProfile)
        }

    /** EC-017. 닉네임이 비어 저장할 수 없어도 저장된 값과는 다르다. */
    @Test
    fun `지우기를 누른 뒤 뒤로가기를 누르면 취소 확인창을 열고 저장된 프로필은 그대로다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            val sideEffects = collectSideEffects(viewModel)
            advanceUntilIdle()
            viewModel.processIntent(ProfileIntent.ClearClicked)

            viewModel.processIntent(ProfileIntent.BackClicked)
            advanceUntilIdle()

            assertTrue(viewModel.state.value.isLeaveDialogVisible)
            assertTrue(sideEffects.isEmpty())
            assertEquals(0, profileRepository.saveCallCount)
            assertEquals(SAVED_PROFILE, profileRepository.savedProfile)
        }

    /** EC-020, UX-003. 확인창도 열지 않고, 저장의 결과만 화면을 닫는다. */
    @Test
    fun `마이페이지에서 저장 중에 누른 뒤로가기는 무시되고 저장이 끝나면 완료만 알린다`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            profileRepository.givenProfile(SAVED_PROFILE)
            profileRepository.saveGate = gate
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            val sideEffects = collectSideEffects(viewModel)
            advanceUntilIdle()
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호짱"))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            assertTrue(viewModel.state.value.isSaving)

            viewModel.processIntent(ProfileIntent.BackClicked)

            assertFalse(viewModel.state.value.isLeaveDialogVisible)
            assertTrue(sideEffects.isEmpty())

            gate.complete(Unit)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.isLeaveDialogVisible)
            assertEquals(1, profileRepository.saveCallCount)
            assertEquals(listOf(ProfileSideEffect.SaveCompleted), sideEffects)
        }

    /** EC-020. 저장 중에 누른 뒤로가기가 실패한 뒤에 뒤늦게 처리되지 않는지도 함께 본다. */
    @Test
    fun `마이페이지에서 저장에 실패하면 화면에 남아 다시 뒤로 갈 수 있다`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            profileRepository.givenProfile(SAVED_PROFILE)
            profileRepository.saveGate = gate
            profileRepository.saveFailure = MinoDomainException.Network(IOException("저장 실패"))
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            val sideEffects = collectSideEffects(viewModel)
            advanceUntilIdle()
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호짱"))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            viewModel.processIntent(ProfileIntent.BackClicked)

            gate.complete(Unit)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.isSaving)
            assertFalse(viewModel.state.value.isLeaveDialogVisible)
            assertTrue(sideEffects.isEmpty())

            viewModel.processIntent(ProfileIntent.BackClicked)
            assertTrue(viewModel.state.value.isLeaveDialogVisible)

            viewModel.processIntent(ProfileIntent.LeaveConfirmed)
            advanceUntilIdle()
            assertEquals(listOf(ProfileSideEffect.Close), sideEffects)
        }

    /** TS-008, FR-006. 채운 값은 사용자의 입력이 아니므로 오류 표시로 이어지지 않는다. */
    @Test
    fun `마이페이지로 들어오면 저장된 닉네임과 아바타가 채워지고 손댄 것으로 치지 않는다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)

            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals(SAVED_PROFILE.nickname, state.nickname)
            assertEquals(SAVED_PROFILE.avatar, state.avatar)
            assertTrue(state.isNicknameValid)
            assertFalse(state.isNicknameTouched)
            assertFalse(state.isNicknameErrorVisible)
        }

    /** 저장된 아바타가 기본 아바타면 목록에서는 아무것도 선택하지 않은 상태로 둔다(FR-006). */
    @Test
    fun `기본 아바타로 저장된 프로필을 채우면 고르지 않은 상태가 된다`() =
        runTest {
            profileRepository.givenProfile(Profile(nickname = "민호", avatar = ProfileAvatar.Default))

            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals("민호", state.nickname)
            assertEquals(ProfileAvatar.Default, state.avatar)
            assertFalse(ProfileAvatar.selectable.contains(state.avatar))
            assertTrue(state.isNicknameValid)
        }

    /** 온보딩의 폼은 언제나 빈 채로 시작한다(화면 계약 §5). 캐시에 값이 있어도, 뒤늦게 생겨도 읽지 않는다. */
    @Test
    fun `온보딩은 캐시를 읽지 않아 저장된 값이 있어도 빈 채로 열리고 갱신도 요청하지 않는다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)

            val viewModel = createViewModel(ProfileEntryPoint.Onboarding)
            advanceUntilIdle()
            profileRepository.givenProfile(NEW_PROFILE)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals("", state.nickname)
            assertEquals(ProfileAvatar.Default, state.avatar)
            assertFalse(state.isSaveEnabled)
            assertEquals(0, profileRepository.refreshCallCount)
        }

    /** TS-031, EC-006, FR-004. */
    @Test
    fun `마이페이지에서 바꾼 내용이 없으면 저장이 비활성이고 눌러도 요청하지 않는다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()
            assertFalse(viewModel.state.value.isSaveEnabled)

            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceUntilIdle()

            assertEquals(0, profileRepository.saveCallCount)
            assertFalse(viewModel.state.value.isSaving)
        }

    /** TS-031, FR-004. */
    @Test
    fun `마이페이지의 저장은 닉네임이 저장된 값과 다른 동안에만 활성이다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호짱"))
            assertTrue(viewModel.state.value.isSaveEnabled)

            viewModel.processIntent(ProfileIntent.NicknameChanged(SAVED_PROFILE.nickname))
            assertFalse(viewModel.state.value.isSaveEnabled)
        }

    /** TS-031, FR-004. */
    @Test
    fun `마이페이지의 저장은 아바타가 저장된 값과 다른 동안에만 활성이다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()

            viewModel.processIntent(ProfileIntent.AvatarSelected(ProfileAvatar.Person7))
            assertTrue(viewModel.state.value.isSaveEnabled)

            viewModel.processIntent(ProfileIntent.AvatarSelected(SAVED_PROFILE.avatar))
            assertFalse(viewModel.state.value.isSaveEnabled)
        }

    /** 비교는 저장할 때와 같이 정규화한 닉네임으로 한다(data-model.md §4의 `isUnedited`). */
    @Test
    fun `앞뒤 공백이나 한글의 분해형만 다른 닉네임은 바꾼 내용으로 치지 않는다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()

            listOf("  민호  ", DECOMPOSED_SAVED_NICKNAME).forEach { sameNickname ->
                viewModel.processIntent(ProfileIntent.NicknameChanged(sameNickname))

                assertTrue(viewModel.state.value.isNicknameValid)
                assertFalse(viewModel.state.value.isSaveEnabled)
            }
        }

    /** EC-007, FR-012. */
    @Test
    fun `수정 저장에 실패하면 고친 값이 남고 저장된 프로필은 그대로이며 다시 저장할 수 있다`() =
        runTest {
            val failure = MinoDomainException.Network(IOException("저장 실패"))
            profileRepository.givenProfile(SAVED_PROFILE)
            profileRepository.saveFailure = failure
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            val sideEffects = collectSideEffects(viewModel)
            val domainErrors = collectDomainErrors(viewModel)
            advanceUntilIdle()

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호짱"))
            viewModel.processIntent(ProfileIntent.AvatarSelected(ProfileAvatar.Person7))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals("민호짱", state.nickname)
            assertEquals(ProfileAvatar.Person7, state.avatar)
            assertFalse(state.isSaving)
            assertTrue(state.isSaveEnabled)
            assertTrue(sideEffects.isEmpty())
            assertEquals(1, domainErrors.size)
            assertSame(failure, domainErrors.first())
            assertEquals(SAVED_PROFILE, profileRepository.savedProfile)

            profileRepository.saveFailure = null
            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceUntilIdle()

            assertEquals(Profile(nickname = "민호짱", avatar = ProfileAvatar.Person7), profileRepository.savedProfile)
            assertEquals(listOf(ProfileSideEffect.SaveCompleted), sideEffects)
        }

    /** 화면 계약 §5의 1·2. */
    @Test
    fun `고치지 않은 동안 새 값이 도착하면 입력도 그 값으로 바뀐다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()

            profileRepository.givenProfile(NEW_PROFILE)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals(NEW_PROFILE.nickname, state.nickname)
            assertEquals(NEW_PROFILE.avatar, state.avatar)
            assertTrue(state.isNicknameValid)
            assertFalse(state.isNicknameTouched)
            assertFalse(state.isSaveEnabled)
        }

    /** 고쳤는지는 손댄 적이 있는지가 아니라 기준과 같은지로 가른다(화면 계약 §5의 2). */
    @Test
    fun `고쳤다가 되돌린 뒤 새 값이 도착하면 입력도 그 값으로 바뀐다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호짱"))
            viewModel.processIntent(ProfileIntent.NicknameChanged(SAVED_PROFILE.nickname))

            profileRepository.givenProfile(NEW_PROFILE)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals(NEW_PROFILE.nickname, state.nickname)
            assertEquals(NEW_PROFILE.avatar, state.avatar)
            assertFalse(state.isNicknameTouched)
        }

    /** 화면 계약 §5의 2. 기준이 바뀐 것은 저장의 활성으로 드러난다. */
    @Test
    fun `닉네임을 고친 뒤 새 값이 도착하면 입력은 남고 비교 기준만 바뀐다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호짱"))

            profileRepository.givenProfile(NEW_PROFILE)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals("민호짱", state.nickname)
            assertEquals(SAVED_PROFILE.avatar, state.avatar)
            assertTrue(state.isNicknameTouched)
            assertTrue(state.isSaveEnabled)

            viewModel.processIntent(ProfileIntent.NicknameChanged(SAVED_PROFILE.nickname))
            viewModel.processIntent(ProfileIntent.AvatarSelected(SAVED_PROFILE.avatar))
            assertTrue(viewModel.state.value.isSaveEnabled)

            viewModel.processIntent(ProfileIntent.NicknameChanged(NEW_PROFILE.nickname))
            viewModel.processIntent(ProfileIntent.AvatarSelected(NEW_PROFILE.avatar))
            assertFalse(viewModel.state.value.isSaveEnabled)
        }

    /** 닉네임을 건드리지 않아 `isNicknameTouched`가 거짓이어도 고친 것이다(화면 계약 §5의 2). */
    @Test
    fun `아바타만 고친 뒤 새 값이 도착해도 입력이 남는다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()
            viewModel.processIntent(ProfileIntent.AvatarSelected(ProfileAvatar.Person7))

            profileRepository.givenProfile(NEW_PROFILE)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals(SAVED_PROFILE.nickname, state.nickname)
            assertEquals(ProfileAvatar.Person7, state.avatar)
            assertTrue(state.isSaveEnabled)
        }

    /** 화면 계약 §5의 3. 마이페이지가 이미 갱신하므로 같은 조회를 되풀이하지 않는다(research.md R-059). */
    @Test
    fun `저장된 값이 있으면 갱신을 요청하지 않는다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)

            createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()

            assertEquals(0, profileRepository.refreshCallCount)
        }

    /** 화면 계약 §5의 3·4. */
    @Test
    fun `첫 값이 없으면 한 번만 갱신해 채우고 그 뒤에 값이 비어도 다시 갱신하지 않는다`() =
        runTest {
            profileRepository.givenRefreshedProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()

            assertEquals(1, profileRepository.refreshCallCount)
            assertEquals(SAVED_PROFILE.nickname, viewModel.state.value.nickname)
            assertEquals(SAVED_PROFILE.avatar, viewModel.state.value.avatar)
            assertFalse(viewModel.state.value.isSaveEnabled)

            profileRepository.givenProfile(null)
            advanceUntilIdle()

            assertEquals(1, profileRepository.refreshCallCount)
        }

    /** 기준이 아직 없을 때는 빈 닉네임과 기본 아바타가 기준이다(data-model.md §4의 `isUnedited`). */
    @Test
    fun `갱신을 기다리는 동안 입력했으면 도착한 값이 입력을 덮어쓰지 않는다`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            profileRepository.refreshGate = gate
            profileRepository.givenRefreshedProfile(NEW_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            assertFalse(viewModel.state.value.isSaveEnabled)

            gate.complete(Unit)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals("민호", state.nickname)
            assertEquals(ProfileAvatar.Default, state.avatar)
            assertTrue(state.isNicknameTouched)
            assertTrue(state.isSaveEnabled)
        }

    /**
     * 화면 계약 §5의 3. 이 화면의 실패 안내는 저장 실패 문구 하나뿐이라(UX-008, 화면 계약 §4), 누르지도 않은
     * 저장이 실패했다고 알리지 않으려면 갱신의 실패는 내보내지 않아야 한다.
     */
    @Test
    fun `갱신에 실패하면 저장 실패로 알리지 않고 저장이 비활성인 채로 뒤로 나갈 수 있다`() =
        runTest {
            profileRepository.refreshFailure = MinoDomainException.Network(IOException("갱신 실패"))
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            val sideEffects = collectSideEffects(viewModel)
            val domainErrors = collectDomainErrors(viewModel)
            advanceUntilIdle()

            assertEquals(1, profileRepository.refreshCallCount)
            assertTrue(domainErrors.isEmpty())

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            assertFalse(viewModel.state.value.isSaveEnabled)

            viewModel.processIntent(ProfileIntent.BackClicked)
            advanceUntilIdle()

            assertEquals(listOf(ProfileSideEffect.Close), sideEffects)
        }

    /** 서버에 프로필이 없다는 답은 실패가 아니다(repository 계약의 `refreshProfile()`). */
    @Test
    fun `갱신해도 프로필이 없으면 오류 없이 빈 채로 남고 다시 갱신하지 않는다`() =
        runTest {
            profileRepository.givenRefreshedProfile(null)

            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            val domainErrors = collectDomainErrors(viewModel)
            advanceUntilIdle()

            assertEquals(1, profileRepository.refreshCallCount)
            assertTrue(domainErrors.isEmpty())
            val state = viewModel.state.value
            assertEquals("", state.nickname)
            assertEquals(ProfileAvatar.Default, state.avatar)
            assertFalse(state.isNicknameErrorVisible)
        }

    /** 세션이 끝나며 비워진 값이다. 이동은 `SessionGuard`가 맡으므로 화면은 그대로 둔다(화면 계약 §5의 4). */
    @Test
    fun `채운 뒤에 저장된 값이 비어도 입력과 비교 기준을 그대로 두고 갱신하지 않는다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()

            profileRepository.givenProfile(null)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals(SAVED_PROFILE.nickname, state.nickname)
            assertEquals(SAVED_PROFILE.avatar, state.avatar)
            assertFalse(state.isSaveEnabled)
            assertEquals(0, profileRepository.refreshCallCount)

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호짱"))
            assertTrue(viewModel.state.value.isSaveEnabled)
        }

    /** EC-010, FR-011. */
    @Test
    fun `프리필된 닉네임을 모두 지우면 오류가 되고 저장된 프로필은 그대로다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()
            assertEquals("민호", viewModel.state.value.nickname)

            viewModel.processIntent(ProfileIntent.NicknameChanged(""))

            val state = viewModel.state.value
            assertFalse(state.isNicknameValid)
            assertTrue(state.isNicknameErrorVisible)
            assertFalse(state.isSaveEnabled)
            assertEquals(SAVED_PROFILE, profileRepository.savedProfile)
        }

    @Test
    fun `진입 직후에는 닉네임 오류를 표시하지 않는다`() =
        runTest {
            val viewModel = createViewModel()

            val state = viewModel.state.value
            assertFalse(state.isNicknameErrorVisible)
            assertFalse(state.isSaveEnabled)
            assertFalse(state.isClearEnabled)
        }

    /** EC-010, FR-011. 같은 빈 칸이라도 막 들어왔을 때나 `지우기`를 누른 직후와 달리 오류다. */
    @Test
    fun `입력했던 닉네임을 직접 모두 지우면 오류가 되고 저장이 비활성이 된다`() =
        runTest {
            val viewModel = createViewModel()
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            assertFalse(viewModel.state.value.isNicknameErrorVisible)

            viewModel.processIntent(ProfileIntent.NicknameChanged(""))

            val state = viewModel.state.value
            assertEquals("", state.nickname)
            assertTrue(state.isNicknameErrorVisible)
            assertFalse(state.isSaveEnabled)
        }

    /** TS-012, FR-002, FR-011. */
    @Test
    fun `한 글자 닉네임은 오류로 표시된다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(ProfileIntent.NicknameChanged("민"))

            val state = viewModel.state.value
            assertFalse(state.isNicknameValid)
            assertTrue(state.isNicknameErrorVisible)
            assertFalse(state.isSaveEnabled)
        }

    @Test
    fun `허용되지 않는 문자가 섞인 닉네임은 오류로 표시된다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호!"))

            val state = viewModel.state.value
            assertFalse(state.isNicknameValid)
            assertTrue(state.isNicknameErrorVisible)
            assertFalse(state.isSaveEnabled)
        }

    /** TS-017, FR-014. 상한까지는 오류가 아니다(TS-021). */
    @Test
    fun `15자를 넘긴 닉네임은 잘리지 않고 오류가 되며 한 글자를 지우면 풀린다`() =
        runTest {
            val viewModel = createViewModel()
            val overLimit = NICKNAME_AT_LIMIT + "호"

            viewModel.processIntent(ProfileIntent.NicknameChanged(NICKNAME_AT_LIMIT))
            assertFalse(viewModel.state.value.isNicknameErrorVisible)
            assertTrue(viewModel.state.value.isSaveEnabled)

            viewModel.processIntent(ProfileIntent.NicknameChanged(overLimit))
            assertEquals(overLimit, viewModel.state.value.nickname)
            assertTrue(viewModel.state.value.isNicknameErrorVisible)
            assertFalse(viewModel.state.value.isSaveEnabled)

            viewModel.processIntent(ProfileIntent.NicknameChanged(NICKNAME_AT_LIMIT))
            assertEquals(NICKNAME_AT_LIMIT, viewModel.state.value.nickname)
            assertFalse(viewModel.state.value.isNicknameErrorVisible)
            assertTrue(viewModel.state.value.isSaveEnabled)
        }

    /** TS-020, FR-014. */
    @Test
    fun `상한을 넘겨 붙여넣은 닉네임은 모두 들어가고 오류가 된다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(ProfileIntent.NicknameChanged(PASTED_NICKNAME))

            val state = viewModel.state.value
            assertEquals(PASTED_NICKNAME, state.nickname)
            assertTrue(state.isNicknameErrorVisible)
            assertFalse(state.isSaveEnabled)
        }

    /** TS-014, FR-011. */
    @Test
    fun `닉네임을 고쳐 유효해지면 오류 표시가 사라진다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(ProfileIntent.NicknameChanged("민"))
            assertTrue(viewModel.state.value.isNicknameErrorVisible)

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))

            val state = viewModel.state.value
            assertTrue(state.isNicknameValid)
            assertFalse(state.isNicknameErrorVisible)
            assertTrue(state.isSaveEnabled)
        }

    /** TS-015, FR-005. `isNicknameTouched`가 함께 거짓으로 돌아가야 지우기 직후에 오류 문구가 뜨지 않는다. */
    @Test
    fun `지우기는 닉네임과 아바타를 초기 상태로 되돌린다`() =
        runTest {
            val viewModel = createViewModel()
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.AvatarSelected(ProfileAvatar.Person5))
            assertTrue(viewModel.state.value.isClearEnabled)

            viewModel.processIntent(ProfileIntent.ClearClicked)

            val state = viewModel.state.value
            assertEquals("", state.nickname)
            assertEquals(ProfileAvatar.Default, state.avatar)
            assertFalse(state.isNicknameValid)
            assertFalse(state.isNicknameTouched)
            assertFalse(state.isNicknameErrorVisible)
            assertFalse(state.isSaveEnabled)
            assertFalse(state.isClearEnabled)
        }

    /** FR-005. 저장된 값으로 되돌리는 것이 아니라 경로에 관계없이 비운다. */
    @Test
    fun `마이페이지에서 지우기를 눌러도 저장된 값이 아니라 빈 값으로 되돌린다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)
            val viewModel = createViewModel(ProfileEntryPoint.MyPage)
            advanceUntilIdle()
            assertTrue(viewModel.state.value.isClearEnabled)

            viewModel.processIntent(ProfileIntent.ClearClicked)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals("", state.nickname)
            assertEquals(ProfileAvatar.Default, state.avatar)
            assertFalse(state.isNicknameErrorVisible)
            assertFalse(state.isSaveEnabled)
            assertFalse(state.isClearEnabled)
        }

    /** TS-016, FR-005. */
    @Test
    fun `닉네임만 입력해도 지우기가 활성이다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))

            assertTrue(viewModel.state.value.isClearEnabled)
        }

    /** TS-016, FR-005. */
    @Test
    fun `아바타만 골라도 지우기가 활성이다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(ProfileIntent.AvatarSelected(ProfileAvatar.Person5))

            assertTrue(viewModel.state.value.isClearEnabled)
            assertFalse(viewModel.state.value.isSaveEnabled)
        }

    /** TS-016, FR-005. */
    @Test
    fun `오류인 닉네임만 입력해도 지우기가 활성이다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(ProfileIntent.NicknameChanged("민"))

            assertTrue(viewModel.state.value.isNicknameErrorVisible)
            assertTrue(viewModel.state.value.isClearEnabled)
        }

    /** EC-012, FR-004, FR-005. */
    @Test
    fun `아바타를 골랐고 닉네임이 오류면 저장은 비활성이고 지우기로 한 번에 되돌릴 수 있다`() =
        runTest {
            val viewModel = createViewModel()
            viewModel.processIntent(ProfileIntent.NicknameChanged("민"))
            viewModel.processIntent(ProfileIntent.AvatarSelected(ProfileAvatar.Person5))
            assertTrue(viewModel.state.value.isNicknameErrorVisible)
            assertFalse(viewModel.state.value.isSaveEnabled)
            assertTrue(viewModel.state.value.isClearEnabled)

            viewModel.processIntent(ProfileIntent.ClearClicked)

            val state = viewModel.state.value
            assertEquals("", state.nickname)
            assertEquals(ProfileAvatar.Default, state.avatar)
            assertFalse(state.isNicknameErrorVisible)
        }

    /** 뒤로가기 노출은 진입점만 보는 순수 계산이라 상태를 직접 세워 본다. */
    @Test
    fun `뒤로가기는 마이페이지 진입에서만 활성이다`() {
        assertFalse(ProfileUiState(entryPoint = ProfileEntryPoint.Onboarding).isBackEnabled)
        assertTrue(ProfileUiState(entryPoint = ProfileEntryPoint.MyPage).isBackEnabled)
    }

    /** TS-034, FR-017. 시트를 닫고 돌아와도 입력이 남아 있고 다시 열 수 있어야 한다. */
    @Test
    fun `로그인을 누르면 입력을 남긴 채 누를 때마다 로그인 시트를 연다`() =
        runTest {
            val viewModel = createViewModel(ProfileEntryPoint.Onboarding)
            val sideEffects = collectSideEffects(viewModel)
            val avatar = ProfileAvatar.Person5
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.AvatarSelected(avatar))

            viewModel.processIntent(ProfileIntent.LoginClicked)
            advanceUntilIdle()

            assertEquals(listOf(ProfileSideEffect.OpenLogin), sideEffects)
            assertEquals("민호", viewModel.state.value.nickname)
            assertEquals(avatar, viewModel.state.value.avatar)
            assertEquals(0, profileRepository.saveCallCount)

            viewModel.processIntent(ProfileIntent.LoginClicked)
            advanceUntilIdle()

            assertEquals(listOf(ProfileSideEffect.OpenLogin, ProfileSideEffect.OpenLogin), sideEffects)
        }

    /** EC-004, UX-003. 저장이 끝난 뒤에 뒤늦게 열리지 않는지도 함께 본다. */
    @Test
    fun `저장 중에 누른 로그인은 무시되고 저장이 끝나면 완료만 알린다`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            profileRepository.saveGate = gate
            val viewModel = createViewModel(ProfileEntryPoint.Onboarding)
            val sideEffects = collectSideEffects(viewModel)
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            assertTrue(viewModel.state.value.isSaving)

            viewModel.processIntent(ProfileIntent.LoginClicked)
            assertTrue(sideEffects.isEmpty())

            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(1, profileRepository.saveCallCount)
            assertEquals(listOf(ProfileSideEffect.SaveCompleted), sideEffects)
        }

    /** EC-004. 무시하는 것은 저장하는 동안뿐이다. */
    @Test
    fun `저장에 실패한 뒤에는 로그인 시트를 열 수 있다`() =
        runTest {
            profileRepository.saveFailure = MinoDomainException.Network(IOException("저장 실패"))
            val viewModel = createViewModel(ProfileEntryPoint.Onboarding)
            val sideEffects = collectSideEffects(viewModel)
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceUntilIdle()
            assertFalse(viewModel.state.value.isSaving)

            viewModel.processIntent(ProfileIntent.LoginClicked)
            advanceUntilIdle()

            assertEquals(listOf(ProfileSideEffect.OpenLogin), sideEffects)
        }

    /** TS-032, FR-016. */
    @Test
    fun `온보딩 중인 비회원에게는 입력 중이거나 닉네임이 오류여도 로그인 버튼이 보인다`() =
        runTest {
            givenSession(SessionType.GUEST)
            val viewModel = createViewModel(ProfileEntryPoint.Onboarding)
            advanceUntilIdle()
            assertTrue(viewModel.state.value.isLoginVisible)

            viewModel.processIntent(ProfileIntent.NicknameChanged("민"))
            assertTrue(viewModel.state.value.isNicknameErrorVisible)
            assertTrue(viewModel.state.value.isLoginVisible)

            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.AvatarSelected(ProfileAvatar.Person5))
            assertTrue(viewModel.state.value.isLoginVisible)
        }

    /** TS-033, FR-016. */
    @Test
    fun `온보딩 중인 회원에게는 로그인 버튼이 보이지 않는다`() =
        runTest {
            givenSession(SessionType.MEMBER)

            val viewModel = createViewModel(ProfileEntryPoint.Onboarding)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.isLoginVisible)
        }

    /** TS-033, FR-016. */
    @Test
    fun `마이페이지에서 들어오면 회원과 비회원 모두 로그인 버튼이 보이지 않는다`() =
        runTest {
            profileRepository.givenProfile(SAVED_PROFILE)

            listOf(SessionType.MEMBER, SessionType.GUEST).forEach { type ->
                givenSession(type)
                val viewModel = createViewModel(ProfileEntryPoint.MyPage)
                advanceUntilIdle()

                assertFalse("$type", viewModel.state.value.isLoginVisible)
            }
        }

    /** 세션을 읽기 전의 상태다. 회원에게 로그인 버튼이 잠깐 비치지 않아야 한다(data-model.md §4의 `isGuest`). */
    @Test
    fun `세션을 읽기 전에는 온보딩에서도 로그인 버튼이 보이지 않는다`() {
        assertFalse(ProfileUiState(entryPoint = ProfileEntryPoint.Onboarding).isLoginVisible)
    }

    /** TS-036, FR-016, FR-018. 저장한 뒤의 도착지는 이 화면이 정하지 않아 완료 신호까지만 본다. */
    @Test
    fun `화면에 머문 채 회원이 되면 로그인 버튼만 사라지고 남은 입력으로 저장할 수 있다`() =
        runTest {
            givenSession(SessionType.GUEST)
            val viewModel = createViewModel(ProfileEntryPoint.Onboarding)
            val sideEffects = collectSideEffects(viewModel)
            val avatar = ProfileAvatar.Person5
            viewModel.processIntent(ProfileIntent.NicknameChanged("민호"))
            viewModel.processIntent(ProfileIntent.AvatarSelected(avatar))
            assertTrue(viewModel.state.value.isLoginVisible)

            givenSession(SessionType.MEMBER)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertFalse(state.isLoginVisible)
            assertEquals("민호", state.nickname)
            assertEquals(avatar, state.avatar)
            assertTrue(state.isSaveEnabled)

            viewModel.processIntent(ProfileIntent.SaveClicked)
            advanceUntilIdle()

            assertEquals(1, profileRepository.registerCallCount)
            assertEquals(Profile(nickname = "민호", avatar = avatar), profileRepository.savedProfile)
            assertEquals(listOf(ProfileSideEffect.SaveCompleted), sideEffects)
        }

    private fun givenSession(type: SessionType) {
        sessionRepository.state.value = SessionState.Active(type = type, id = "session-$type")
    }

    private fun createViewModel(entryPoint: ProfileEntryPoint = ProfileEntryPoint.Onboarding): ProfileViewModel =
        ProfileViewModel(
            savedStateHandle = SavedStateHandle(mapOf(ENTRY_POINT_ARG to entryPoint.extraValue)),
            validateNickname = validateNickname,
            saveProfile =
                SaveProfileUseCase(
                    profileRepository = profileRepository,
                    validateNickname = validateNickname,
                ),
            profileRepository = profileRepository,
            sessionRepository = sessionRepository,
        )

    /** 수집을 인텐트보다 먼저 걸어 둔다 — 채널로 나가는 일회성 신호는 놓치면 되돌릴 수 없다. */
    private fun TestScope.collectSideEffects(viewModel: ProfileViewModel): List<ProfileSideEffect> {
        val collected = mutableListOf<ProfileSideEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.sideEffect.toList(collected) }
        return collected
    }

    /** ViewModel을 만들 때 이미 나간 오류도 놓치지 않는다. 채널이 `BUFFERED`라 버퍼에 쌓인 값을 받는다. */
    private fun TestScope.collectDomainErrors(viewModel: ProfileViewModel): List<MinoDomainException> {
        val collected = mutableListOf<MinoDomainException>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.domainErrors.toList(collected) }
        return collected
    }

    private companion object {
        /** `ProfileMain`의 프로퍼티 이름. Navigation이 이 이름으로 라우트 인자를 핸들에 넣는다(화면 계약 §1). */
        const val ENTRY_POINT_ARG = "entryPoint"

        /** 저장이 이만큼 지나도 끝나지 않으면 진행 표시를 보인다(UX-003). */
        const val SAVE_PROGRESS_DELAY_MILLIS = 1_000L

        val SAVED_PROFILE = Profile(nickname = "민호", avatar = ProfileAvatar.Person5)

        /** [SAVED_PROFILE]과 닉네임, 아바타가 모두 다르다. 화면이 열린 뒤 도착하는 값으로 쓴다. */
        val NEW_PROFILE = Profile(nickname = "지민", avatar = ProfileAvatar.Person8)

        /** [SAVED_PROFILE]의 닉네임을 자모로 분해한 형태(NFD). 눈으로는 구분되지 않아 코드 포인트로 적는다. */
        const val DECOMPOSED_SAVED_NICKNAME = "\u1106\u1175\u11AB\u1112\u1169"

        /** FR-002의 상한인 15자를 꽉 채운 닉네임. */
        const val NICKNAME_AT_LIMIT = "민호민호민호민호민호민호민호민"

        /** 한 번에 붙여넣는 30자. */
        const val PASTED_NICKNAME = "민호민호민호민호민호민호민호민호민호민호민호민호민호민호민호"
    }
}
