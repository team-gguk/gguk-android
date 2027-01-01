---
version: 2.1.0
status: created
based_on:
  spec: { version: 2.1.0 }
  constitution: { version: 1.2.0 }
created: 2026-11-22
updated: 2027-01-01
---
# 설계: 인증 세션

## 요약

꾹 서버가 발급한 토큰 쌍을 세션으로 쓴다. 앱이 토큰을 직접 보관하고 갱신한다([R-017](./research.md)·[R-018](./research.md)). Firebase Authentication은 업데이트한 기존 사용자의 세션을 이어받을 때만 쓴다.

앱의 나머지 부분은 `SessionRepository`와 세 상태(`None`·`LegacyPending`·`Active`)만 본다([R-019](./research.md)). 발급·갱신·이어받기·로그인·로그아웃·탈퇴는 `:core:data`의 `SessionManager`가 잠금 하나로 직렬화한다. 서버 요청에는 Ktor 플러그인이 토큰을 붙이고, 만료로 401을 받으면 갱신해 한 번 다시 보낸다([R-020](./research.md)). 세션이 끝나면 `:app`의 `SessionGuard`가 어느 화면에서든 로그인으로 보낸다([R-023](./research.md)).

`login`과 `account-management`는 이 문서의 `SessionRepository.login`·`logout`·`withdraw`를 쓴다. 소셜 SDK에서 ID 토큰을 받는 일과 화면은 그쪽이 설계한다.

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1
- **주요 의존성**: Ktor 3.3.0(`HttpTimeout` 포함, 새 아티팩트 없음), DataStore 1.2.1, Hilt, Firebase BOM 34.14.0의 `firebase-auth`(이어받기 전용). 새 라이브러리는 없다
- **저장소**: 세션 전용 Preferences DataStore 파일. 토큰을 암호화하지 않고, 앱 전용 영역이면서 백업에서 빠지는 `noBackupFilesDir`에 평문으로 저장한다
- **테스트**: JUnit 4, kotlinx-coroutines-test, `ktor-client-mock`. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다. Firebase와 서버는 Fake로 대신한다([R-015](./research.md))
- **대상 플랫폼**: minSdk 29, targetSdk 36
- **성능 목표와 제약**: 재실행 때 세션 복원은 로컬만 읽는다(SC-001). 갱신은 access 토큰의 수명(30분)마다 한 번이고, 그때 요청 하나가 왕복을 두 번 더 한다

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 값과 계약마다 정하는 문서가 하나다. 프로젝트 규약은 링크로 가리킨다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | 토큰, Ktor, Firebase 타입은 `:core:data` 안에서 끝난다. `:core:domain`은 순수 Kotlin이다. `SessionGuard`는 바인딩 없이 주입만 받으므로 `:app`에 둘 수 있다. 스플래시는 `:core:navigation`의 기존 `SplashDeepLinkIntentFactory`로 연다 |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | Firebase가 세션을 소유하고 앱이 저장하지 않는다는 [ADR](../../adr/2026-08-22-firebase-anonymous-auth-session.md)을 뒤집는다. 구현과 같은 변경에서 새 ADR을 쓰고 옛 ADR의 상태를 바꾼다. [재시도 소유 ADR](../../adr/2026-08-22-session-retry-owned-by-caller.md)은 원칙을 유지한다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 구성 요소가 spec의 FR·UX로 이어진다. 서버 규칙 때문에 FR-027을 완전히 만족하지 못하는 경우는 숨기지 않고 「서버와 어긋나는 곳」에 적었다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 실패는 기존 `MinoDomainException`으로만 나간다. HTTP와 Firebase의 매핑 지점은 그대로다. 정상 사용 중 생기는 세션 없음은 버그가 아니라 `Auth`로 바꾼다 |

## 구조

