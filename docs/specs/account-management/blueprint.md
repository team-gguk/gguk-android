---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.2.0 }
created: 2026-12-29
updated: 2026-12-29
---
# 설계: 계정 관리

## 요약

로그아웃과 탈퇴는 이미 있는 `SessionRepository`를 UseCase로 감싸 부른다. 세션이 끝나면 `SessionGuard`가 로그인 화면으로 보내고 로그인 화면이 이유를 알리므로, 계정 화면은 결과를 전달하지 않는다. 연결된 수단은 `GET /users/me`의 `identities`에서 읽는 새 `AccountRepository`가 맡는다. 수단 추가는 `LoginActivity`에 맥락 하나(`add_method`)를 더해 소셜 SDK를 다시 쓴다. 화면은 mock으로 만들어 둔 것을 연결한다.

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1
- **주요 의존성**: Jetpack Compose, Hilt, Ktor 3.3.0. 새로 더하는 것은 없다
- **저장소**: 새로 저장하는 값이 없다. 연결된 수단은 서버에서만 읽고 캐시하지 않는다
- **테스트**: JUnit, `kotlinx-coroutines-test`, Ktor `MockEngine`. `:core:data`와 `:feature:login`은 `testQaDebugUnitTest`, `:feature:mypage`는 `testDebugUnitTest`, `:core:domain`은 `test`
- **제약**: 로그아웃·탈퇴·수단 변경이 실패했을 때 일부만 처리된 상태를 만들지 않는다(SC-006)

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| P-001 단일 출처 문서화 | 지킴 | 세션 동작은 [세션 계약](../anonymous-auth-session/contracts/session-repository.md), 로그인 창의 인자는 [login-launcher.md](../login/contracts/login-launcher.md)가 갖고, 이 문서는 더하는 것만 적는다 |
| P-002 레이어 경계와 의존 방향 | 지킴 | `:feature:mypage`는 `:core:domain`과 `LoginLauncher`만 안다. 소셜 SDK는 `:feature:login`에 머문다 |
| P-003 결정과 실패의 기록 | 지킴 | 되돌리기 어려운 새 결정이 없다. 로그인 창을 다시 쓰는 것은 [기존 ADR](../../adr/2026-12-29-login-sheet-in-transparent-activity.md)의 연장이다 |
| P-004 명세 선행 | 지킴 | spec 1.0.0의 요구사항만 맡는다 |
| P-005 컨벤션은 게이트 | 지킴 | 실패 본문의 `errorCode`는 `:core:data` 안에서만 읽고, ViewModel은 `runCatchingDomain`으로 소비한다 |

## 구조

```text
core/domain/src/main/kotlin/team/mino/core/domain/
├── model/LoginMethod.kt                    LoginMethod, LinkLoginMethodResult
├── repository/AccountRepository.kt
└── usecase/{LogoutUseCase,WithdrawUseCase}.kt
core/data/src/main/java/team/mino/core/data/
├── network/service/UserApiService.kt       수단의 조회·추가·해제
├── network/dto/{request,response}/         LinkIdentityRequest, IdentityResponse
├── datasource/AccountRemoteDataSource(Impl).kt · di/
├── repository/AccountRepositoryImpl.kt · di/
└── session/SessionManager.kt               탈퇴 응답을 잃은 뒤의 재시도
core/navigation/.../activity/launcher/{LoginLauncher,ExtraTag}.kt
feature/login/.../                          add_method 맥락
feature/mypage/.../
├── MyPageNavigation.kt                     계정 결과 전달 제거
├── account/ · withdraw/                    mock을 실제 호출로 교체
└── main/                                   OnSignedOut·OnWithdrawn 제거
```

