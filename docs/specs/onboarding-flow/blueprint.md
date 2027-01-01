---
version: 2.3.0
status: created
based_on:
  spec: { version: 2.3.0 }
  constitution: { version: 1.2.0 }
created: 2026-11-22
updated: 2027-01-01
---
# 설계: 앱 온보딩 플로우 (Onboarding Flow)

## 요약

온보딩은 진입 경로에 따라 프로필 설정, 첫 공동방 생성, 친구 초대, 튜토리얼 가운데 필요한 단계만 차례로 연다. 진입형 모듈 `:feature:onboarding`이 단계의 순서를 갖고, 앞의 두 단계는 각 feature의 화면을 결과를 받는 형태로 연다([R-001, R-002](./research.md)). 순서는 `OnboardingFlowViewModel`이 전이 표 하나로 정한다.

초대로 들어온 회원은 프로필을 저장한 직후나 온보딩을 다시 연 직후에 참여시킨다. 초대는 인텐트가 아니라 `splash-screen`이 만드는 `PendingInvitationRepository`에서 읽고, 참여와 결과의 분류도 그 feature의 `AcceptInvitationUseCase`를 쓴다([R-029](./research.md)). 참여하지 못하면 온보딩 안에서 확인창으로 알리고 튜토리얼로 이어 간다. 온보딩 도중에 초대 링크를 눌렀을 때도 같으며, 이때 참여에 성공하면 튜토리얼 없이 그 방으로 간다([R-043](./research.md)).

