package team.mino.core.data.datasource

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * 기억한 초대 코드를 공유 `DataStore<Preferences>`에 보관한다. 키는
 * `docs/specs/splash-screen/data-model.md` §4가 소유한다.
 *
 * 저장 실패(디스크 이상 등)는 잡지 않고 그대로 전파한다.
 */
internal class PendingInvitationLocalDataSourceImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : PendingInvitationLocalDataSource {
    override suspend fun getInviteCode(): String? = dataStore.data.first()[INVITE_CODE_KEY]

    override suspend fun setInviteCode(inviteCode: String) {
        dataStore.edit { preferences -> preferences[INVITE_CODE_KEY] = inviteCode }
    }

    /** `edit`은 쓰기를 직렬화한다. 비교를 블록 밖에서 하면 그 사이 저장된 새 초대를 지울 수 있다. */
    override suspend fun removeInviteCodeIfSame(inviteCode: String) {
        dataStore.edit { preferences ->
            if (preferences[INVITE_CODE_KEY] == inviteCode) {
                preferences -= INVITE_CODE_KEY
            }
        }
    }

    override suspend fun clear() {
        dataStore.edit { preferences -> preferences -= INVITE_CODE_KEY }
    }

    private companion object {
        val INVITE_CODE_KEY = stringPreferencesKey("pending_invite_code")
    }
}
