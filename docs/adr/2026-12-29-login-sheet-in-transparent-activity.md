# 로그인 시트는 컴포저블로 공유하지 않고 `:feature:login`의 투명 Activity로 띄운다

- **상태**: Accepted
- **작성일**: 2026-12-29
- **작성자**: full_avocado

## 컨텍스트

로그인은 앱 시작의 전체 화면뿐 아니라 공동방 만들기, 마이페이지, 온보딩에서 시트로도 열린다. 시트를 쓰는 곳이 여러 feature에 흩어져 있고, [소셜 로그인 SDK](2026-12-29-social-login-sdk-kakao-credential-manager.md)는 Activity를 요구한다. mock 단계에서는 화면마다 `LoginSheet` 컴포저블을 직접 그렸다.

## 결정

`:feature:login`의 `LoginActivity`에 투명 테마(`Theme.Mino.Transparent`)를 입히고, 로그인 화면과 시트를 모두 여기서 그린다.

- 호출자는 `:core:navigation`의 `LoginLauncher`를 `resultLauncher`로 열고 결과를 받는다. 여는 맥락(`EXTRA_LOGIN_ENTRY`)이 화면과 시트를 가른다.
- `LoginActivity`는 다음 행선지를 정하지 않는다. 결과를 받은 호출자가 정한다.
- 다른 feature는 로그인하려고 `LoginSheet`를 직접 그리지 않는다. 마이페이지 계정 화면의 로그인 수단 추가 시트는 로그인이 아니라 이 결정의 대상이 아니며, 지금은 mock으로 남아 있다.

인자와 결과의 계약은 [login-launcher.md](../specs/login/contracts/login-launcher.md)가, 상세 근거는 [research.md](../specs/login/research.md) R-001이 소유한다.

## 근거

- 취소, 실패, 중복 입력, 프로필 확인을 한 번만 만든다.
- SDK 의존과 Activity 요구가 `:feature:login` 밖으로 나가지 않는다.
- 창이 투명해 호출한 화면이 시트 뒤에 그대로 보인다. `ShareReceiverActivity`에 선례가 있다.
- feature 간 전환을 Launcher 계약으로 두는 [기존 결정](2026-08-01-single-module-navigation-contract.md)과 같은 방식이라 새 모듈이 필요 없다.

## 결과

- 로그인 결과가 `Intent` extra로 오간다. 값을 더하려면 `LoginLauncher`의 상수와 계약 문서를 함께 고친다.
- 시트가 떠 있는 동안 호출한 화면은 다른 Activity 아래에서 일시 정지 상태가 된다.
- 창이 투명하므로 전체 화면으로 열 때는 화면이 배경을 직접 그려야 한다.

## 고려한 대안

**화면마다 `LoginSheet`를 그리고 로그인 로직은 공용 모듈에 둔다.** Activity 전환이 없다. 그러나 모듈이 하나 늘고, 시트를 쓰는 ViewModel마다 같은 진행·실패 상태가 생긴다. 기각.
