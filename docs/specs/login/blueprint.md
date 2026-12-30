---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.2.0 }
created: 2026-12-29
updated: 2026-12-29
---
# 설계: 로그인

## 요약

카카오와 구글 SDK로 ID 토큰을 받아 이미 있는 `SessionRepository.login`에 넘긴다. 로그인 화면과 로그인 시트는 모두 `:feature:login`의 `LoginActivity`가 그린다. 다른 화면은 `LoginLauncher`로 열고 결과만 받으므로 SDK, 실패 처리, 로그인 뒤 프로필 확인이 한 곳에만 있다. 공동방 만들기의 로그인 안내는 진입점마다 두지 않고 모든 진입점이 지나는 `RoomFormActivity`가 맡는다.

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1
- **주요 의존성**: Jetpack Compose, Hilt, `:core:domain`의 `SessionRepository`. 새로 더하는 것은 `com.kakao.sdk:v2-user` 2.26.0(카카오 Maven 저장소 필요), `androidx.credentials:credentials`와 `credentials-play-services-auth` 1.6.0, `com.google.android.libraries.identity.googleid:googleid` 1.2.1([R-002](./research.md))
- **저장소**: 새로 저장하는 값이 없다. 온보딩 완료 표시만 기존 `OnboardingProgressRepository`로 남긴다
- **테스트**: JUnit, `kotlinx-coroutines-test`, `./gradlew :feature:login:testDebugUnitTest`
- **제약**: 앱 키와 클라이언트 ID가 저장소에 없다. 없어도 빌드되고, 로그인만 실패로 안내한다([R-003](./research.md))

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| P-001 단일 출처 문서화 | 지킴 | 세션 동작은 [세션 계약](../anonymous-auth-session/contracts/session-repository.md)을, 화면 전환 값은 [login-launcher.md](./contracts/login-launcher.md)를 가리킨다 |
| P-002 레이어 경계와 의존 방향 | 지킴 | 다른 feature는 `:core:navigation`의 `LoginLauncher`만 안다. SDK 의존은 `:feature:login`에만 있다 |
| P-003 결정과 실패의 기록 | 지킴 | SDK 채택과 시트의 Activity화는 구현과 함께 ADR로 남긴다 |
| P-004 명세 선행 | 지킴 | spec 1.0.0의 요구사항만 맡는다. API가 주지 않는 정보는 [R-006](./research.md)·[R-007](./research.md)에 차이를 적었다 |
| P-005 컨벤션은 게이트 | 지킴 | SDK 예외는 `SocialLoginClient`에서 결과 타입으로 바꾸고, 서버 실패는 `MinoDomainException`으로 소비한다 |

## 구조

```text
settings.gradle.kts                    카카오 Maven 저장소
gradle/libs.versions.toml
core/common/ui/src/main/
├── java/.../component/login/          LoginSheet, LoginTermsNotice
└── res/values/themes.xml              Theme.Mino.Transparent (sharereceiver에서 옮김)
core/domain/src/main/kotlin/.../
├── model/LoginResult.kt
└── usecase/{LoginUseCase,ConfirmLoginProfileUseCase}.kt
core/navigation/.../activity/launcher/LoginLauncher.kt
feature/login/
├── build.gradle.kts · consumer-rules.pro · src/main/AndroidManifest.xml
└── src/main/java/team/mino/feature/login/
    ├── auth/{SocialLoginClient,KakaoLoginClient,GoogleLoginClient,SocialLoginInitializer}.kt
    ├── LoginActivity.kt
    └── main/{screen,vm}/
app/.../MinoApplication.kt             SocialLoginInitializer 호출
feature/{splash,onboarding,profile,roomform,room,home,mypage,notifications}/   호출부
.github/workflows/{cd-qa,cd-internal}.yml   키 주입
```

