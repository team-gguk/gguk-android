# 세션은 꾹 서버가 발급하고, 앱이 토큰을 백업에서 빠지는 전용 DataStore에 보관하며 갱신한다

- **상태**: Accepted
- **작성일**: 2026-12-29
- **작성자**: full_avocado

## 컨텍스트

[Firebase 익명 인증 ADR](2026-08-22-firebase-anonymous-auth-session.md)은 세션의 발급·저장·갱신을 Firebase SDK에 맡기고, 앱은 토큰을 저장하지 않기로 했다. 당시에는 비회원뿐이었고, 서버가 세션을 발급하는 방식은 서버 작업이 먼저 필요해 배제했다.

소셜 로그인과 비회원 기록 이전이 들어오면서 서버가 세션을 소유하고 access·refresh 토큰 쌍을 발급하게 되었다. 갱신 주체가 앱이 되므로 refresh 토큰을 앱이 보관해야 한다. 이는 [Preferences DataStore ADR](2026-07-27-preferences-datastore-local-storage.md)이 평문 저장을 재검토하기로 한 조건(실제 자격 증명의 저장)에도 해당한다.

## 결정

- **발급**: 비회원과 회원 모두 꾹 서버가 발급한 토큰 쌍을 세션으로 쓴다. Firebase Authentication은 이전 버전에서 만든 세션을 이어받을 때만 쓰고, 이어받은 뒤 로그아웃한다.
- **보관**: 토큰은 `Context.noBackupFilesDir` 아래의 세션 전용 `DataStore<Preferences>` 파일에 암호화 없이 저장한다. 공유 파일 `mino_preferences`에는 넣지 않는다. 토큰은 `:core:data` 밖으로 내보내지 않는다.
- **갱신**: 자체 Ktor 플러그인이 access 토큰을 붙이고, 서버가 만료로 거절한 401을 받은 뒤에 갱신해 한 번만 다시 보낸다. 만료 시각을 보고 미리 갱신하지 않는다. 갱신은 `Mutex`로 직렬화한다.

이전 ADR에서 다음은 그대로 이어받는다. Firebase 의존은 `:core:data`에만 두고, 인증 전용 모듈을 만들지 않는다. 신원 증명은 요청 host가 `API_BASE_URL`의 host와 같을 때만 붙인다. `ANDROID_ID`로 사용자를 구분하지 않는다. 백업에서 `sharedpref`를 제외한다.

상세 근거는 [research.md](../specs/anonymous-auth-session/research.md) R-017·R-018·R-020이, 첨부와 갱신의 계약은 [identity-proof-attachment.md](../specs/anonymous-auth-session/contracts/identity-proof-attachment.md)가 소유한다.

## 근거

- **발급**: 서버는 예전 Firebase ID 토큰을 받으면 같은 사용자의 토큰 쌍을 돌려준다. 이전 ADR이 걱정한 "인증 제공자를 바꾸면 기존 사용자가 소멸한다"는 문제가 이어받기로 풀린다.
- **보관 위치**: 백업 규칙은 `sharedpref`만 제외하므로 `mino_preferences`에 넣은 토큰은 백업에 실린다. `noBackupFilesDir`은 시스템이 백업과 기기 이전에서 뺀다. 세션 값을 `edit` 한 번에 쓰므로 교체도 원자적이다.
- **암호화하지 않음**: Keystore 키가 손상되면 토큰을 읽지 못하고, 비회원은 기록을 되찾을 방법이 없다. 루팅된 기기에서의 노출보다 이 손실을 더 크게 보았다.
- **401 뒤 갱신**: 기기 시계가 틀리면 만료 시각 판정이 매 요청 갱신으로 이어진다. 401은 서버의 판정이라 시계와 무관하다. 비용은 만료마다 왕복이 한 번 느는 것이다.
- **직렬화**: 오래된 refresh 토큰을 다시 쓰면 서버가 세션을 폐기한다. 앱은 단일 프로세스라 `Mutex`로 충분하다.

## 결과

- 루팅되었거나 앱 데이터가 노출된 기기에서는 refresh 토큰을 읽을 수 있다. 이 위험을 수용한다.
- DataStore 인스턴스가 둘이 된다. 세션 외의 값은 계속 공유 인스턴스에 저장한다.
- 서버가 갱신한 뒤 앱이 저장하기 전에 죽거나 연결이 60초 넘게 끊기면 다음 갱신이 거부되어 세션이 끝날 수 있다. 앱만으로는 막을 수 없다(R-024).
- `firebase-auth` 의존은 이어받기 때문에 남는다. 기존 계정의 초기화 기한(2027-02-28)이 지난 뒤 별도 이슈로 제거한다.
- 사용자 구분이 필요한 코드는 `AnonymousAuthRepository` 대신 [`SessionRepository`](../specs/anonymous-auth-session/contracts/session-repository.md)를 쓴다.
- 재시도를 화면이 소유한다는 [ADR](2026-08-22-session-retry-owned-by-caller.md)은 유지한다. 401의 뜻을 가르는 곳은 [`errorCode` ADR](2026-12-29-session-layer-reads-auth-error-code.md)이 정한다.

## 고려한 대안

**비회원은 Firebase, 회원만 꾹 토큰을 쓴다.** 세션의 출처가 둘이 되고, 서버의 기록 이전이 꾹 access 토큰을 요구한다. 기각.

**`firebase-auth` 의존을 바로 제거한다.** 업데이트한 기존 사용자가 기록을 잃는다. 기각.

**공유 `mino_preferences`에 저장하고 백업 규칙을 추가한다.** 파일 전체를 제외하면 다른 설정의 백업까지 끊긴다. 기각.

**Android Keystore로 암호화한다.** 키가 손상되면 비회원이 기록을 되찾을 수 없다. 기각.

**EncryptedSharedPreferences를 쓴다.** DataStore ADR이 지원 중단을 이유로 이미 기각했다. 기각.

**`ktor-client-auth`의 `bearer`를 쓴다.** 토큰을 자체 캐시해 로그인과 로그아웃마다 비워야 하고, 이전 세션의 늦은 응답을 버리는 규칙은 따로 만들어야 한다. 의존도 는다. 기각.

**만료 전에 미리 갱신한다.** 기기 시계에 의존한다. 기각.
