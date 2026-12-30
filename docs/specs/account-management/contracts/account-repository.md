# 계약: 로그인 수단 (`:core:domain` 공개 API)

```kotlin
enum class LoginMethod { KAKAO, GOOGLE, APPLE }

enum class LinkLoginMethodResult { LINKED, ALREADY_LINKED, USED_BY_OTHER_ACCOUNT }

interface AccountRepository {
    suspend fun getLoginMethods(): List<LoginMethod>
    suspend fun link(credential: SocialCredential): LinkLoginMethodResult
    suspend fun unlink(method: LoginMethod)
}
```

| 함수 | 계약 |
|---|---|
| `getLoginMethods` | 서버의 지금 값을 연결한 순서로 돌려준다. 모르는 종류는 뺀다. 프로필 등록 전이면 빈 목록이다 |
| `link` | 세션과 기록을 바꾸지 않는다. `USED_BY_OTHER_ACCOUNT`면 두 계정 모두 그대로다. `ALREADY_LINKED`는 같은 종류가 이미 연결된 것이다 |
| `unlink` | 이미 해제된 수단이면 성공으로 본다. 마지막 수단이면 `Http(409)`를 던지고 바꾸지 않는다 |

실패는 `MinoDomainException`으로 던지고 취소는 그대로 전파한다. 회원일 때만 부른다. 호출자는 `unlink` 뒤에 결과와 상관없이 `getLoginMethods`를 다시 부른다.
