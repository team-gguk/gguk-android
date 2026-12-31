package team.mino.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import team.mino.core.data.datasource.PendingInvitationLocalDataSourceImpl
import team.mino.core.domain.repository.PendingInvitationRepository
import java.io.File

/**
 * 임시 파일 위의 DataStore에 실제 로컬 저장 구현을 얹어 기억한 초대의 저장 계약을 본다.
 *
 * 계약은 `docs/specs/splash-screen/contracts/invitation-acceptance.md` §1, 키는
 * `docs/specs/splash-screen/data-model.md` §4가 소유한다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PendingInvitationRepositoryImplTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val testScope = TestScope(UnconfinedTestDispatcher())

    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: PendingInvitationRepository

    @Before
    fun setUp() {
        val file = File(temporaryFolder.root, "pending_invitation_test.preferences_pb")
        dataStore =
            PreferenceDataStoreFactory.create(
                scope = testScope.backgroundScope,
                produceFile = { file },
            )
        repository = createRepository()
    }

    @Test
    fun `기억한 초대가 없으면 null이다`() =
        testScope.runTest {
            assertNull(repository.getInviteCode())
        }

    /** 다음 실행을 흉내 내 새 인스턴스로 읽는다. 인스턴스가 들고 있던 값이면 돌아오지 않는다. */
    @Test
    fun `FR-021 기억한 초대가 새 인스턴스에서도 돌아온다`() =
        testScope.runTest {
            repository.remember(FIRST_CODE)

            assertEquals(FIRST_CODE, createRepository().getInviteCode())
            assertEquals(FIRST_CODE, dataStore.data.first()[INVITE_CODE_KEY])
        }

    @Test
    fun `TS-032 다른 초대를 기억하면 마지막 것만 남는다`() =
        testScope.runTest {
            repository.remember(FIRST_CODE)
            repository.remember(SECOND_CODE)

            assertEquals(SECOND_CODE, repository.getInviteCode())
        }

    @Test
    fun `FR-021 forget은 기억한 것과 같은 코드면 지운다`() =
        testScope.runTest {
            repository.remember(FIRST_CODE)

            repository.forget(FIRST_CODE)

            assertNull(repository.getInviteCode())
            assertFalse(INVITE_CODE_KEY in dataStore.data.first())
        }

    /** 앞의 초대에 참여하는 사이 다른 링크를 누른 경우다. */
    @Test
    fun `TS-032 forget은 기억한 것과 다른 코드면 새 초대를 남긴다`() =
        testScope.runTest {
            repository.remember(FIRST_CODE)
            repository.remember(SECOND_CODE)

            repository.forget(FIRST_CODE)

            assertEquals(SECOND_CODE, repository.getInviteCode())
        }

    @Test
    fun `clear는 어떤 초대를 기억했든 지운다`() =
        testScope.runTest {
            repository.remember(FIRST_CODE)

            repository.clear()

            assertNull(repository.getInviteCode())
            assertFalse(INVITE_CODE_KEY in dataStore.data.first())
        }

    private fun createRepository(): PendingInvitationRepository =
        PendingInvitationRepositoryImpl(PendingInvitationLocalDataSourceImpl(dataStore))

    private companion object {
        val INVITE_CODE_KEY = stringPreferencesKey("pending_invite_code")
        const val FIRST_CODE = "FIRST123"
        const val SECOND_CODE = "SECOND45"
    }
}
