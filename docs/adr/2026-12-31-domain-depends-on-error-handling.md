# `:core:domain`은 `:core:error-handling`에 의존하고, UseCase는 결과를 가를 때만 도메인 예외를 골라 잡는다

- **상태**: Accepted
- **작성일**: 2026-12-31
- **작성자**: Jaesung Lee

## 컨텍스트

초대에 참여하는 `AcceptInvitationUseCase`는 서버의 답을 둘로 갈라야 한다. `400`·`403`·`404`는 다시 시도해도 참여할 수 없는 초대이고, 연결 실패와 그 밖의 코드는 다시 시도할 수 있는 실패다([초대 참여 계약](../specs/splash-screen/contracts/invitation-acceptance.md) §2). 앱을 켰을 때 갈 곳을 정하는 `ResolveSplashEntryUseCase`도 도메인 예외로 실패했을 때만 세션을 다시 읽는다([도착지 판정 계약](../specs/splash-screen/contracts/splash-entry-decision.md) §3). 둘 다 `MinoDomainException`의 타입을 알아야 한다.

그런데 이 의존을 두고 기록이 갈려 있었다.

- [에러 처리 2단 구조 ADR](2026-07-25-error-handling-two-tier-convention.md)은 `core:domain`이 의존할 수 있어야 한다는 이유로 `:core:error-handling`을 Kotlin JVM 모듈로 두었다. 실제로 의존하지는 않았다.
- `core/domain/README.md` §8은 `:core:common:kotlin`만 허용했다.
- [소셜 로그인 예외 ADR](2026-12-29-social-login-broad-catch-exception.md)(`Proposed`)은 이 의존을 대안으로 검토하고 고르지 않았다.

## 결정

- `:core:domain`이 `:core:error-handling`에 `implementation`으로 의존한다.
- UseCase는 실패의 종류에 따라 **결과가 달라질 때만** `MinoDomainException`을 잡는다. 필요한 리프만 잡고, 나머지는 받은 예외를 그대로 던진다.
- `:core:domain`에서 `DomainErrorEmitter`와 `UncaughtErrorHandler`는 쓰지 않는다. 화면에 알리는 통로라 ViewModel과 셸의 몫이다.

## 근거

**2026-12-29 ADR의 판단이 달라진 이유**

그 ADR은 "조회 한 곳 때문에 도메인 레이어의 의존 방향이 바뀐다"며 이 의존을 고르지 않았다. 그때의 전제 둘이 이번에는 맞지 않는다.

| | 2026-12-29의 `LoginUseCase` | 이번의 두 UseCase |
|---|---|---|
| 필요한 곳 | 한 곳 | 두 곳. 앱 진입과 초대 참여라는 주 흐름이다 |
| 실패를 가르는 이유 | 가르지 않는다. 어떤 실패든 안내 문구용 구분을 `UNKNOWN`으로 둔다 | 종류에 따라 사용자가 갈 곳과 초대를 남길지가 달라진다 |
| 종류와 무관하게 잡으면 | 안내 문구만 덜 정확해진다. 로그인은 이미 끝났다 | 연결이 잠깐 끊긴 것이 "참여할 수 없는 초대"가 되어 초대를 잃거나, 버그가 정상 흐름으로 보인다 |

뒤의 결과는 헌법 P-005가 막는 것이라, 이번에는 넓게 잡는 예외로 풀 수 없다.

의존 방향에 대한 걱정은 이렇게 본다. `:core:error-handling`은 어느 모듈에도 의존하지 않는 Kotlin JVM 모듈이다. 도메인이 Android나 데이터 계층을 알게 되지 않고, 순환도 생기지 않는다. 저장소 인터페이스가 실패를 `MinoDomainException`으로 던지는 것은 이미 도메인의 약속이므로, 그 타입을 아는 것은 숨어 있던 약속을 드러내는 것이다.

## 결과

- `core/domain/README.md` §8과 `docs/architecture/modularization.md`의 의존 그래프를 함께 고쳤다.
- 2026-12-29 ADR의 결정은 바꾸지 않는다. 그 ADR은 소셜 로그인의 세 지점에서 넓게 잡는 것을 정한 것이고 아직 `Proposed`다. 다만 `LoginUseCase`가 `MinoDomainException`만 골라 잡을 수 없다는 근거는 이제 맞지 않는다. 그곳을 좁힐지는 그 ADR을 검토할 때 정한다.
- 이 의존을 이유로 UseCase가 실패를 습관처럼 잡으면 안 된다. 결과가 달라지지 않는 실패는 지금처럼 전파하고 ViewModel이 소비한다([에러 처리 컨벤션](../conventions/error_handling.md) §4).

## 고려한 대안

- **`:core:data`에서 분류하고 저장소가 분류된 결과를 돌려준다**: 도메인의 의존이 그대로다. 그러나 `ResolveSplashEntryUseCase`는 여러 저장소의 실패를 한꺼번에 다루므로 이 방법으로 풀리지 않고, 어떤 응답이 "참여할 수 없음"인지라는 규칙이 데이터 계층으로 내려간다.
- **UseCase에서 예외를 종류와 무관하게 잡는다**: 의존을 더하지 않아도 된다. 그러나 일시적 실패와 버그를 "참여할 수 없음"과 구분하지 못한다.
- **ViewModel에서 분류한다**: feature 모듈은 이미 `MinoDomainException`을 안다. 그러나 스플래시와 온보딩이 같은 분류를 각자 갖게 된다.