```text
core/domain/src/main/kotlin/team/mino/core/domain/
├── model/Session.kt                        # 새로 만듦
├── repository/SessionRepository.kt         # 새로 만듦
├── usecase/StartGuestSessionUseCase.kt     # 새로 만듦
├── usecase/ResumeLegacySessionUseCase.kt   # 새로 만듦
└── (삭제) AnonymousSession · AnonymousAuthRepository · EnsureAnonymousSessionUseCase

core/data/src/main/java/team/mino/core/data/
├── session/
│   ├── SessionManager.kt                   # 새로 만듦
│   ├── SessionTokenProvider.kt             # 새로 만듦
│   ├── SessionStore.kt(+Impl)              # 새로 만듦
│   └── di/SessionModule.kt                 # 새로 만듦
├── auth/
│   ├── LegacyAuthProvider.kt(+Impl)        # AnonymousAuthProvider·IdTokenProvider를 대체
│   ├── extension/                          # 그대로
│   └── di/                                 # 바인딩만 교체
├── network/
│   ├── service/AuthApiService.kt           # 새로 만듦
│   ├── dto/request/AuthRequest.kt          # 새로 만듦
│   ├── dto/response/AuthTokenResponse.kt   # 새로 만듦
│   ├── plugin/MinoIdentityProofPlugin.kt   # 고침
│   └── di/NetworkModule.kt                 # 고침
├── datasource/HomePreferencesLocalDataSource.kt(+Impl)   # 마지막 방 지우기 추가
└── repository/SessionRepositoryImpl.kt · di/SessionRepositoryModule.kt   # AnonymousAuth*를 대체

core/navigation/src/main/java/team/mino/core/navigation/entry/SessionFreeActivity.kt   # 새로 만듦

app/
├── build.gradle.kts                        # :core:navigation 의존 추가
└── src/main/java/team/mino/
    ├── session/SessionGuard.kt             # 새로 만듦
    └── MinoApplication.kt                  # SessionGuard 시작

feature/splash/          SplashActivity · SplashViewModel   # 고침
feature/login/           LoginActivity · LoginViewModel     # 고침
feature/sharereceiver/   ShareReceiverActivity · ShareReceiverViewModel   # 고침
feature/room/            RoomListViewModel                  # 세션 발급 호출 제거
```

**구조 결정**: 새 모듈을 만들지 않는다([R-002](./research.md)). 토큰을 다루는 코드는 저장소와 네트워크 양쪽에서 쓰이므로 `repository/`가 아니라 `session/`에 모은다. 백업 규칙 두 파일은 고치지 않는다. 예전 Firebase 세션이 `sharedpref`에 남아 있는 동안 기존 제외가 필요하고, 새 파일은 `noBackupFilesDir`에 있어 규칙이 필요 없다.