**구조 결정**: 시트를 화면마다 그리면 SDK와 실패 처리를 다섯 feature가 나눠 갖거나 feature끼리 의존해야 한다. 투명한 Activity 하나로 두면 아래 화면이 그대로 남으면서 로직은 한 벌이다([R-001](./research.md)).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `LoginLauncher` | `core/navigation` | 여는 맥락과 결과 값의 계약([login-launcher.md](./contracts/login-launcher.md)) | FR-013, FR-024 |
| `LoginActivity` | `feature/login` | `Theme.Mino.Transparent`. 맥락이 화면이면 불투명 배경의 `LoginScreen`, 시트면 `LoginSheet`를 그린다. 시스템 뒤로가기는 앱 시작이면 백그라운드로, 나머지는 `RESULT_CANCELED`로 닫는다 | FR-001, FR-015, FR-025, UX-004 |
| `SocialLoginClient` | `feature/login/auth` | `suspend fun requestIdToken(activity: Activity, provider: SocialProvider): SocialLoginOutcome`. 결과는 `Success(idToken)`, `Cancelled`, `Failed(isNetwork)`이며 예외를 밖으로 내지 않는다. 카카오는 카카오톡이 있으면 먼저 쓰고, 취소가 아닌 실패면 카카오계정으로 다시 연다. 키가 비어 있거나 `idToken`이 없으면 `Failed` | FR-002, FR-006, EC-001 |
| `SocialLoginInitializer` | `feature/login/auth` | `KakaoSdk.init`. 인증 화면이 뜬 채 프로세스가 죽었다 살아나도 초기화돼 있도록 `Application`에서 부른다 | FR-002 |
| `LoginUseCase` | `core/domain` | `suspend operator fun invoke(credential): LoginResult`. 로그인 전후의 서버 user id를 비교해 `accountKind`(`NEW`·`EXISTING`·`UNKNOWN`)를 정한다([R-006](./research.md)). 전후 조회의 실패는 로그인의 실패로 다루지 않는다 | FR-018, FR-019, UX-005 |
| `ConfirmLoginProfileUseCase` | `core/domain` | `suspend operator fun invoke(): Boolean`. `refreshProfile()` 뒤 프로필 유무를 돌려준다. 있으면 온보딩 완료를 기록한다. 실패는 그대로 던진다 | FR-003, FR-008, FR-022, 세션 S-8 |
| `LoginViewModel` | `feature/login/main/vm` | 단계 `Idle → Authenticating(provider) → SigningIn(provider) → ConfirmingProfile`을 갖고, `Idle`이 아니면 입력을 버린다. 열렸을 때 이미 회원이면 로그인하지 않고 프로필 확인부터 한다. 세션이 끝난 이유의 안내는 이미 구현돼 있어 그대로 둔다 | FR-005, FR-007, FR-010 ~ FR-012, UX-002, UX-003, UX-007 ~ UX-010 |
| `LoginSheet` · `LoginTermsNotice` | `core/common/ui` | 시트에 진행 중 표시와 닫기 막기를 더한다. 약관 안내는 두 문구에 링크를 걸며, 둘 다 약관과 처리방침이 함께 있는 기존 노션 문서를 연다. 로그인 수단 추가 시트에는 보이지 않는다 | FR-007, FR-009, FR-013, UX-001, UX-006 |
| `RoomFormActivity` | `feature/roomform` | 생성 모드이고 회원이 아니면 폼보다 먼저 `create_room` 시트를 연다. 로그인하면 폼을, 닫으면 `RESULT_CANCELED`로 끝낸다. 온보딩에서는 시트 없이 `skipped`로 끝낸다([R-004](./research.md)). 폼 안의 mock 로그인은 없앤다 | FR-014, UX-005, SC-004, SC-006 |
| `SplashViewModel` | `feature/splash` | 초대 코드가 있고 회원이 아니면 진입 지점과 무관하게 로그인 화면을 연다. 돌아왔는데 여전히 비회원이면 다시 열지 않고 참여 없이 진행한다. mock 시트는 없앤다 | FR-003, FR-004, FR-011, EC-005 |
| `OnboardingFlowViewModel` | `feature/onboarding` | 초대 코드는 회원일 때만 참여에 쓴다. 비회원이 프로필을 저장하면 튜토리얼로 간다. 프로필 화면에서 기존 회원으로 로그인했다는 결과를 받으면 초대가 있을 때는 참여 뒤 그 방, 없으면 홈으로 간다 | FR-004, FR-010, FR-011, FR-016 |
| `ProfileViewModel` · `ProfileActivity` | `feature/profile` | 온보딩 진입이고 비회원이면 로그인 버튼을 보인다. 프로필이 없는 계정이면 입력을 그대로 두고, 있으면 저장하지 않고 닫으며 그 사실을 결과로 알린다 | FR-016, FR-017 |
| `RoomListViewModel` · `HomeViewModel` | `feature/room` · `feature/home` | 비회원이 개인방이 아닌 방을 고르면 열지 않고 `legacy_room` 로그인을 요청한다. 로그인하면 방 목록을 다시 받아 그 방을 연다. 없어졌으면 안내하고 홈에 둔다 | FR-023, FR-024, EC-015 |
| `MyPageViewModel` | `feature/mypage` | 회원 여부를 `observeState()`로 읽고, 로그인 버튼은 `my_page` 시트를 연다. mock 로그인을 없앤다 | FR-013, UX-005 |
| `HomeViewModel` · `NotificationViewModel` | `feature/home` · `feature/notifications` | `Active.id`가 바뀌면 들고 있던 것을 버리고 처음부터 조회한다. 방 목록, 방 상세, 마이페이지는 다시 보일 때 이미 조회한다 | FR-019 ~ FR-021, 세션 S-7 |

