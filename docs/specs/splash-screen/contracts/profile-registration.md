# 계약: 프로필 등록 여부 조회

인터페이스는 `:core:domain`, 구현은 `:core:data`가 갖는다. 서버 근거는 [blueprint.md 인터페이스 계약](../blueprint.md#인터페이스-계약)에 있다.

```kotlin
interface ProfileRegistrationRepository {
    /** 지금 세션의 사용자에게 프로필이 있는지. */
    suspend fun isRegistered(): Boolean
}
```

## `GET /api/v1/users/me` (`J4_getMe`)

| 응답 | 동작 | 근거 |
|---|---|---|
| `200` | `true`. 본문은 읽지 않는다 | FR-004 |
| `401` + `USER_NOT_REGISTERED` | `false`. 로컬 프로필 캐시를 비운다 | FR-003 |
| `401` + `UNAUTHORIZED` · `TOKEN_EXPIRED` | 세션 계층이 갱신을 마친 뒤에도 남은 것이다. 실패를 던진다 | FR-010 · FR-014 |
| 연결 실패 | `Network`를 던진다 | FR-008 |
| 그 밖 | `Http(code)`를 던진다 | FR-009 |

- `401`을 통째로 "프로필 없음"으로 읽지 않는다. 읽을 수 없는 본문이나 모르는 `errorCode`도 실패로 던진다(EC-004).
- 토큰의 첨부와 갱신, 최종 거부의 판정은 [`anonymous-auth-session`](../../anonymous-auth-session/blueprint.md)이 맡는다.
- 프로필의 값은 `profile`이 소유한 `ProfileRepository`가 다룬다.
- 세션이 `Active`일 때만 부른다.
