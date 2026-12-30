package team.mino.core.data.push

internal interface PushTokenProvider {
    /**
     * 이 설치의 현재 FCM 등록 토큰.
     * 발급·갱신·캐시는 Messaging SDK가 수행하며, 앱은 호출 시점마다 받아 쓸 뿐 저장하지 않는다.
     */
    suspend fun currentToken(): String

    /** 현재 등록 토큰을 무효로 만든다. 네트워크가 필요하며, 다음 [currentToken]은 새 토큰을 발급받는다. */
    suspend fun deleteToken()
}
