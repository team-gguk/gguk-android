package team.mino.feature.mypage.withdraw.vm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WithdrawViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `동의하기 전의 탈퇴하기는 무시한다`() =
        runTest {
            val viewModel = WithdrawViewModel()

            viewModel.processIntent(WithdrawIntent.OnWithdrawClick)
            viewModel.processIntent(WithdrawIntent.OnBackClick)

            assertEquals(WithdrawSideEffect.NavigateBack, viewModel.sideEffect.first())
        }

    @Test
    fun `동의하고 탈퇴하기를 누르면 Withdraw를 내보낸다`() =
        runTest {
            val viewModel = WithdrawViewModel()

            viewModel.processIntent(WithdrawIntent.OnAgreementClick)
            viewModel.processIntent(WithdrawIntent.OnWithdrawClick)

            assertEquals(WithdrawSideEffect.Withdraw, viewModel.sideEffect.first())
        }
}
