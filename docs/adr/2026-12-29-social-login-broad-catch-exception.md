# 소셜 로그인의 세 지점은 예외를 종류와 무관하게 잡는다 (P-005의 예외)

- **상태**: Proposed
- **작성일**: 2026-12-29
- **작성자**: full_avocado

## 컨텍스트

[헌법](../constitution.md) P-005는 예상 가능한 실패만 `MinoDomainException`으로 매핑하고 프로그래머 버그는 잡지 않고 전파하도록 하며, 예외는 문서에 기록된 것만 인정한다. [에러 처리 컨벤션](../conventions/error_handling.md)도 매핑을 화이트리스트 열거로 한정한다.

소셜 로그인에는 이 규칙을 그대로 따르기 어려운 곳이 세 군데 있다. 이 문서는 그 예외를 기록하며, 아직 팀 리뷰를 거치지 않았다.

## 결정

다음 세 곳에서만 `catch (e: Exception)`을 허용한다.

| 지점 | 잡은 뒤 | 이유 |
|---|---|---|
| `SocialLoginClient`의 구현 | `SocialLoginOutcome.Failed` | 카카오·구글 SDK가 던지는 예외의 종류가 약속돼 있지 않다 |
| `SocialLoginInitializer` | 로그를 남기고 계속한다 | `Application.onCreate`에서 불려, 초기화 실패가 앱 시작을 죽인다 |
| `LoginUseCase`의 로그인 전후 user id 조회 | `null`, 계정 구분은 `UNKNOWN` | 안내 문구용 조회가 이미 끝난 로그인을 실패로 만들면 안 된다 |

- 코루틴에서 도는 두 곳은 `CancellationException`을 먼저 다시 던진다. `SocialLoginInitializer`는 `suspend`가 아니라 해당하지 않는다.
- `LoginUseCase`에서 로그인 호출 자체의 실패는 잡지 않고 그대로 전파한다.
- 다른 곳에 같은 방식을 쓰려면 이 문서를 근거로 삼지 않고 따로 기록한다.

## 근거

- 예외 목록을 열거할 수 없는 SDK에 화이트리스트를 쓰면, 빠뜨린 종류 하나가 정상 유저 시나리오를 CEH로 보낸다. 이것도 P-005 위반이다. SDK 호출이 모두 지나는 한 곳에서 바꾸면 잡는 범위가 가장 좁다.
- 카카오 SDK를 초기화하지 못해도 카카오 로그인만 실패하면 된다. 로그인과 무관한 기능까지 막을 이유가 없다.
- `:core:domain`은 `:core:error-handling`에 의존하지 않아 `LoginUseCase`에서 `MinoDomainException`만 골라 잡을 수 없다.

## 결과

- 이 구간에 우리 버그가 있어도 로그인 실패나 `UNKNOWN`으로 보이고, CEH와 리포터에 닿지 않는다.
- `SocialLoginClient`와 `SocialLoginInitializer`는 잡은 예외를 `Log.w`로 남긴다. `LoginUseCase`의 조회 실패는 로그도 남지 않는다.
- `KakaoLoginClient`가 카카오톡 로그인 실패를 카카오계정 로그인으로 잇는 곳은 카카오 SDK 예외(`KakaoSdkError`)만 잡으므로 이 예외에 들지 않는다.
- 팀이 받아들이면 상태를 `Accepted`로 바꾼다. 받아들이지 않으면 세 곳을 고친다.

## 고려한 대안

- **SDK 예외를 종류별로 열거해 매핑한다**: P-005와 컨벤션에 그대로 맞는다. 그러나 약속된 목록이 없어 빠진 종류를 미리 알 수 없다.
- **`:core:domain`이 `:core:error-handling`에 의존하게 한다**: `LoginUseCase`가 도메인 예외만 잡을 수 있다. 그러나 조회 한 곳 때문에 도메인 레이어의 의존 방향이 바뀐다.
- **초기화 실패를 전파한다**: 설정 오류가 바로 드러난다. 그러나 소셜 로그인을 쓰지 않는 사용자의 앱까지 열리지 않는다.
