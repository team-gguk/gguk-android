package team.mino.core.data.session

import kotlinx.coroutines.flow.Flow
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionType

/** 꾹 세션과 끝난 이유의 보관소. 저장 값은 `docs/specs/anonymous-auth-session/data-model.md` §2가 소유한다. */
internal interface SessionStore {
    /** 저장된 세션을 흘린다. 세션이 없거나 일부 값만 남아 있으면 `null`이다. */
    fun observeSession(): Flow<StoredSession?>

    /** 세션을 통째로 덮어쓰고, 남아 있던 종료 이유를 지운다. */
    suspend fun saveSession(session: StoredSession)

    /** 세션을 지우면서 끝난 이유를 남긴다. */
    suspend fun endSession(reason: SessionEndReason)

    /** 남은 종료 이유를 돌려주고 지운다. 없으면 `null`이다. */
    suspend fun consumeEndReason(): SessionEndReason?
}

/** 저장된 세션. [id]는 앱이 만든 값이며 서버로 보내지 않는다. */
internal data class StoredSession(
    val type: SessionType,
    val id: String,
    val accessToken: String,
    val refreshToken: String,
) {
    /** 로그나 오류 기록에 토큰이 남지 않게 가린다. */
    override fun toString(): String = "StoredSession(type=$type, id=$id, accessToken=***, refreshToken=***)"
}
