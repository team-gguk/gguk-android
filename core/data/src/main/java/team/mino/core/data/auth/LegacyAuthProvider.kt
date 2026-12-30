package team.mino.core.data.auth

/** 꾹 세션 도입 전에 만든 Firebase 세션의 접근자. 이어받기에만 쓰므로 새로 로그인하는 함수는 두지 않는다. */
internal interface LegacyAuthProvider {
    /** 예전 세션이 기기에 남아 있는지. 네트워크 왕복이 없다. */
    fun hasSession(): Boolean

    /**
     * 예전 세션의 ID 토큰. [forceRefresh]가 `true`면 캐시를 쓰지 않고 새로 받는다.
     * 받지 못하면 `MinoDomainException`의 `Network`나 `Auth`를 던진다.
     */
    suspend fun getIdToken(forceRefresh: Boolean): String

    /** 예전 세션을 기기에서 지운다. 없으면 아무 일도 하지 않는다. */
    fun signOut()
}
