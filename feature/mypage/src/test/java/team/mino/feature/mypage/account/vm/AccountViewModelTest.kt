package team.mino.feature.mypage.account.vm

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import team.mino.core.common.ui.component.login.SocialProvider

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `로그인 수단만 연결된 채로 시작하고 나머지를 추가 후보로 내놓는다`() {
        val state = createViewModel().state.value

        assertEquals(listOf(SocialProvider.Kakao), state.connectedProviders)
        assertEquals(listOf(SocialProvider.Google), state.addableProviders)
    }

    @Test
    fun `방법을 추가하면 연결 목록에 더하고 시트를 닫는다`() {
        val viewModel = createViewModel()

        viewModel.processIntent(AccountIntent.OnAddMethodClick)
        viewModel.processIntent(AccountIntent.OnAddProviderClick(SocialProvider.Google))

        val state = viewModel.state.value
        assertEquals(listOf(SocialProvider.Kakao, SocialProvider.Google), state.connectedProviders)
        assertEquals(false, state.isAddSheetVisible)
    }

    @Test
    fun `연결 해제는 다이얼로그에서 확인해야 적용된다`() {
        val viewModel = createViewModel()
        viewModel.processIntent(AccountIntent.OnAddProviderClick(SocialProvider.Google))

        viewModel.processIntent(AccountIntent.OnUnlinkClick(SocialProvider.Google))
        viewModel.processIntent(AccountIntent.OnDialogDismissed)
        assertEquals(2, viewModel.state.value.connectedProviders.size)

        viewModel.processIntent(AccountIntent.OnUnlinkClick(SocialProvider.Google))
        viewModel.processIntent(AccountIntent.OnDialogConfirmed)
        assertEquals(listOf(SocialProvider.Kakao), viewModel.state.value.connectedProviders)
        assertNull(viewModel.state.value.dialog)
    }

    @Test
    fun `마지막 남은 수단은 해제할 수 없다`() {
        val viewModel = createViewModel()

        viewModel.processIntent(AccountIntent.OnUnlinkClick(SocialProvider.Kakao))

        assertNull(viewModel.state.value.dialog)
    }

    @Test
    fun `두 개 이상이면 로그인에 쓴 수단도 해제할 수 있다`() {
        val viewModel = createViewModel()
        viewModel.processIntent(AccountIntent.OnAddProviderClick(SocialProvider.Google))

        viewModel.processIntent(AccountIntent.OnUnlinkClick(SocialProvider.Kakao))
        viewModel.processIntent(AccountIntent.OnDialogConfirmed)

        assertEquals(listOf(SocialProvider.Google), viewModel.state.value.connectedProviders)
    }

    @Test
    fun `로그아웃을 확인하면 SignOut을 내보낸다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(AccountIntent.OnSignOutClick)
            viewModel.processIntent(AccountIntent.OnDialogConfirmed)

            assertEquals(AccountSideEffect.SignOut, viewModel.sideEffect.first())
        }

    @Test
    fun `회원 탈퇴는 다이얼로그에서 확인해야 안내 화면으로 간다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(AccountIntent.OnWithdrawClick)
            assertEquals(AccountDialog.Withdraw, viewModel.state.value.dialog)
            viewModel.processIntent(AccountIntent.OnDialogConfirmed)

            assertEquals(AccountSideEffect.NavigateToWithdraw, viewModel.sideEffect.first())
        }

    // 빈 핸들이면 Route 기본값(카카오 하나만 연결)으로 복원된다.
    private fun createViewModel() = AccountViewModel(SavedStateHandle())
}