feature 네 곳은 기존 표면이 사라져 함께 고쳐야 컴파일된다. 이 feature는 세션 계약에 닿는 부분만 고치고, 화면의 표현은 각 spec이 다룬다.

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `SessionState` · `SessionType` · `SessionEndReason` · `SocialCredential` | `core/domain/.../model/Session.kt` | 세션의 상태와 입력 값([data-model.md](./data-model.md) §1) | FR-015, FR-020 |
| `SessionRepository` | `core/domain/.../repository/SessionRepository.kt` | 세션을 읽고 바꾸는 유일한 표면. 동작과 호출자 조건은 [계약](./contracts/session-repository.md) | FR-001, FR-002, FR-004, FR-013, FR-014, FR-022 ~ FR-025 |
| `StartGuestSessionUseCase` · `ResumeLegacySessionUseCase` | `core/domain/.../usecase/` | Repository에 위임한다 | FR-001, FR-022 |
| `SessionManager` | `core/data/.../session/SessionManager.kt` | `internal`, `@Singleton`. `SessionTokenProvider`를 구현하고 `SessionRepositoryImpl`이 위임한다. `Mutex` 하나로 세션을 바꾸는 일을 직렬화하고, 요청과 저장은 취소되지 않게 감싼다. 최종 거부와 일시적 실패를 [계약](./contracts/auth-api.md)의 표로 판정한다. 세션을 바꾸거나 끝낼 때 로컬 캐시를 먼저 지운다. 로그아웃과 탈퇴로 끝낼 때는 기억한 초대도 먼저 지운다([data-model.md](./data-model.md) §4) | FR-004, FR-006, FR-012, FR-014, FR-020 ~ FR-027 |
| `SessionStore` | `core/data/.../session/SessionStore.kt` | 세션 전용 DataStore. 세션과 끝난 이유를 한 번에 쓰고 읽는다 | FR-002, FR-006, FR-007, FR-024 |
| `LegacyAuthProvider` | `core/data/.../auth/` | 남아 있는 Firebase 세션의 유무, ID 토큰, 로그아웃([계약](./contracts/identity-proof-attachment.md) §3) | FR-015, FR-022, FR-023 |
| `AuthApiService` | `core/data/.../network/service/AuthApiService.kt` | 서버 인증 API 다섯 개. 토큰을 인자로 받는다. 탈퇴는 `user` 태그지만 세션 잠금 안에서 불러야 해 여기 둔다 | FR-001, FR-010, FR-012, FR-024, FR-025 |
| `minoIdentityProofPlugin` | `core/data/.../network/plugin/` | 첨부, 401 뒤의 갱신과 재전송, 늦은 응답 폐기([계약](./contracts/identity-proof-attachment.md) §2) | FR-003, FR-008 ~ FR-012, FR-020, FR-021, FR-026, FR-027 |
| `NetworkModule` | `core/data/.../network/di/` | 기본 클라이언트와 `@SessionlessClient`를 같은 기본 설정으로 만든다. 토큰이 로그에 남지 않게 한다([R-021](./research.md)·[R-026](./research.md)) | FR-008, FR-010 |
| `MinoDomainException.Auth` | `core/error-handling` | 선언은 그대로, 뜻만 넓힌다([계약](./contracts/domain-exception-auth-leaf.md)) | FR-013, FR-018 |
| `SessionFreeActivity` | `core/navigation/.../entry/` | 세션 없이 열어도 되는 Activity의 표시. 스플래시, 로그인, 공유 수신이 구현한다 | FR-016 |
| `SessionGuard` | `app/.../session/SessionGuard.kt` | `ActivityLifecycleCallbacks`와 `observeState()`로, 세션이 없는데 세션이 필요한 Activity가 보이면 태스크를 비우고 스플래시를 한 번 연다. 최소 노출을 생략하라는 extra를 싣는다 | FR-016, FR-020, FR-026 |
| 스플래시 | `feature/splash` | 상태별로 가르고 이어받기를 자동으로 다시 시도한다(S-2 ~ S-4) | FR-001, FR-002, FR-016, FR-022, FR-028, UX-003, UX-007 |
| 로그인 화면 | `feature/login` | 둘러보기에서만 발급하고, 실패를 두 갈래로 알리고, 끝난 이유를 꺼낸다(S-1, S-5). 대화상자와 문구는 `login`이 정한다 | FR-001, FR-005, FR-018, UX-001, UX-005, UX-006 |
| 공유 수신 | `feature/sharereceiver` | `Active`일 때만 조회한다(S-6) | FR-016, FR-023 |
| `RoomListViewModel` | `feature/room` | 세션을 확보하는 호출을 없앤다. 세션 확인은 `SessionGuard`가 맡는다 | FR-001 |

비회원 10년, 회원 90일(FR-017)은 서버가 관리한다. 앱은 기간을 세지 않고 거부 응답만 따른다. 재설치한 비회원에게는 저장된 세션이 없으므로 새 사용자와 같은 경로를 탄다(UX-004).

### 주요 흐름

**US1. 둘러보기**

1. 로그인 화면이 `StartGuestSessionUseCase()`를 부른다.
2. `SessionManager`가 잠금을 잡고 상태를 다시 읽는다. `None`이면 `/auth/guest`를 Bearer 없이 부르고 `GUEST` 세션을 저장한다.
3. 실패하면 `Network`와 그 밖으로 갈라 대화상자를 보인다. 세션은 없는 그대로다.

**US2. 재실행**

1. 스플래시가 `currentState()`를 읽는다. `Active`면 네트워크 없이 같은 세션으로 진입 판정을 시작한다.
2. 진입 판정의 서버 조회가 연결 문제로 실패하면 지금처럼 스플래시가 다시 시도한다. 세션은 유지된다.

**US3. 서버 요청**

1. 플러그인이 host를 확인하고 현재 access 토큰을 붙인다. 세션이 없으면 보내지 않고 `Auth`를 던진다.
2. 만료로 401이 오면 `refresh(rejected)`를 부른다. 먼저 잠금을 얻은 요청만 갱신하고, 나머지는 바뀐 토큰을 받아 각자 한 번 다시 보낸다.
3. 응답이 왔을 때 세션이 바뀌어 있으면 버린다.

