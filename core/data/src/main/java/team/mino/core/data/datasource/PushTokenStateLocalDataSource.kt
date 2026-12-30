package team.mino.core.data.datasource

/** 등록 토큰의 상태. 값의 뜻과 전이는 `docs/specs/push-notification/data-model.md` §5가 소유한다. */
internal enum class PushTokenState {
    IN_USE,
    DISCARD_PENDING,
    CLEAN,
}

internal interface PushTokenStateLocalDataSource {
    /** 저장된 상태를 한 번 읽는다. 저장된 적이 없으면 [PushTokenState.IN_USE]다. */
    suspend fun get(): PushTokenState

    /** 상태를 덮어쓴다. */
    suspend fun set(state: PushTokenState)
}
