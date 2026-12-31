package team.mino.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import team.mino.core.data.datasource.LastMainTabLocalDataSourceImpl
import team.mino.core.domain.repository.LastMainTabRepository
import java.io.File

/**
 * 임시 파일 위의 DataStore에 실제 로컬 저장 구현을 얹어 마지막 탭의 저장 계약을 본다.
 *
 * 계약은 `docs/specs/splash-screen/contracts/main-entry.md`의 「마지막 탭」, 키는
 * `docs/specs/splash-screen/data-model.md` §4가 소유한다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LastMainTabRepositoryImplTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val testScope = TestScope(UnconfinedTestDispatcher())

    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: LastMainTabRepository

    @Before
    fun setUp() {
        val file = File(temporaryFolder.root, "last_main_tab_test.preferences_pb")
        dataStore =
            PreferenceDataStoreFactory.create(
                scope = testScope.backgroundScope,
                produceFile = { file },
            )
        repository = createRepository()
    }

    @Test
    fun `EC-001 저장한 적이 없으면 null이다`() =
        testScope.runTest {
            assertNull(repository.getLastTab())
        }

    /** 다음 실행을 흉내 내 새 인스턴스로 읽는다. 인스턴스가 들고 있던 값이면 돌아오지 않는다. */
    @Test
    fun `FR-004 저장한 탭이 새 인스턴스에서도 돌아온다`() =
        testScope.runTest {
            repository.setLastTab("SAVED")

            assertEquals("SAVED", createRepository().getLastTab())
            assertEquals("SAVED", dataStore.data.first()[LAST_TAB_KEY])
        }

    @Test
    fun `FR-004 다시 저장하면 마지막 탭으로 덮어쓴다`() =
        testScope.runTest {
            repository.setLastTab("SAVED")
            repository.setLastTab("HOME")

            assertEquals("HOME", repository.getLastTab())
        }

    /** 모르는 값을 홈으로 돌리는 것은 메인의 몫이다. 저장소는 뜻을 해석하지 않는다. */
    @Test
    fun `EC-001 모르는 값도 해석하지 않고 그대로 돌려준다`() =
        testScope.runTest {
            dataStore.edit { preferences -> preferences[LAST_TAB_KEY] = "GARDEN" }

            assertEquals("GARDEN", repository.getLastTab())
        }

    private fun createRepository(): LastMainTabRepository =
        LastMainTabRepositoryImpl(LastMainTabLocalDataSourceImpl(dataStore))

    private companion object {
        val LAST_TAB_KEY = stringPreferencesKey("main_last_tab")
    }
}