**구조 결정**: 수단은 프로필과 함께 오지만 `ProfileRepository`에 넣지 않는다. 프로필은 캐시를 원천으로 흘리고, 수단은 늘 서버의 지금 값이어야 한다([R-002](./research.md)).

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `LoginMethod` | `core/domain/model` | `KAKAO`, `GOOGLE`, `APPLE`. 이 앱에서 연결할 수 있는 수단인 `SocialLoginProvider`와 따로 둔다 | FR-001, EC-003 |
| `AccountRepository` | `core/domain/repository` | 연결된 수단을 읽고, 더하고, 뺀다([account-repository.md](./contracts/account-repository.md)) | FR-001, FR-014, FR-016, FR-018, FR-019 |
| `LogoutUseCase` · `WithdrawUseCase` | `core/domain/usecase` | `SessionRepository.logout()`·`withdraw()`에 위임한다 | FR-004, FR-005, FR-008 |
| `SessionManager.withdraw` | `core/data/session` | 탈퇴 요청의 응답을 `Network`로 잃은 세션이 다음 탈퇴에서 최종 거부되면 탈퇴를 마친 것으로 끝낸다. 그런 적이 없으면 지금처럼 만료로 끝낸다([R-004](./research.md)) | FR-013, EC-007 |
| `LoginActivity` · `LoginViewModel` | `feature/login` | `add_method`로 열리면 회원이어도 프로필 확인으로 넘어가지 않고 `AddMethod` 시트를 보인다. 전달받은 수단만 그린다. ID 토큰을 받으면 로그인 대신 `AccountRepository.link`를 부른다. 실패와 다른 계정에서 쓰는 수단의 안내는 시트 안에 둔다 | FR-014, FR-015, FR-019, UX-002, UX-003 |
| `AccountViewModel` | `feature/mypage/account/vm` | 화면이 보일 때마다 수단을 다시 읽는다. 읽지 못하면 목록 자리에 [다시 시도]를 보이고 수단의 추가·해제만 막는다. 로그아웃과 탈퇴 진입은 그대로 쓸 수 있다. 해제와 로그아웃은 하나씩만 처리한다 | FR-001, FR-003 ~ FR-005, FR-015 ~ FR-018, UX-002 ~ UX-004, EC-004 |
| `AccountScreen` | `feature/mypage/account/screen` | mock 이메일 줄을 없앤다(서버가 주지 않는다). 애플 행을 그린다. 회원 탈퇴는 대화상자 없이 안내 화면을 연다 | FR-001, FR-007, FR-017 |
| `WithdrawViewModel` · `WithdrawScreen` | `feature/mypage/withdraw` | 확인을 체크해야 버튼이 활성화된다. 처리하는 동안 뒤로가기와 버튼을 막는다. 남는 기록, 방장이 넘어가는 기준, 직접 고르는 방법을 안내에 더한다 | FR-006, FR-007, FR-013, UX-002, UX-003, UX-005, EC-005, EC-009 |
| `MyPageNavigation` | `feature/mypage` | `AccountResult`와 `MyPageAccount.providerName`을 없앤다 | FR-004, FR-008 |

FR-002는 `MyPageScreen`이 이미 회원에게만 계정 정보 진입을 보여 충족한다. FR-009 ~ FR-012는 서버가 탈퇴 요청 하나로 처리한다. UX-001의 문구는 `:feature:login`의 `login_session_logged_out`·`login_session_withdrawn`에 이미 있다.

### 주요 흐름

**US1. 로그아웃**

1. 계정 정보 화면이 보이면 `AccountRepository.getLoginMethods()`를 부른다.
2. 로그아웃을 확인하면 `LogoutUseCase`를 부른다. 1초를 넘으면 진행 표시를 켠다.
3. 성공해도 ViewModel은 화면을 옮기지 않는다. `SessionGuard`가 세션이 없어진 것을 보고 태스크를 비워 로그인 화면까지 보내고, 로그인 화면이 이유를 한 번 알린다([R-005](./research.md)).
4. 실패하면 대화상자를 닫고 로그아웃하지 못했다고 스낵바로 알린다.

**US2. 회원 탈퇴**

1. 회원 탈퇴를 누르면 바로 안내 화면으로 간다.
2. 체크하고 탈퇴 버튼을 누르면 `WithdrawUseCase`를 부른다. 끝날 때까지 뒤로가기를 막는다.
3. 성공 뒤는 US1의 3과 같다. 실패하면 화면에 머물고 스낵바로 알린다. 체크는 유지해 바로 다시 누를 수 있다.

**US3. 수단 연결과 해제**

1. 로그인 방법 추가를 누르면 연결되지 않은 수단을 실어 `LoginLauncher`를 `add_method`로 연다([인자와 결과](./contracts/login-launcher-add-method.md)). 추가할 수단이 없으면 행을 보이지 않는다.
2. 연결하고 돌아오면 수단을 다시 읽고 추가했다고 알린다. 취소면 아무것도 알리지 않는다.
3. 해제를 확인하면 `unlink`를 부르고, 성공과 실패에 상관없이 목록을 다시 읽는다. 다른 기기에서 바뀐 것도 이때 맞춰진다(EC-013).

## 인터페이스 계약

| 출처 | 조회 시점 | 문서 | 쓴 오퍼레이션 |
|---|---|---|---|
| gguk (`https://api.gguk.org/api-docs-json`) | 2026-12-29T07:29:42.642Z | 꾹(GGUK) API 1.0.0 | `GET /api/v1/users/me` J4_getMe, `POST /api/v1/users/me/identities` EG_linkIdentity, `DELETE /api/v1/users/me/identities/{provider}` EG_unlinkIdentity, `DELETE /api/v1/users/me` EG_withdraw, `POST /api/v1/auth/logout` OG_logout |

로그아웃과 탈퇴의 요청·응답 처리는 이미 구현된 [세션의 auth-api.md](../anonymous-auth-session/contracts/auth-api.md)를 따른다. 수단의 조회·추가·해제는 [identities-api.md](./contracts/identities-api.md)가 갖는다. Figma에 있는 연결 계정의 이메일은 API가 주지 않는다.

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [contracts/](./contracts/): `AccountRepository`, 수단 API의 해석, 로그인 창에 더하는 인자
- [quickstart.md](./quickstart.md): 기기 검증 절차
