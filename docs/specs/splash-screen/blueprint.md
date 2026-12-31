---
version: 3.1.0
status: created
based_on:
  spec: { version: 2.1.0 }
  constitution: { version: 1.2.0 }
created: 2026-11-22
updated: 2026-12-31
---
# 설계: 스플래시 화면

## 요약

스플래시를 최소 3초 보여 주면서 도착지를 정하고, 둘 다 끝나면 자동으로 넘어간다. 도착지는 로그인, 온보딩, 메인 탭, 초대받은 방 가운데 하나다. 스플래시는 세션을 만들지 않는다.

- 도착지의 규칙은 `:core:domain`의 `ResolveSplashEntryUseCase` 한 곳에 둔다([R-022](./research.md) · [R-023](./research.md) · [R-032](./research.md)).
- 온보딩을 마친 기록이 지금 세션의 것이면 서버의 답을 3초까지만 기다리고 메인 탭을 연다([R-024](./research.md) · [R-025](./research.md)).
- 그 밖에는 도착지가 정해질 때까지 스피너를 보이며 자동으로 다시 시도한다([R-021](./research.md)).
- 초대는 링크를 받는 즉시 기기에 저장하고, 참여는 판정과 나눠 실행한다([R-026](./research.md)). 온보딩을 멈춘 회원의 참여는 온보딩에 넘긴다([R-036](./research.md)).
- 확인창과 스낵바는 `group-room-form`이 만든 공용 UI를 쓴다([R-037](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01), Navigation Compose 2.9.5, Hilt 2.59.2, Coroutines 1.10.2, Ktor 3.3.0. `:feature:splash`는 `:core:data`를 의존하지 않는다
- **저장소**: Preferences DataStore 1.2.1. 기존 공유 인스턴스를 쓴다([data-model.md](./data-model.md) §4)
- **테스트**: JUnit 4.13.2, kotlinx-coroutines-test. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다
- **대상 플랫폼**: minSdk 29, targetSdk 36
- **성능 목표와 제약**: 서버의 답이 제때 오면 3초(±0.5초)에 전환한다(SC-001). 노출과 판정을 동시에 시작해야 지킬 수 있다

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 세션, 로그인, 온보딩, 푸시의 규칙은 각 문서를 링크로 가리킨다. 도착지의 표는 [splash-entry-decision.md](./contracts/splash-entry-decision.md)에만 둔다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | `:feature:splash`는 다른 feature를 의존하지 않고 `:core:navigation`의 계약으로 연다. 새 인터페이스는 `:core:domain`, 구현과 바인딩은 `:core:data`에 둔다. 탭 이름의 뜻은 `:feature:main` 밖으로 나오지 않는다. `:core:domain`이 `:core:error-handling`에 의존하게 되지만 둘 다 Kotlin JVM이고 역방향 의존이 생기지 않는다([R-040](./research.md)) |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 뒤집힌 결정은 [research.md](./research.md)에 취소선으로 남겼다. [ADR 2026-08-29](../../adr/2026-08-29-onboarding-entry-decision-owned-by-onboarding.md)의 판정표를 바꾸는 새 ADR은 구현과 같은 변경에 넣는다([R-023](./research.md)) |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 구성 요소마다 spec의 요구사항이 붙어 있다. 서버 계약은 OpenAPI 조회로 확인했다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 예상한 실패는 `MinoDomainException`으로 소비하고 `errorCode`를 도메인으로 올리지 않는다. 화면이 자체 토스트를 그리던 [ADR 2026-08-24](../../adr/2026-08-24-snackbar-host-owned-by-mino-scaffold.md) 위반을 없앤다([R-027](./research.md), [R-037](./research.md)) |

## 구조

```text
core/domain/build.gradle.kts                        # :core:error-handling 의존 추가

core/domain/src/main/kotlin/team/mino/core/domain/
├── model/SplashEntry.kt                            # 다시 정의
├── model/InvitationAcceptance.kt                   # 신규
├── model/OnboardingProgress.kt                     # sessionId 추가
├── repository/PendingInvitationRepository.kt       # 신규
├── repository/LastMainTabRepository.kt             # 신규
├── repository/ProfileRegistrationRepository.kt     # 그대로
├── usecase/ResolveSplashEntryUseCase.kt            # 다시 정의
├── usecase/ResolveLocalSplashEntryUseCase.kt       # 신규
└── usecase/AcceptInvitationUseCase.kt              # 신규

core/data/src/main/java/team/mino/core/data/
├── datasource/PendingInvitationLocalDataSource.kt(+Impl)      # 신규
├── datasource/LastMainTabLocalDataSource.kt(+Impl)            # 신규
├── datasource/OnboardingProgressLocalDataSource.kt(+Impl)     # sessionId 추가
├── repository/PendingInvitationRepositoryImpl.kt              # 신규
├── repository/LastMainTabRepositoryImpl.kt                    # 신규
├── repository/OnboardingProgressRepositoryImpl.kt             # 쓸 때 세션 ID를 함께 적음
└── datasource/di/ · repository/di/                            # 바인딩

core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/   # 메인 extra 둘, 온보딩 extra 하나

feature/splash/src/main/java/team/mino/feature/splash/
├── SplashActivity.kt · SplashShell.kt · SplashNavHost.kt · SplashDestinations.kt
├── di/                                             # SplashDeepLinkIntentFactory 구현
└── main/
    ├── screen/SplashRoute.kt · SplashScreen.kt · SplashScreenPreview.kt
    └── vm/SplashIntent.kt · SplashUiState.kt · SplashSideEffect.kt · SplashViewModel.kt

feature/main/src/main/java/team/mino/feature/main/MainActivity.kt · MainShell.kt
```

**구조 결정**: 스플래시는 앱의 LAUNCHER이자 초대 링크를 받는 진입형 feature다([R-001](./research.md), [feature-module.md](../../architecture/feature-module.md)). 도착지의 규칙은 Android 없이 테스트할 수 있게 `:core:domain`에 둔다. 도착지 판정과 초대 참여가 실패의 종류를 갈라야 하므로 `:core:domain`이 `:core:error-handling`에 의존한다([R-040](./research.md)). 온보딩 기록에 세션 ID를 적으려고 `OnboardingProgressRepositoryImpl`이 `SessionRepository`를 주입받는다([R-041](./research.md)). `:feature:main`은 시작 탭과 확인창만 고친다. `:core:common:ui`는 고치지 않는다.

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `ResolveSplashEntryUseCase` | `core/domain/.../usecase/` | 세션, 프로필, 온보딩 기록, 기억한 초대로 도착지를 정한다. 예전 세션이면 이어받은 뒤에 정한다 | FR-002, FR-003, FR-004, FR-010, FR-012, FR-013, FR-014, FR-015, FR-016, FR-017, FR-018, FR-021, FR-022 |
| `ResolveLocalSplashEntryUseCase` | `core/domain/.../usecase/` | 서버의 답 없이 메인 탭을 열어도 되는지 정한다 | FR-011 |
| `AcceptInvitationUseCase` | `core/domain/.../usecase/` | 방에 참여하고, 참여할 수 없는 것과 일시적 실패를 가른다. 온보딩도 함께 쓰므로 기록과 초대 삭제는 부르는 쪽에 둔다([R-031](./research.md)) | FR-018, FR-019, FR-020 |
| `PendingInvitationRepository` | `core/domain/.../repository/`, 구현은 `core/data` | 마지막에 누른 초대 하나를 기억한다 | FR-020, FR-021 |
| `OnboardingProgress.sessionId` | `core/domain/.../model/`, 구현은 `core/data` | 온보딩 기록이 지금 세션의 것인지 가린다 | FR-011, FR-013 |
| `ProfileRegistrationRepository` | `core/domain/.../repository/`, 구현은 `core/data` | 프로필이 있는지 서버에 묻는다. 지금 있는 것을 그대로 쓴다 | FR-003, FR-010 |
| `LastMainTabRepository` | `core/domain/.../repository/`, 구현은 `core/data` | 마지막에 보던 메인 탭을 저장한다 | FR-004 |
| `SplashViewModel` | `feature/splash/.../main/vm/` | 최소 노출과 판정을 동시에 시작한다. 실패하면 다시 시도하고, 스피너와 안내 시점, 참여와 그 뒤의 기록, 확인창의 두 버튼을 다룬다 | FR-001, FR-002, FR-006, FR-008, FR-009, FR-010, FR-011, FR-018, FR-020, UX-002, UX-005, UX-006 |
| `SplashActivity` | `feature/splash/` | 초대 링크를 읽는다. 앱이 켜져 있었으면 태스크를 비우고 다시 연다. 사이드 이펙트를 Launcher 호출로 바꾸고 로그인 결과를 돌려받는다. 온보딩에는 초대 링크로 들어왔는지를 싣는다 | FR-002, FR-003, FR-004, FR-012, FR-013, FR-016, FR-017, FR-018, FR-019, FR-020, FR-022 |
| `SplashRoute` | `feature/splash/.../main/screen/` | 실패를 문구로 바꿔 셸의 스낵바로 올린다 | FR-008, FR-009, UX-007, UX-008 |
| `SplashScreen` | `feature/splash/.../main/screen/` | 브랜드 화면을 늘 그리고 스피너와 확인창을 얹는다. 브랜드 화면은 입력을 받지 않는다 | FR-001, FR-005, FR-006, UX-001, UX-004, UX-010 |
| `MinoScaffold` · `MinoSnackbarVisuals` | `core/common/ui/.../scaffold/` | `group-room-form`이 만들고 여기서는 쓰기만 한다. 두 줄 문구, 아이콘 없음, 3초. 위치는 셸의 기본 자리다([공용 모듈 계약](../group-room-form/contracts/common-modules.md) §2) | FR-008, FR-009, UX-003, UX-008 |
| `MinoConfirmDialog` | `core/common/ui/.../component/dialog/` | `group-room-form`이 만들고 여기서는 쓰기만 한다. 버튼이 하나인 메인의 안내와 둘인 스플래시의 확인창에 쓰며, 둘 다 바깥을 눌러 닫지 못하게 한다(같은 문서 §1) | UX-009, UX-010 |
| 메인 extra | `core/navigation/.../activity/launcher/` | 시작 탭과 "참여할 수 없음" 안내를 메인에 전한다 | FR-004, FR-019 |
| `MainActivity` · `MainShell` | `feature/main/` | 받은 탭에서 시작하고, 탭이 바뀌면 저장하고, 홈 위에 확인창을 띄우며 그 초대를 지운다 | FR-004, FR-019, UX-009 |

공개 시그니처와 규칙은 [contracts/](./contracts/)에, 타입의 필드와 상태 전이는 [data-model.md](./data-model.md)에 있다.

### 같은 모듈에 있는 다른 feature의 표면

고치지 않고 그대로 동작하게 둔다.

- **푸시**: 도착지 extra의 전달, `MainEntryGate`, `SplashDeepLinkIntentFactory`, 세션이 생긴 뒤의 토큰 등록. [`push-notification`](../push-notification/blueprint.md)이 소유한다. 토큰 등록은 이어받기나 로그인이 끝나 `Active`가 된 뒤 한 번 띄우고 판정을 기다리게 하지 않는다. 로그인 화면이나 온보딩으로 보낼 때 도착지를 버리고 게이트를 닫는 규칙은 PR #373이 더한다. 그 PR을 기다리지 않고, 나중에 머지하는 쪽이 맞춘다([R-038](./research.md)). 알림으로 온 인텐트를 새 초대 링크로 다루지 않는다([R-035](./research.md)).
- **세션이 끝났을 때의 이동**: `SessionGuard`와 최소 노출을 생략하는 extra. [`anonymous-auth-session`](../anonymous-auth-session/blueprint.md)이 소유한다. 로그인으로 갈 때만 생략한다.

### 주요 흐름

**US1. 브랜드 노출과 자동 전환**

1. `SplashActivity`가 열리면 `SplashViewModel`이 최소 노출과 `ResolveSplashEntryUseCase`를 동시에 시작한다.
2. 판정이 3초 안에 끝나면 3초를 채운 뒤 전환한다. 스피너는 보이지 않는다.
3. 3초가 됐는데 끝나지 않았으면 `ResolveLocalSplashEntryUseCase`를 본다. `Main`이면 판정을 그만두고 메인 탭을 연다.
4. 메인 탭이면 `LastMainTabRepository`에서 읽은 탭을 싣는다. 로그인 화면을 거쳤으면 싣지 않아 홈이 열린다.
5. 로그인이면 `LoginLauncher`를 결과를 받는 방식으로 연다. 닫히면 다시 판정한다.

**US2. 도착지를 정하지 못할 때**

1. 3초가 지나도 도착지가 없으면 스피너를 켠다. 정해질 때까지 끄지 않는다.
2. 시도가 실패하면 3초 뒤 처음부터 다시 판정한다. 예전 세션의 이어받기도 이 반복에 들어간다.
3. 3초가 지났고 직전 스낵바가 뜬 지 10초가 됐으면 실패를 알린다. `SplashRoute`가 `Network`와 그 밖을 다른 문구로 바꾼다.
4. 판정이 끝나면 스낵바가 떠 있어도 바로 전환한다.

**US3. 초대 링크로 들어온 사용자**

1. `SplashActivity`가 코드를 읽어 넘기면 `SplashViewModel`이 먼저 `remember()`로 저장하고 판정을 시작한다.
2. 로그인하지 않았으면 로그인 화면을 연다. 돌아와서 회원이 되었으면 기억한 초대로 이어지고, 비회원이면 US1의 표를 따른다.
3. 프로필이 없으면 온보딩을 연다. 온보딩은 기억한 초대를 저장소에서 읽는다.
4. 온보딩을 멈춘 회원이면 링크로 들어왔다고 알리며 온보딩을 연다. 참여와 그 뒤의 도착지는 온보딩이 맡는다([R-036](./research.md)).
5. `JoinInvitation`이면 `AcceptInvitationUseCase`를 부른다. 3초를 넘기면 스피너를 보인다.
6. 온보딩을 마친 것으로 기록한다. `Joined`면 초대를 지우고 그 방 상세를 연다. `Unavailable`이면 초대 코드를 실어 홈을 열고, 메인이 안내를 띄울 때 초대를 지운다.
7. 실패하면 세션 상태를 다시 읽는다. `None`이면 로그인으로 가고, 아니면 확인창을 띄우고 스피너를 숨긴다.
8. [다시 시도]는 5번으로 돌아간다. [나중에 하기]와 뒤로가기는 온보딩을 마친 것으로 기록하고 홈을 연다. 초대는 남는다.

### 다른 feature와 맞출 것

`PendingInvitationRepository`와 `OnboardingProgress.sessionId`는 이 feature의 구현에서 만들고, `onboarding-flow`는 [invitation-acceptance.md](./contracts/invitation-acceptance.md)를 받아 쓴다. 기준은 계속 `onboarding-flow` spec이 갖는다.

`onboarding-flow`에는 다음이 필요하다. 그 [설계](../onboarding-flow/blueprint.md)에 모두 들어 있고 구현이 남았다.

- 초대 코드를 인텐트 대신 저장소에서 읽고, 쓰지 않게 된 `EXTRA_ONBOARDING_INVITE_CODE`를 지운다. 바뀌기 전에 스플래시만 먼저 나가면 프로필이 없는 회원의 초대가 처리되지 않는다.
- 단계의 기록과 다시 열렸을 때의 참여를 [invitation-acceptance.md](./contracts/invitation-acceptance.md) §3에 맞춘다.
- 초대 링크로 열렸다는 값을 읽어 참여에 성공하면 튜토리얼 없이 방 상세를 연다([R-036](./research.md)).
- 회원이 로그아웃하거나 탈퇴하면 `SessionManager`에서 기억한 초대를 지운다. `anonymous-auth-session`의 문서도 함께 고친다. 없으면 다른 계정으로 로그인했을 때 앞 사용자의 초대로 참여한다.

확인창과 스낵바는 `group-room-form`(#344)이 먼저 별도의 PR로 `develop`에 넣는다([R-037](./research.md)). 이 feature는 저장소, 참여, 상수를 담은 기반을 먼저 `develop`에 넣고, `onboarding-flow`(#341)는 그 기반과 공용 UI가 들어오면 구현을 시작할 수 있다([R-039](./research.md)). 메인의 안내와 스플래시에서 이어지는 흐름은 이 feature가 모두 들어온 뒤에 확인한다. 이 feature만 먼저 배포하지 않고 `onboarding-flow`가 `develop`에 들어간 뒤에 배포한다.

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-12-30T07:58:55.957Z | 꾹(GGUK) API 1.0.0 | `GET /api/v1/users/me` J4_getMe |
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-12-30T07:59:03.942Z | 꾹(GGUK) API 1.0.0 | `GET /api/v1/invitations/{code}` jG_previewInvitation · `POST /api/v1/rooms/{roomId}/members` jG_joinRoom |

- [splash-entry-decision.md](./contracts/splash-entry-decision.md): 도착지의 판정표와 실패 처리
- [profile-registration.md](./contracts/profile-registration.md): 프로필 조회의 응답 대응
- [invitation-acceptance.md](./contracts/invitation-acceptance.md): 초대의 기억, 참여의 응답 대응, 온보딩 기록에 더하는 것
- [main-entry.md](./contracts/main-entry.md): 메인에 싣는 값과 마지막 탭
- [splash-ui.md](./contracts/splash-ui.md): 진입 인텐트, 화면, 문구, 시간, 전환

예전 세션을 이어받는 요청은 `anonymous-auth-session`의 계약을 따른다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차

## 미정 항목

### 확정됨

- Q: 초대 저장소와 온보딩 기록의 세션 ID를 이 feature와 `onboarding-flow` 중 어디에서 구현하는가? → A: 이 feature에서 만들고 `onboarding-flow`가 받아 쓴다.
- Q: 회원이 로그아웃하거나 탈퇴할 때 기억한 초대를 어디에서 지우는가? → A: `SessionManager`에서 지운다. `onboarding-flow`(#341)가 구현하고 `anonymous-auth-session` 문서도 함께 고친다.
- Q: 온보딩 도중에 멈춘 회원이 초대 링크를 눌렀는데 참여를 마치기 전에 앱이 꺼졌다. 앱 아이콘으로 다시 켜면 어떻게 하는가? → A: 온보딩을 열고, 온보딩이 바로 참여한 뒤 튜토리얼을 거쳐 그 방으로 보낸다(EC-011). `onboarding-flow` spec FR-036이 이 경우를 갖는다.
- Q: 프로필이 서버에 저장된 뒤 다음 단계를 기록하기 전에 앱이 꺼지는 경우를 막는가? → A: 막는다. 온보딩이 프로필 설정을 열 때 단계를 기록하고, 스플래시는 지금 세션의 `PROFILE` 기록도 멈춘 온보딩으로 본다.
- Q: 온보딩 도중에 멈춘 회원이 초대 링크를 눌렀는데 참여하지 못하면 어디로 보내는가? → A: 앱 아이콘으로 다시 켠 때와 같이 튜토리얼을 거쳐 홈으로 보낸다(FR-022, [R-036](./research.md)).
