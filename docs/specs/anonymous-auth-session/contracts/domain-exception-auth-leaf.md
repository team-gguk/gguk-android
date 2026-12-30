# 계약: `MinoDomainException.Auth` (`:core:error-handling` 공개 API)

선언은 그대로다. 뜻만 넓어진다.

```kotlin
class Auth(cause: Throwable) : MinoDomainException(cause = cause)
```

| 던지는 경우 | 지점 |
|---|---|
| 세션 없이 요청하려 했다 | 첨부 플러그인 A-3 |
| 세션이 최종 거부되었다 | `SessionManager` |
| 요청하는 사이 세션이 바뀌었다 | 첨부 플러그인 A-8 |
| Firebase가 예전 세션의 토큰을 주지 못했다 | `awaitDomain()` |

- 꾹 서버가 발급에 실패한 응답은 `Auth`가 아니라 `Http(code)`다. 화면은 둘을 같은 일시적 오류로 안내한다.
- 이 예외를 받은 화면은 로그인으로 직접 이동하지 않는다. 이동은 `SessionGuard`가 맡는다.
- 리프의 형태 규칙은 [`core/error-handling/README.md`](../../../../core/error-handling/README.md) §4를 따른다.
