# 인증 실패의 `errorCode`는 `ApiService`가 아니라 세션 계층이 읽는다

- **상태**: Accepted
- **작성일**: 2026-12-29
- **작성자**: full_avocado

## 컨텍스트

[에러 본문 ADR](2026-08-28-error-body-type-and-no-error-code-leaf.md)은 `errorCode`를 도메인 예외로 올리지 않고, 읽어야 하면 해당 `ApiService`의 지역 catch 안에 가두기로 했다. 당시 읽는 곳은 `GET /users/me` 하나였고, 판정의 결과도 그 엔드포인트의 반환값(`null`)으로 끝났다.

세션을 꾹 서버가 발급하게 되면서 전제가 달라졌다. 401이 여러 뜻을 겸하고(`UNAUTHORIZED`, `TOKEN_EXPIRED`, `INVALID_REFRESH_TOKEN`, `INVALID_SOCIAL_TOKEN`, `USER_NOT_REGISTERED`), 뜻에 따라 토큰을 갱신하거나 세션을 끝내야 한다. 최종 거부가 아닌 401로 세션을 끝내면 비회원은 기록을 되찾을 수 없다.

## 결정

세션을 바꾸는 판정에 쓰는 `errorCode`는 `:core:data`의 `SessionManager`와 신원 증명 첨부 플러그인이 읽는다. 판정 표는 [인증 API 계약](../specs/anonymous-auth-session/contracts/auth-api.md)이 소유한다.

에러 본문 ADR의 나머지는 그대로다. `errorCode`를 `MinoDomainException`의 리프로 만들지 않고, 본문 타입은 `ErrorResponse` 하나이며, 본문을 읽지 못하면 원래의 실패를 전파한다. 세션과 무관한 엔드포인트별 정책은 계속 `ApiService`가 맡는다.

## 근거

- 판정의 결과가 반환값이 아니라 세션의 전이다. 같은 `UNAUTHORIZED`도 로그아웃, 로그인, 이어받기에서 처리가 다르고, 갱신과 재요청은 세션 잠금 안에서 해야 한다. `ApiService`는 세션을 모른다.
- 만료는 모든 엔드포인트에서 일어난다. `ApiService`마다 지역 catch를 두면 하나만 빠뜨려도 그 요청은 갱신되지 않는다.

## 결과

- Ktor의 응답 타입이 `session/` 패키지까지 올라온다. `:core:data` 밖으로는 나가지 않는다.
- `errorCode`를 읽는 곳이 `UserApiService`, `SessionManager`, 첨부 플러그인 셋이 된다. 그 밖의 곳에서 읽으려면 에러 본문 ADR의 기준을 따른다.

## 고려한 대안

**`AuthApiService`가 판정해 결과 타입으로 돌려준다.** Ktor 타입이 `ApiService` 위로 올라가지 않는다. 그러나 호출마다 결과 타입이 생기고, 첨부 플러그인은 어차피 본문을 직접 읽어야 해 판정 지점이 하나로 모이지 않는다. 기각.
