package team.mino.core.data.datasource

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * 등록 토큰의 상태를 공유 `DataStore<Preferences>`에 이름으로 보관한다. 토큰 값은 저장하지 않는다
 * (`docs/specs/push-notification/research.md` R-019).
 *
 * 저장 실패(디스크 이상 등)는 잡지 않고 그대로 전파한다. 삼키는 곳은 Repository다(같은 문서 R-025).
 */
internal class PushTokenStateLocalDataSourceImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : PushTokenStateLocalDataSource {
    override suspend fun get(): PushTokenState {
        val storedName = dataStore.data.first()[STATE_KEY]
        // 알 수 없는 값도 저장된 적이 없는 것과 같이 본다. 버려야 할 토큰을 CLEAN으로 오인하지 않는 쪽이다.
        return PushTokenState.entries.find { it.name == storedName } ?: PushTokenState.IN_USE
    }

    override suspend fun set(state: PushTokenState) {
        dataStore.edit { preferences -> preferences[STATE_KEY] = state.name }
    }

    private companion object {
        val STATE_KEY = stringPreferencesKey("push_token_state")
    }
}
