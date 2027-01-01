# 데이터 모델: 인증 세션

[blueprint.md](./blueprint.md)의 부속 산출물이다. 지금의 상태만 담는다.

## 1. 도메인 (`:core:domain`, `model/Session.kt`)

```kotlin
sealed interface SessionState {
    data object None : SessionState
    data object LegacyPending : SessionState
    data class Active(val type: SessionType, val id: String) : SessionState
}
enum class SessionType { GUEST, MEMBER }
enum class SessionEndReason { GUEST_EXPIRED, MEMBER_EXPIRED, LOGGED_OUT, WITHDRAWN }
data class SocialCredential(val provider: SocialLoginProvider, val idToken: String)
enum class SocialLoginProvider { GOOGLE, KAKAO }
```

| 값 | 뜻 |
|---|---|
| `None` | 세션이 없다. 로그인이나 둘러보기가 필요하다 |
| `LegacyPending` | 꾹 세션은 없고 Firebase 사용자가 남아 있다. 이어받기 전에는 새 세션을 만들지 않는다 |
| `Active.id` | 세션이 발급되거나 교체될 때 앱이 만드는 UUID. 갱신으로는 바뀌지 않는다. 서버로 보내지 않는다 |
| `SessionEndReason` | 로그인 화면이 한 번 안내하고 비운다 |

`SocialCredential`은 `toString()`에 `idToken`을 드러내지 않는다.

## 2. 저장 (`:core:data`, `session/`)

전용 Preferences DataStore 파일 `noBackupFilesDir/mino_session.preferences_pb`. 모든 쓰기는 `edit` 한 번이다.

| 키 | 타입 | 내용 |
|---|---|---|
| `session_type` | String | `SessionType` 이름 |
| `session_id` | String | `Active.id` |
| `session_access_token` | String | access 토큰 |
| `session_refresh_token` | String | refresh 토큰 |
| `session_end_reason` | String | 아직 안내하지 않은 `SessionEndReason` |

- 앞의 네 키는 함께 있거나 함께 없다. 하나라도 없으면 세션이 없는 것으로 읽는다.
- 만료 시각은 저장하지 않는다. 만료는 서버의 401로 안다([R-020](./research.md)).
- 파일이 손상되면 빈 값으로 되돌린다(`ReplaceFileCorruptionHandler`).

## 3. 상태 전이

| 지금 | 사건 | 다음 |
|---|---|---|
| `None` | 둘러보기 발급 성공 | `Active(GUEST)` |
| `None` · `Active(GUEST)` | 로그인 성공 | `Active(MEMBER)`, 새 `id` |
| `LegacyPending` | 이어받기 성공 | `Active(GUEST)` |
| `LegacyPending` | 최종 거부 | `None` + `GUEST_EXPIRED` |
| `Active` | 갱신 성공 | 같은 `Active`, 토큰만 교체 |
| `Active` | 갱신의 최종 거부 | `None` + `GUEST_EXPIRED` 또는 `MEMBER_EXPIRED` |
| `Active(MEMBER)` | 로그아웃 | `None` + `LOGGED_OUT` |
| `Active(MEMBER)` | 탈퇴 | `None` + `WITHDRAWN` |
| 모든 상태 | 연결 문제, 서버의 일시적 오류 | 그대로 |

세션이 새로 기록되면 `session_end_reason`은 지운다.

## 4. 세션과 함께 지우는 로컬 값

| 값 | 저장소 |
|---|---|
| 프로필 캐시(`profile_nickname`, `profile_avatar`) | `ProfileLocalDataSource` |
| 홈의 마지막 방(`home_last_room_id`) | `HomePreferencesLocalDataSource` |
| 기억한 초대. 로그아웃과 탈퇴에서만 지운다. 만료와 로그인에 따른 교체에서는 남긴다 | `PendingInvitationLocalDataSource` |

`LegacyPending` → `Active(GUEST)`는 같은 사용자이므로 지우지 않는다. 남기는 값과 이유는 [R-022](./research.md)를 본다.
