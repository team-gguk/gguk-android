# 계약: 세션 (`:core:domain` 공개 API)

앱의 나머지 부분이 세션을 다루는 유일한 표면이다. 타입은 [data-model.md](../data-model.md) §1이 정한다.

```kotlin
interface SessionRepository {
    fun observeState(): Flow<SessionState>
    suspend fun currentState(): SessionState
    suspend fun startGuestSession()
    suspend fun resumeLegacySession()
    suspend fun login(credential: SocialCredential)
    suspend fun logout()
    suspend fun withdraw()
    suspend fun consumeEndReason(): SessionEndReason?
}
```

`StartGuestSessionUseCase`와 `ResumeLegacySessionUseCase`는 같은 이름의 함수에 위임한다. `login`은 `login` feature가, `logout`과 `withdraw`는 `account-management` feature가 UseCase로 감싼다.

## 1. 동작

| 함수 | 계약 |
|---|---|
| `currentState` · `observeState` | 로컬만 읽는다. 네트워크를 기다리지 않고 도메인 예외를 던지지 않는다 |
| `startGuestSession` | `None`이면 발급한다. 이미 `Active`면 아무것도 하지 않는다. 동시에 불러도 발급은 한 번이다. `LegacyPending`이면 새로 발급하지 않고 이어받는다 |
| `resumeLegacySession` | `LegacyPending`이면 이어받는다. 정상 반환한 뒤의 상태는 `Active(GUEST)`이거나, 최종 거부된 경우 `None`이다. 다른 상태에서는 아무것도 하지 않는다 |
| `login` | 비회원 세션이 있으면 그 신원 증명을 함께 보낸다. 서버가 기록 이전까지 마친 응답을 받은 뒤에만 세션을 교체한다. 실패하면 기존 세션을 유지한다. 비회원 세션 자체가 최종 거부되면 세션을 끝내고 `Auth`를 던진다 |
| `logout` | 서버에 전달된 뒤 세션을 끝낸다. 전달하지 못하면 세션을 유지하고 던진다. 서버가 이미 끝난 세션이라고 답하면 성공으로 본다 |
| `withdraw` | 서버가 탈퇴를 처리한 뒤 세션을 끝낸다. 실패하면 모두 그대로 둔다 |
| `consumeEndReason` | 남은 이유를 돌려주고 지운다. 두 번째 호출은 `null`이다 |

- 회원에게 `login`을, 회원이 아닌 상태에서 `logout`·`withdraw`를 부르는 것은 버그다(`check`).
- 세션을 바꾸는 함수는 서로 겹쳐 돌지 않는다. 시작한 요청과 저장은 호출자가 취소해도 끝까지 마친다.

## 2. 실패

| 예외 | 뜻 |
|---|---|
| `Network` | 연결 문제 |
| `Http(code)` | 서버가 거절했거나 일시적 오류다 |
| `Auth` | 세션이 없거나, 끝났거나, 그 사이 바뀌었다. 예전 세션의 토큰을 Firebase가 주지 못한 경우도 여기다 |

FR-018의 두 갈래는 `Network`와 그 밖의 둘(`Http`·`Auth`)로 가른다.

## 3. 호출자가 지킬 것

| # | 조건 | 지키는 곳 | 근거 |
|---|---|---|---|
| S-1 | `startGuestSession`은 사용자가 둘러보기를 눌렀을 때만 부른다. 실패하면 대화상자로 알리고 자동으로 다시 부르지 않는다 | 로그인 화면 | FR-001 · FR-005 · FR-018 · UX-001 · UX-005 |
| S-2 | 상태별로 가른다. `None`은 로그인, `LegacyPending`은 이어받기, `Active`는 진입 판정 | 스플래시 | FR-002 · FR-016 · FR-022 |
| S-3 | 이어받기가 실패하면 알리고, 성공하거나 `None`이 될 때까지 자동으로 다시 부른다. 실패 안내는 다른 스플래시 실패와 같게 한다. 재시도를 도메인 예외 수신에만 묶지 않는다 | 스플래시 | FR-028 · UX-007 |
| S-4 | 진입 판정이 실패하면 상태를 다시 읽고, `None`이면 로그인으로 보낸다 | 스플래시 | FR-020 · TS-026 |
| S-5 | 로그인 화면이 열리면 `consumeEndReason`을 한 번 부르고, 값이 있으면 안내한다 | 로그인 화면 | UX-006 |
| S-6 | `Active`가 아니면 방을 조회하거나 저장하지 않는다. 세션을 만들지도 않는다 | 공유 수신 | FR-016 · FR-023 |
| S-7 | 사용자 데이터를 보여 주는 화면은 `Active.id`가 바뀌면 들고 있던 데이터를 버리고 다시 조회한다 | 로그인 뒤에도 남는 화면 | FR-026 · SC-017 |
| S-8 | 로그인한 뒤 `ProfileRepository.refreshProfile()`을 부른다. 비운 프로필 캐시로 저장하면 등록과 수정이 뒤바뀐다 | 로그인을 마친 곳 | FR-024 |

세션의 복원과 갱신은 화면에 알리지 않는다(UX-003). 재설치한 비회원에게 기록이 없는 것을 오류로 다루지 않는다(UX-004).

## 4. 사라진 계약

`AnonymousAuthRepository`, `AnonymousSession`, `EnsureAnonymousSessionUseCase`와 그 호출자 계약 C-1~C-8. 대체는 이 문서다.
