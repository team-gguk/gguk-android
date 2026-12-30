# 계약: 신원 증명 첨부와 갱신 (`:core:data` 내부)

모든 타입이 `internal`이다. feature와 `ApiService`는 인증 코드를 쓰지 않는다(FR-008 · SC-006).

## 1. 플러그인이 쓰는 표면

```kotlin
internal interface SessionTokenProvider {
    suspend fun current(): SessionToken?
    suspend fun refresh(rejected: SessionToken): SessionToken
}
internal class SessionToken(val sessionId: String, val accessToken: String)

internal fun minoIdentityProofPlugin(tokenProvider: SessionTokenProvider): ClientPlugin<Unit>
```

`refresh`는 잠금 안에서 저장된 토큰을 다시 읽는다. 세션은 같은데 토큰이 `rejected`와 다르면 이미 갱신된 것이므로 그대로 돌려준다. 세션이 없거나 바뀌었으면 `Auth`를 던진다.

## 2. 첨부와 재전송

| # | 계약 | 근거 |
|---|---|---|
| A-1 | 요청 host가 `BuildConfig.API_BASE_URL`의 host와 같을 때만 `Authorization: Bearer <access 토큰>`을 붙인다 | FR-008 · FR-011 |
| A-2 | host가 바뀌는 리다이렉트에서는 Ktor `HttpRedirect`가 헤더를 뗀다. 이 동작을 끄지 않는다 | FR-011 |
| A-3 | 세션이 없으면 요청을 내보내지 않고 `MinoDomainException.Auth`를 던진다. 로그아웃과 겹친 요청처럼 정상 사용 중에도 생기므로 버그로 다루지 않는다 | FR-003 · FR-026 |
| A-4 | 앱이 만든 식별자를 싣지 않는다. `SessionToken.sessionId`도 싣지 않는다 | FR-009 |
| A-5 | 401이고 `errorCode`가 `UNAUTHORIZED`나 `TOKEN_EXPIRED`이면 갱신하고 한 번만 다시 보낸다. 다시 401이면 그대로 돌려준다 | FR-012 |
| A-6 | `USER_NOT_REGISTERED`를 포함한 다른 401은 갱신하지 않으며, 호출자가 본문을 그대로 읽을 수 있다 | FR-012 |
| A-7 | 갱신이 최종 거부되면 세션을 끝내고 `Auth`를 던진다. 연결 문제면 `Network`를 던지고 세션을 유지한다 | FR-020 · FR-021 |
| A-8 | 응답이 왔을 때 세션이 요청할 때와 다르면 응답을 버리고 `Auth`를 던진다. 다시 보내지 않는다 | FR-026 · EC-018 |
| A-9 | `convertDomainException()` 뒤에 설치한다 | [R-020](../research.md) |

## 3. 예전 세션 (Firebase)

```kotlin
internal interface LegacyAuthProvider {
    fun hasSession(): Boolean
    suspend fun getIdToken(forceRefresh: Boolean): String
    fun signOut()
}
```

- 새 익명 로그인을 하는 함수는 두지 않는다.
- Firebase 예외의 매핑 지점은 지금처럼 `awaitDomain()` 하나다. `FirebaseNetworkException`은 `Network`, `FirebaseTooManyRequestsException`과 `FirebaseAuthException`은 `Auth`다. 최종 거부는 `Auth`의 `cause`가 `FirebaseAuthInvalidUserException`인지로 가린다.
- 이어받기는 **새 세션을 저장한 뒤** `signOut()`한다. 그 사이 앱이 죽어도 저장된 꾹 세션이 우선이고, 세션을 끝낼 때 `signOut()`을 **먼저** 다시 부르므로 예전 세션이 되살아나지 않는다.
