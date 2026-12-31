package team.mino.core.data.datasource

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * 마지막에 보던 메인 탭을 공유 `DataStore<Preferences>`에 보관한다. 키는
 * `docs/specs/splash-screen/data-model.md` §4가 소유한다.
 *
 * 저장 실패(디스크 이상 등)는 잡지 않고 그대로 전파한다.
 */
internal class LastMainTabLocalDataSourceImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : LastMainTabLocalDataSource {
    override suspend fun getLastTab(): String? = dataStore.data.first()[LAST_TAB_KEY]

    override suspend fun setLastTab(tab: String) {
        dataStore.edit { preferences -> preferences[LAST_TAB_KEY] = tab }
    }

    private companion object {
        val LAST_TAB_KEY = stringPreferencesKey("main_last_tab")
    }
}