단계를 옮길 때는 언제나 기록이 먼저다. 프로필을 저장한 직후 앱이 꺼져도 남은 단계를 이어 가도록, 프로필 설정을 열 때와 로그인으로 세션이 바뀐 때에 `PROFILE`을 적어 둔다([R-030, R-031](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1, JDK 21
- **주요 의존성**: Jetpack Compose(BOM 2026.04.01), Navigation Compose 2.9.5, Hilt 2.59.2, Ktor 3.3.0, Coroutines 1.10.2. 새 의존성은 없다
- **저장소**: `:core:data`의 공유 Preferences DataStore 1.2.1
- **테스트**: JUnit 4.13.2, kotlinx-coroutines-test. Compose UI 테스트는 두지 않는다. 명령은 [quickstart.md](./quickstart.md) §2에 있다
- **대상 플랫폼**: minSdk 29, targetSdk 36. 세로 방향만
- **성능 목표와 제약**: 참여가 1초를 넘으면 진행 표시를 보인다(UX-007). 가장 짧은 길의 조작은 일반 가입 3회, 나머지 2회다(SC-001). 완주율(SC-007)을 재는 분석 이벤트는 spec이 범위 밖으로 두었다
- **앞서 있어야 하는 것**: `splash-screen`과 `group-room-form` 설계의 구현. 이 문서의 링크 가운데 `splash-screen`의 `invitation-acceptance.md`와 `main-entry.md`, `group-room-form`의 `common-modules.md`는 그 설계와 함께 들어온다

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 전이는 [onboarding-flow-ui.md](./contracts/onboarding-flow-ui.md) §2, 이어 갈 단계는 [onboarding-progress.md](./contracts/onboarding-progress.md) §2에만 있다. 진입 판정, 참여의 결과 분류, 메인의 extra는 `splash-screen`의 계약을 링크로 가리킨다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | 다른 feature와는 `:core:navigation`의 Launcher로만 만난다. 판정과 참여는 `:core:domain`의 UseCase가 하고, 도메인은 저장소와 링크 형식을 모른다. 초대 삭제는 `:core:data` 안에서 끝난다 |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 결정은 [research.md](./research.md) R-029~R-044에 있고 뒤집힌 항목은 취소선으로 남겼다. 스낵바의 위치 규칙을 넓히는 ADR은 `group-room-form`이 쓴다([R-044](./research.md)) |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 구성 요소마다 spec의 요구사항이 있다. spec으로 정해지지 않은 두 가지는 사용자가 정했고 「미정 항목」에 적었다. 다른 feature의 문서와 구현은 고칠 곳만 적었다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 참여와 링크 준비의 실패는 `MinoDomainException`으로 받아 화면에 알린다. 지금 구현이 참여 실패를 `runCatching`으로 삼키는 것을 없앤다. 저장 실패는 버그로 전파하되, 초대 참여나 방 확인이 끝난 뒤라면 정해진 다음 화면으로 먼저 넘어간다. 참여하느라 입력을 막은 동안 세션이나 초대를 읽지 못하면 다시 시도할 수 있는 확인창을 먼저 띄운다([onboarding-flow-ui.md](./contracts/onboarding-flow-ui.md) §2, [error_handling.md](../../conventions/error_handling.md)) |

## 구조

```text
feature/onboarding/src/
├── main/java/team/mino/feature/onboarding/
│   ├── OnboardingActivity.kt · OnboardingShell.kt
│   ├── OnboardingNavHost.kt · OnboardingDestinations.kt
│   ├── di/                                        # 고치지 않는다
│   ├── flow/
│   │   ├── component/OnboardingInvitationOverlay.kt   # 신규. 진행 표시와 두 확인창
│   │   └── vm/                                    # Intent · SideEffect · UiState · ViewModel
│   │       ├── InvitationStatus.kt                # 신규
│   │       └── DelegateScreen.kt                  # 신규
│   ├── relay/screen/                              # 고치지 않는다
│   ├── invite/screen/ · invite/vm/
│   └── tutorial/
│       ├── component/TutorialExampleImage.kt      # 툴팁을 그림 위에 놓는다
│       ├── model/TutorialStep.kt · TutorialTooltip.kt(신규)
│       └── screen/
├── main/res/values/strings.xml
└── test/java/team/mino/feature/onboarding/

core/domain/src/main/kotlin/team/mino/core/domain/usecase/
├── ResolveOnboardingStepUseCase.kt
└── ConfirmLoginProfileUseCase.kt                  # login 소유. 프로필이 없을 때의 기록을 더한다

core/data/src/main/java/team/mino/core/data/session/
└── SessionManager.kt                              # anonymous-auth-session 소유. 초대 삭제를 더한다

core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/
└── ExtraTag.kt                                    # EXTRA_ONBOARDING_INVITE_CODE를 지운다
```

**구조 결정**: 모듈을 더하거나 옮기지 않는다. 단계의 순서와 참여는 화면 하나가 아니라 Activity 전체의 상태라 `flow/`에 둔다([R-003](./research.md)). 참여의 확인창은 어느 화면 위에서든 떠야 하므로 그래프가 아니라 셸이 그린다([R-033](./research.md)). 확인창과 스낵바는 `group-room-form`이 만든 공용 UI를 쓴다([R-044](./research.md)).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `OnboardingLauncher` | `core/navigation/.../activity/launcher/` | 온보딩을 여는 계약. 진입 인자는 초대 링크로 열었는지 하나이고 결과가 없다([launcher 계약](./contracts/onboarding-launcher.md)) | FR-001, FR-022, FR-037 |
| `OnboardingActivity` | `feature/onboarding/.../` | 위임 화면을 열고 결과를 인텐트로 옮긴다. `updated`도 구분한다. 화면을 연 뒤 `DelegateOpened`를 보낸다. 메인, OS 공유 시트, 백그라운드 전환을 맡는다. 인텐트에서 초대 코드를 읽지 않고, 초대 링크로 열렸는지만 처음 한 번 읽는다 | FR-002, FR-003, FR-007, FR-011, FR-019, FR-026 |
| `OnboardingShell` | `feature/onboarding/.../` | 하단 탭 없이 그래프를 열고 사이드 이펙트를 한 곳에서 받는다. 앞 화면을 백스택에서 지우되 친구 초대에서 폼을 열 때는 남긴다. 루트 `BackHandler`가 앱을 백그라운드로 보낸다 | FR-005, FR-006, FR-007, FR-026, UX-005 |
| `OnboardingInvitationOverlay` | `feature/onboarding/.../flow/component/` | `InvitationStatus`를 그래프 위에 그린다. 입력을 막고, 1초 뒤 진행 표시를 보이고, `MinoConfirmDialog`로 두 확인창을 띄운다 | FR-033, FR-034, UX-007, UX-008, UX-009 |
| `OnboardingFlowViewModel` | `feature/onboarding/.../flow/vm/` | 시작, 전이, 참여, 마치기의 표를 옮긴다([화면 계약](./contracts/onboarding-flow-ui.md) §2). 기록을 화면보다 먼저 한다. 초대는 참여하기 직전에 읽는다. 연달아 온 조작을 버린다. 위임 화면을 연 사실을 `SavedStateHandle`에 둔다 | FR-001~FR-004, FR-019, FR-021, FR-023~FR-026, FR-028~FR-031, FR-032, FR-033, FR-034, FR-036, FR-037, UX-001, UX-002, UX-005 |
| `OnboardingFlowUiState` · `InvitationStatus` · `DelegateScreen` | `feature/onboarding/.../flow/vm/` | 지금 단계, 두 방 ID, 참여의 상태, 기다리는 위임 화면. 단계 수나 진행률은 없다([data-model.md](./data-model.md) §3) | UX-006, UX-007 |
| `ResolveOnboardingStepUseCase` | `core/domain/.../usecase/` | 기록과 세션으로 다음에 볼 단계를 정한다. 비회원에게 공동방 단계를 주지 않는다 | FR-001, FR-004, FR-023, FR-025 |
| `OnboardingProgressRepository` | `core/domain/.../repository/` | 온보딩 기록을 읽고 쓴다. 표면은 그대로다. 세션 ID를 함께 적는 것은 `splash-screen`이 구현한다 | FR-021, FR-022, FR-024, FR-028 |
| `ConfirmLoginProfileUseCase` | `core/domain/.../usecase/` | 로그인한 계정에 프로필이 없으면 기록을 비우고 `PROFILE`을 적는다. 있으면 마친 것으로 적는다([R-031](./research.md)) | FR-022, FR-028 |
| `PendingInvitationRepository` · `AcceptInvitationUseCase` | `core/domain/` | `splash-screen`이 만든다. 온보딩은 읽고, 참여하고, 지운다([초대 계약](../splash-screen/contracts/invitation-acceptance.md)) | FR-029, FR-030, FR-031, FR-036 |
| `RoomRepository.getRoom` | `core/domain/.../repository/` | 튜토리얼을 마칠 때 참여한 방이 남아 있는지 확인한다. 표면은 그대로다 | FR-031 |
| `SessionManager` | `core/data/.../session/` | 로그아웃이나 탈퇴로 세션을 끝낼 때, 세션을 지우기 전에 기억한 초대를 지운다. 만료와 로그인에 따른 교체에서는 남긴다([R-039](./research.md)) | FR-029, FR-030 |
| `ResolveSplashEntryUseCase` · `:feature:splash` | `core/domain/.../usecase/` · `feature/splash/` | `splash-screen`이 만든다. 온보딩을 열지 정하고, 온보딩을 마친 회원의 초대를 처리한다. 온보딩을 멈춘 회원의 초대는 온보딩에 넘긴다. 초대장을 보이지 않는다 | FR-021, FR-022, FR-032, FR-035, FR-037 |
| `InviteViewModel` | `feature/onboarding/.../invite/vm/` | 화면이 열리면 `GetInviteLinkUseCase`로 링크를 준비한다. 실패는 버튼을 눌렀을 때 알리고 다시 만든다 | FR-008, FR-011, FR-012 |
| `InviteRoute` | `feature/onboarding/.../invite/screen/` | 클립보드에 쓰고 안내를 띄운다. 새 안내가 앞의 것을 바꾼다. 화면과 시스템 뒤로가기를 `InviteBackClicked`로 올린다 | FR-012, FR-026, UX-003 |
| `InviteScreen` | `feature/onboarding/.../invite/screen/` | 뒤로가기와 X, 제목, 그림, 본문, 두 버튼. 버튼 영역에 `snackbarAnchor()`를 붙인다. 참여자 목록과 진행률이 없다 | FR-006, FR-009~FR-013, UX-002, UX-003, UX-006 |
| `GetInviteLinkUseCase` · `RoomInvitationRepository` · `InviteLinkBuilder` | `core/domain/`, 구현은 `core/data/` | 방의 초대 코드를 받아 링크를 만든다. 고치지 않는다([링크 계약](./contracts/invite-link.md)) | FR-008 |
| `TutorialStep` · `TutorialTooltip` | `feature/onboarding/.../tutorial/model/` | 단계의 문구, 그림, 캐릭터, 툴팁을 한 값이 든다 | FR-014, FR-027, UX-004 |
| `TutorialRoute` · `TutorialScreen` | `feature/onboarding/.../tutorial/screen/` | 다섯 장을 넘긴다. 자체 `BackHandler`를 두지 않는다. [건너뛰기]와 "꾹 시작하기"는 지금 장에서 갈리고 같은 콜백을 부른다. 도메인을 부르지 않는다 | FR-007, FR-014~FR-020, UX-004, UX-006 |
| `TutorialExampleImage` | `feature/onboarding/.../tutorial/component/` | 그림과 그 위의 `MinoTooltip`을 그린다. 눌러도 반응하지 않는다 | FR-020, FR-027 |
| `MinoScaffold` · `Modifier.snackbarAnchor()` | `core/common/ui/.../scaffold/` | `group-room-form`이 만들고 여기서는 쓰기만 한다. 버튼 위에 스낵바를 띄우고 3초 뒤 거둔다([공용 UI 계약](./contracts/shared-ui.md) §1) | UX-003 |

**위임한 화면이 맡는 것**: 프로필 설정에 건너뛰기와 뒤로가기가 없는 것, 저장 버튼의 활성 조건은 `:feature:profile`이, 첫 공동방 생성의 [건너뛰기]와 시트, 만든 방을 채워 고치는 폼은 `:feature:roomform`이 맡는다(FR-002, FR-003, FR-006, FR-007, FR-026, UX-002). 개인방은 서버가 만든다([R-027](./research.md)).

### 주요 흐름

기록과 화면의 순서는 [onboarding-flow-ui.md](./contracts/onboarding-flow-ui.md) §2의 표가 정한다.

**US1. 일반 가입으로 끝까지 밟는다**

1. 스플래시가 프로필이 없는 회원에게 온보딩을 연다. ViewModel이 기록을 비우고 `PROFILE`을 적은 뒤 프로필 설정을 연다.
2. `ProfileSaved`를 받으면 세션과 초대를 읽는다. 회원이고 초대가 없으므로 `ROOM_FORM`을 적고 폼을 연다.
3. `RoomCreated`를 받으면 방 ID와 `INVITE`를 적고 친구 초대를 연다.
4. X를 누르면 `TUTORIAL`을 적고 튜토리얼을 연다.
5. "꾹 시작하기"를 누르면 완료를 적고 홈을 연다.

**US2. 공동방 만들기를 건너뛴다**

`RoomFormSkipped`를 받으면 `TUTORIAL`을 적고 튜토리얼을 연다. 친구 초대는 열리지 않는다.

**US3. 친구를 초대한다**

1. 화면이 열리면 `InviteViewModel`이 링크를 준비한다. 공유는 Activity가, 복사와 안내는 `InviteRoute`가 한다.
2. 뒤로가기를 누르면 만든 방의 ID를 실어 폼을 연다. 기록은 `INVITE`다. 고치면 아래 남아 있던 친구 초대로 돌아오고, 건너뛰면 방을 둔 채 튜토리얼로 간다([R-035](./research.md)).

**US4. 튜토리얼을 본다**

페이지 하나에서 `TutorialStep`을 골라 번호, 문구, 그림, 툴팁, 점을 함께 그린다. 시스템 뒤로가기는 셸이 받아 앱을 백그라운드로 보낸다.

**US5. 앱을 다시 켠다**

1. 온보딩을 열지는 스플래시가 정한다. 열리면 ViewModel이 기록과 세션으로 단계를 정해 연다.
2. 기록이 `PROFILE`인데 스플래시가 기록을 비우지 않았으면 프로필이 저장된 것이다. 회원은 첫 공동방 생성, 비회원은 튜토리얼을 연다(EC-034).
3. 시스템이 종료했다가 되살린 경우에는 떠 있던 위임 화면의 결과를 기다린다([R-030](./research.md)).

**US6. 둘러보기로 시작한다**

1. 비회원은 프로필을 저장하면 바로 튜토리얼로 간다. 마치면 완료를 적고 기억한 초대를 지운 뒤 홈을 연다.
2. 프로필 설정에서 프로필이 없는 계정으로 로그인하면 `ConfirmLoginProfileUseCase`가 새 세션으로 `PROFILE`을 다시 적는다. 화면은 그대로이고, 저장하면 회원의 순서를 따른다.
3. 프로필이 있는 계정으로 로그인하면 `ProfileSignedIn`을 받는다. 초대가 없으면 홈으로 간다.

**US7. 초대받아 처음 가입한다**

1. `ProfileSaved`를 받으면 `TUTORIAL`을 먼저 적고 참여한다. 1초가 넘으면 진행 표시가 보인다.
2. 참여하면 방 ID를 적고 초대를 지운 뒤 튜토리얼을 연다.
3. 마칠 때 그 방을 한 번 확인한다. 있으면 방 상세를, 없어졌으면 홈과 안내를 연다([R-034](./research.md)).

**US8. 프로필이 있는 회원이 초대로 들어온다**

1. 온보딩을 마친 회원이 링크를 누른 경우와 로그인 화면에서 로그인한 경우는 스플래시가 처리한다.
2. 프로필 설정에서 로그인한 경우는 온보딩이 참여시키고 완료를 적은 뒤 방 상세를 연다.
3. 온보딩 도중에 멈춘 회원이 앱 아이콘으로 다시 켜면 온보딩을 열자마자 참여시키고 튜토리얼로 간다(FR-036).
4. 온보딩 도중에 멈춘 회원이 링크를 누르면 스플래시가 링크로 열었다고 알리며 온보딩을 연다. 참여하면 완료를 적고 튜토리얼 없이 방 상세를 연다(EC-028).

**US9. 참여하지 못한다**

1. 참여할 수 없으면 튜토리얼 전에 확인창을 띄우며 초대를 지운다. [확인]을 누르면 튜토리얼을 거쳐 홈으로 간다.
2. 일시적인 실패면 [다시 시도]와 [나중에 하기]를 보인다. 미루면 초대를 남긴 채 튜토리얼을 거쳐 홈으로 간다. 다음 실행에서 온보딩이나 스플래시가 다시 처리한다.
3. 온보딩 도중에 링크를 누른 회원도 1과 2를 따른다(FR-037). 앞서 다른 초대로 참여한 방이 있으면 홈 대신 그 방으로 간다.
4. 프로필 설정에서 로그인한 회원은 튜토리얼 없이 홈으로 간다. 참여할 수 없다는 안내는 메인이 홈 위에 띄운다.

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-12-31T06:12:51.809Z(목록) · 2026-12-31T06:12:53.694Z(펼침) | 꾹(GGUK) API 1.0.0 | `POST /api/v1/rooms/{roomId}/invitations` jG_createInvitation · `GET /api/v1/rooms/{roomId}` W4_getRoomDetail |

- 초대 링크의 응답은 [invite-link.md](./contracts/invite-link.md) §1에 있다.
- `GET /api/v1/rooms/{roomId}`는 `200`이면 방이 있는 것이고, `403`(`SOCIAL_LOGIN_REQUIRED` · `NOT_ROOM_MEMBER`)과 `404`면 갈 수 없는 것으로 본다. 그 밖의 `400`과 `401`은 확인하지 못한 것이다.
- 초대 미리보기와 참여의 응답은 [invitation-acceptance.md](../splash-screen/contracts/invitation-acceptance.md) §2가 정한다.
- 프로필 저장과 방 만들기, 고치기는 위임한 feature가 부른다.

대응하는 API가 없는 요구사항은 없다.

## 다른 feature와 맞출 것

### 순서

1. `group-room-form`(#344)의 공용 확인창과 스낵바. 별도의 PR로 먼저 넣는다.
2. `splash-screen`(#342)과 `group-room-form`의 나머지. 나란히 진행할 수 있다.
3. 이 feature. 스플래시의 초대 저장소와 참여, 폼의 뒤로가기(FR-026)와 만든 방 고치기를 쓴다.

`splash-screen`만 먼저 배포하지 않고 이 feature까지 `develop`에 들어간 뒤에 배포한다. `EXTRA_ONBOARDING_INVITE_CODE`는 스플래시가 싣지 않게 된 뒤에 지운다.

### 고쳐야 하는 문서

| 문서 | 고칠 곳 | 내용 |
|---|---|---|
| `login` | `blueprint.md`의 `ConfirmLoginProfileUseCase` 책임, `research.md` R-005 | "프로필이 없으면 온보딩 기록을 비우고 `PROFILE`을 적는다"를 더한다 |
| `login` | `blueprint.md`에서 초대 코드를 온보딩에 넘긴다고 적은 곳(`OnboardingFlowViewModel` 줄과 스플래시 전달 문장) | 온보딩은 기억한 초대를 저장소에서 읽는다고 고친다 |
| `anonymous-auth-session` | `data-model.md` §4 「세션과 함께 지우는 로컬 값」 | "기억한 초대: 로그아웃과 탈퇴에서만 지운다. 만료와 로그인에 따른 교체에서는 남긴다"를 더한다 |
| `anonymous-auth-session` | `blueprint.md`의 `SessionManager` 책임과 US6의 순서, `quickstart.md`의 테스트 줄, `research.md` R-022 | 세션을 끝내기 전에 초대를 지우는 순서와 이유를 더한다 |

`profile`의 계약은 그대로 맞는다. 푸시(PR #373)의 게이트 변경은 온보딩이 메인을 여는 길과 겹치지 않는다([R-040](./research.md)).

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차

## 미정 항목

### 확정된 항목

- **Q**: 방 A에 참여한 뒤 튜토리얼에서 방 B의 초대 링크를 눌렀고, 참여를 마치기 전에 꺼진 앱을 다시 켰다. B에 참여할 수 없거나 [나중에 하기]를 누르면 튜토리얼 뒤에 어디로 가는가? → **A**: 이미 참여한 A로 간다([R-042](./research.md)).
- **Q**: 서버가 공동방을 만든 뒤 앱이 그 결과를 기록하기 전에 꺼졌다. 다시 켰을 때 방이 둘이 되는 것을 막는가? → **A**: 막지 않는다. 드문 경우로 받아들인다([R-041](./research.md)).
- **Q**: 온보딩 도중에 초대 링크를 눌렀는데 참여하지 못하면 어디로 가는가? → **A**: 앱을 다시 켠 때와 같이 튜토리얼을 거쳐 홈으로 간다(FR-037, [R-043](./research.md)).
