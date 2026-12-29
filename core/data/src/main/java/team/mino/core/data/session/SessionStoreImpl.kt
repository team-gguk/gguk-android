package team.mino.core.data.session

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import team.mino.core.data.session.di.SessionDataStore
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionType
import javax.inject.Inject

/**
 * 세션 전용 `DataStore<Preferences>`에 세션을 보관한다.
 *
 * 모든 쓰기는 `edit` 한 번이다. 나눠 쓰면 도중에 앱이 죽었을 때 이전 세션과 새 세션의 값이 섞인다.
 * 저장 실패(디스크 이상 등)는 잡지 않고 그대로 전파한다.
 */
internal class SessionStoreImpl @Inject constructor(
    @SessionDataStore private val dataStore: DataStore<Preferences>,
) : SessionStore {
    override fun observeSession(): Flow<StoredSession?> = dataStore.data.map { it.toStoredSession() }

    override suspend fun saveSession(session: StoredSession) {
        dataStore.edit { preferences ->
            preferences[TYPE_KEY] = session.type.name
            preferences[ID_KEY] = session.id
            preferences[ACCESS_TOKEN_KEY] = session.accessToken
            preferences[REFRESH_TOKEN_KEY] = session.refreshToken
            preferences.remove(END_REASON_KEY)
        }
    }

    override suspend fun endSession(reason: SessionEndReason) {
        dataStore.edit { preferences ->
            preferences.remove(TYPE_KEY)
            preferences.remove(ID_KEY)
            preferences.remove(ACCESS_TOKEN_KEY)
            preferences.remove(REFRESH_TOKEN_KEY)
            preferences[END_REASON_KEY] = reason.name
        }
    }

    override suspend fun consumeEndReason(): SessionEndReason? {
        var name: String? = null
        // 읽기와 지우기를 같은 트랜잭션에서 한다. 나누면 동시에 부른 두 호출이 같은 이유를 받는다.
        dataStore.edit { preferences -> name = preferences.remove(END_REASON_KEY) }
        return SessionEndReason.entries.find { it.name == name }
    }

    private fun Preferences.toStoredSession(): StoredSession? {
        val typeName = this[TYPE_KEY]
        return StoredSession(
            type = SessionType.entries.find { it.name == typeName } ?: return null,
            id = this[ID_KEY] ?: return null,
            accessToken = this[ACCESS_TOKEN_KEY] ?: return null,
            refreshToken = this[REFRESH_TOKEN_KEY] ?: return null,
        )
    }

    private companion object {
        val TYPE_KEY = stringPreferencesKey("session_type")
        val ID_KEY = stringPreferencesKey("session_id")
        val ACCESS_TOKEN_KEY = stringPreferencesKey("session_access_token")
        val REFRESH_TOKEN_KEY = stringPreferencesKey("session_refresh_token")
        val END_REASON_KEY = stringPreferencesKey("session_end_reason")
    }
}