**US4. 갱신의 최종 거부**

1. `/auth/refresh`가 `INVALID_REFRESH_TOKEN`을 주면 `SessionManager`가 캐시를 지우고, 세션을 지우면서 끝난 이유를 남긴다.
2. `SessionGuard`가 상태 변화를 받아 스플래시를 새 태스크로 연다. 앱이 백그라운드면 다음에 화면이 보일 때 연다.
3. 스플래시가 최소 노출 없이 로그인 화면을 열고, 로그인 화면이 이유를 한 번 안내한다. 이전 화면은 태스크와 함께 사라져 뒤로가기로 돌아갈 수 없다.
4. 스플래시가 떠 있는 동안 거부되면 스플래시가 상태를 다시 읽어 바로 로그인으로 보낸다(S-4).

**US5. 예전 세션 이어받기**

1. 꾹 세션이 없고 Firebase 사용자가 있으면 `LegacyPending`이다. 스플래시가 `ResumeLegacySessionUseCase()`를 부른다.
2. Firebase ID 토큰을 Bearer로 `/auth/guest`에 보내고, 받은 토큰을 저장한 뒤 Firebase에서 로그아웃한다.
3. 실패하면 예전 세션을 남기고 스플래시가 알린 뒤 다시 시도한다. 응답만 잃은 경우에도 같은 토큰이 같은 사용자를 가리키므로 다시 요청하면 된다.
4. 최종 거부([R-025](./research.md))면 Firebase에서 로그아웃하고 US4의 3단계로 간다.

**US6. 로그인, 로그아웃, 탈퇴**

1. `login`: 잠금을 잡고 비회원의 access 토큰과 소셜 ID 토큰을 보낸다. 서버가 기록 이전까지 마치고 응답하면 캐시를 지우고 새 `id`의 `MEMBER` 세션을 저장한다. 실패하면 비회원 세션이 남는다.
2. `logout`·`withdraw`: 잠금을 잡고 서버에 요청한다. 성공하면 Firebase 로그아웃, 캐시 삭제, 기억한 초대 삭제, 세션 삭제와 이유 기록 순으로 마친다. 이후 이동은 US4의 2단계와 같다.
3. 로그인 뒤에도 남는 화면은 `Active.id`의 변화를 보고 다시 조회한다(S-7). 어느 화면이 해당하는지는 `login`이 정한다.

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (https://api.gguk.org/api-docs-json) | 2026-12-29T02:22:21Z | 꾹(GGUK) API 1.0.0 | `POST /api/v1/auth/guest` OG_guest · `POST /api/v1/auth/login` OG_login · `POST /api/v1/auth/refresh` OG_refresh · `POST /api/v1/auth/logout` OG_logout · `DELETE /api/v1/users/me` EG_withdraw |

**서버와 어긋나는 곳**

- **FR-027 · EC-011**: spec은 갱신 응답을 받지 못해도 세션이 끊기지 않기를 요구한다. 서버는 60초가 지난 직전 토큰을 받으면 세션을 폐기한다. 앱은 즉시 한 번 다시 요청해 줄이지만, 저장하기 전에 앱이 죽거나 60초 넘게 연결이 끊기면 세션을 잃는다. 비회원이면 기록도 되찾지 못한다. 서버에 직전 토큰의 허용 조건을 바꿔 달라고 요청해야 한다.
- **사용자 식별자**: 토큰 응답에 없다. spec이 정한 용도(오류 기록과 서버 기록의 대조)를 요구하는 FR이 없어 이번 설계에서는 두지 않는다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 상태, 저장 값, 전이
- [contracts/](./contracts/): 세션 표면, 서버 인증 API, 신원 증명 첨부, `Auth` 예외
- [quickstart.md](./quickstart.md): 자동 검증과 기기 검증 절차

## 미정 항목

### 확정

- Q: 앱이 보관하는 토큰을 암호화하는가? → A: 암호화하지 않는다. 백업에서 빠지는 앱 전용 영역에 둔다([R-018](./research.md))