기록을 옮기고 중복 장소와 코멘트를 합치는 일(FR-018 ~ FR-020)은 서버가 한다. 세션을 응답 뒤에만 바꾸는 일(FR-021)은 `SessionRepository.login`이 이미 보장한다.

### 주요 흐름

**US1. 로그인 화면**

1. 스플래시가 세션이 없거나, 초대 코드가 있는데 회원이 아니면 `LoginLauncher`를 `start`로 연다.
2. 버튼을 누르면 `SocialLoginClient`가 ID 토큰을 받는다. 취소면 `Idle`로 돌아가고, 실패면 스낵바를 띄운다.
3. `LoginUseCase`, `ConfirmLoginProfileUseCase` 순으로 부르고 `RESULT_OK`로 닫는다.
4. 로그인은 됐는데 프로필 확인이 실패하면 [다시 시도]만 있는 대화상자를 띄운다. 다시 시도는 프로필 확인만 되풀이한다. 이미 회원이라 `login`을 다시 부르면 앱이 죽는다(세션 계약 §1).
5. 스플래시가 진입 판정을 다시 한다. 프로필이 있으면 완료 표시가 이미 남아 홈으로, 없으면 온보딩으로 간다. 초대 코드가 있으면 기존 참여 경로를 탄다.

**US2. 둘러보기**

1. 초대로 열린 화면이면 확인 대화상자를 먼저 띄운다. [로그인하기]는 대화상자만 닫는다.
2. `StartGuestSessionUseCase`를 부르고 성공하면 닫는다. 이미 비회원이면 아무 일도 하지 않고 성공한다.
3. 스플래시가 초대 코드를 온보딩에 그대로 넘긴다. 온보딩은 비회원인 동안 쓰지 않고 들고 있어, 프로필 화면에서 로그인하면 초대 순서로 이어진다.

**US3. 로그인 시트**

1. 호출자가 맥락을 실어 연다. 투명한 창이라 아래 화면과 입력이 그대로 남는다.
2. 실패 안내는 시트 안의 스낵바로 보인다. 로그인이 도는 동안에는 시트를 닫을 수 없다.
3. 결과의 수단과 `accountKind`로 `RoomFormActivity`와 마이페이지가 완료 스낵바를 고른다. `UNKNOWN`이면 첫째 줄만 보인다.

**US4. 기록 이전**

1. 비회원 세션이 있는 채 `SigningIn`이 1초를 넘으면 가운데에 옮기는 중임을 보인다.
2. 이때 서버가 5xx로 실패하면 옮기기 실패 대화상자를, 그 밖의 실패면 로그인 실패 스낵바를 띄운다([R-007](./research.md)).
3. 대화상자의 [다시 시도]는 ID 토큰부터 새로 받는다. 받아 둔 토큰은 만료됐을 수 있다.

**US5. 예전 공동방**

1. 방 카드, 알림과 푸시가 남긴 방·장소 요청, 홈의 방 시트가 모두 방을 열기 전에 회원 여부와 방 종류를 본다.
2. `legacy_room`으로 연 화면은 둘러보기를 숨기고 X를 보인다. X와 뒤로가기는 비회원인 채로 돌아온다.

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-12-29T04:54:41.954Z | gguk | `POST /api/v1/auth/login` OG_login |

요청과 응답의 처리는 [세션의 auth-api.md](../anonymous-auth-session/contracts/auth-api.md)가 이미 갖고 있어 다시 적지 않는다. spec과 어긋나는 점은 하나다. **응답만으로는 새 계정인지, 기록을 옮겼는지, 옮기다 실패했는지 알 수 없다**([R-006](./research.md)·[R-007](./research.md)).

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [contracts/](./contracts/): `LoginLauncher`의 진입 인자와 결과
- [quickstart.md](./quickstart.md): 콘솔 설정과 검증 절차
