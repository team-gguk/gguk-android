# 소셜 로그인은 카카오 SDK와 Credential Manager로 ID 토큰만 받는다

- **상태**: Accepted
- **작성일**: 2026-12-29
- **작성자**: full_avocado

## 컨텍스트

카카오와 구글 로그인을 넣는다. [세션은 꾹 서버가 발급](2026-12-29-mino-server-issued-session.md)하므로 앱이 서버에 넘길 것은 각 제공자의 ID 토큰뿐이다. 어떤 SDK로 그 토큰을 받을지 정해야 했다.

## 결정

- **카카오**: 카카오 SDK의 `com.kakao.sdk:v2-user`를 쓴다. 카카오톡이 있으면 먼저 쓰고, 취소가 아닌 실패면 카카오계정 로그인으로 잇는다.
- **구글**: Credential Manager(`androidx.credentials`)의 `GetSignInWithGoogleOption`을 쓴다.
- **`googleid`는 1.2.0으로 둔다.** 1.2.1은 Kotlin 2.4로 컴파일돼 이 프로젝트의 Kotlin 2.2가 읽지 못한다. Kotlin을 올릴 때 함께 올린다.
- SDK 의존은 `:feature:login`에만 둔다.

버전은 `gradle/libs.versions.toml`이, 상세 근거는 [research.md](../specs/login/research.md) R-002가 소유한다.

## 근거

- 카카오 SDK는 카카오톡 인증과 웹 인증을 모두 다루는 공식 경로다.
- `GetSignInWithGoogleOption`은 버튼을 눌러 시작하는 구글 로그인의 공식 경로다.
- 둘 다 ID 토큰을 바로 준다. 서버가 받는 값과 같아 중간 변환이 없다.

## 결과

- 두 SDK 모두 Activity를 요구한다. 로그인 UI를 어디에 둘지는 [로그인 Activity ADR](2026-12-29-login-sheet-in-transparent-activity.md)이 정한다.
- 카카오 SDK가 저장하는 access·refresh 토큰은 ID 토큰을 꺼낸 뒤 바로 지운다. 카카오 API를 부르게 되면 이 방침을 다시 정한다.
- 카카오 콘솔에서 OpenID Connect를 켜야 한다. 꺼져 있으면 인증에 성공해도 ID 토큰이 없어 로그인 실패로 끝난다.
- `KAKAO_NATIVE_APP_KEY_QA`·`KAKAO_NATIVE_APP_KEY_PROD`(카카오는 패키지명마다 키를 따로 쓴다)와 `GOOGLE_WEB_CLIENT_ID`가 빌드에 필요하다. 없어도 빌드는 되고 해당 로그인만 실패한다.
- nonce는 보내지 않는다. 로그인 API에 받을 자리가 없다.

## 고려한 대안

- **Firebase Auth의 구글 로그인**: Firebase 토큰을 만들어 서버가 받는 값과 다르다. 기각.
- **카카오를 웹 인증만으로 직접 구현**: SDK 의존이 없지만 카카오톡 로그인을 잃는다. 기각.
