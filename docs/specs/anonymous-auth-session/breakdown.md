---
version: 1.0.0
status: created
based_on:
  blueprint: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 작업 목록: 비회원 익명 인증 세션

## 형식

```text
- [ ] T010 [P] [US1] [until:T014] 설명 `경로`
```

- **ID**: `T`와 세 자리 번호. 한 번 주면 바꾸지 않고, 지운 번호는 다시 쓰지 않는다.
- **[P]**: 병렬로 할 수 있다(다른 작업과 파일이 겹치지 않고, 끝나지 않은 작업에 의존하지 않는다).
- **[US1]**: 이 작업이 속한 spec의 사용자 스토리. 한 스토리의 작업은 한곳에 모은다.
- **[FIX-001]**: 구현이 끝난 뒤 `/fix`가 더한 수정 단위. 「수정」 섹션에만 있다.
- **[until:T014]**: 테스트 작업에 단다. 이 테스트를 통과시키는 마지막 구현 작업의 ID다.
- **[화면 이름](Figma URL)**: 화면을 만드는 작업이 스토리의 화면 가운데 일부만 그릴 때 설명 끝(경로 앞)에 적는다. spec의 Figma 줄에 있는 링크를 옮긴다.
- **경로**: 이 작업이 만들거나 고치는 파일을 줄 끝에 백틱으로 감싸 적는다. `/`로 끝나면 그 디렉터리 아래 전체다.
- **순서**: 문서에 적힌 순서가 실행 순서다.

## 1단계: 셋업

**목적**: 이후 모든 코드가 컴파일되기 위한 의존성과 실행 환경을 갖춘다.

- [x] T001 [P] `firebase-auth`(버전 없이 `firebase-bom`으로 정렬)와 `kotlinx-coroutines-play-services`(`coroutines` 버전 참조) 라이브러리 별칭을 추가한다([R-002](research.md#r-002-firebase-auth-sdk의-소속-모듈--coredata) · [R-003](research.md#r-003-firebase-task--suspend-변환--kotlinx-coroutines-play-services)) `gradle/libs.versions.toml`
- [x] T002 `:core:data`에 `implementation(platform(libs.firebase.bom))` · `libs.firebase.auth` · `libs.kotlinx.coroutines.play.services`를 추가한다. `:core:domain`·`:core:error-handling`의 빌드 스크립트는 건드리지 않는다([헌법](../../constitution.md) [P-002]). T001에 의존 `core/data/build.gradle.kts`
- [x] T003 [P] Firebase 콘솔에서 이 프로젝트의 익명 인증 제공자가 사용 설정되어 있고 `app/google-services.json`의 flavor별 applicationId(`com.mino.gguk.qa`·`com.mino.gguk`)가 등록되어 있는지 확인한다([quickstart.md §1](quickstart.md) P-1 · P-2). 코드 변경 없음 `docs/specs/anonymous-auth-session/quickstart.md`

---

## 2단계: 기반

**목적**: 인증 제공자 SDK를 감싸는 원천 접근자 계층과 예외 매핑 지점. US1의 Repository와 US3의 Ktor 플러그인이 각각 이 위에 얹힌다. `Auth` 리프(T004)와 예외 매핑(T007·T008)은 두 스토리가 함께 쓰고, `AnonymousAuthProvider`(T005·T009)는 US1이, `IdTokenProvider`(T006·T010)는 US3이 쓴다. 두 접근자를 한 모듈(T012)이 함께 바인딩하므로 한 단계에 둔다.

- [x] T004 [P] 리프 `class Auth(cause: Throwable)`를 추가한다 — US1·US3 공통. 선언 형태는 [contracts/domain-exception-auth-leaf.md](contracts/domain-exception-auth-leaf.md) §1이 소유한다. 기존 리프·생성자는 손대지 않는다 `core/error-handling/src/main/kotlin/team/mino/core/errorhandling/MinoDomainException.kt`
- [x] T005 [P] `internal interface AnonymousAuthProvider`(`currentUserId()` · `signInAnonymously()`)를 선언한다 — US1용. 시그니처는 [contracts/identity-proof-attachment.md](contracts/identity-proof-attachment.md) §1이 소유한다 `core/data/src/main/java/team/mino/core/data/auth/AnonymousAuthProvider.kt`
- [x] T006 [P] `internal interface IdTokenProvider`(`getIdToken()`)를 선언한다 — US3용. 같은 계약 §1 `core/data/src/main/java/team/mino/core/data/auth/IdTokenProvider.kt`
- [x] T007 [until:T008] 예외 매핑 테스트를 쓰고 실패를 확인한다 — 연결 실패 → `Network`, 발급 실패 → `Auth`, 열거 밖 예외 → 원본 그대로, `CancellationException` → 원본 그대로. 네 케이스는 [quickstart.md §2](quickstart.md) 표가 소유한다. T004에 의존 `core/data/src/test/java/team/mino/core/data/auth/FirebaseAuthExceptionMappingTest.kt`
- [x] T008 `Task<T>.awaitDomain()`과 그것이 호출하는 매핑 함수를 구현한다 — US1·US3 공통. 화이트리스트 분류 기준은 [contracts/identity-proof-attachment.md](contracts/identity-proof-attachment.md) §2, 매핑의 성질(열거 밖 rethrow · `CancellationException` 보존)은 [`error_handling.md`](../../conventions/error_handling.md) §3이 소유한다. 각 갈래의 SDK 예외 클래스 목록을 이 작업에서 확정하고, 열거를 넓히는 상위 타입 분기를 두지 않는다. 매핑 함수는 T007이 `Task` 없이 단위 검증할 수 있도록 `internal`로 분리한다([R-006](research.md#r-006-firebase-실패의-도메인-예외-매핑-지점--task-변환-지점의-화이트리스트)). T004·T007에 의존 `core/data/src/main/java/team/mino/core/data/auth/extension/Task.kt` `core/data/src/main/java/team/mino/core/data/auth/extension/Throwable.kt`
- [x] T009 [P] `AnonymousAuthProviderImpl`을 구현한다 — US1용. `FirebaseAuth`의 현재 사용자 조회(왕복 없음)와 익명 로그인을 T008을 통과시켜 노출한다. T005·T008에 의존 `core/data/src/main/java/team/mino/core/data/auth/AnonymousAuthProviderImpl.kt`
- [x] T010 [P] `IdTokenProviderImpl`을 구현한다 — US3용. 현재 세션의 ID 토큰을 강제 갱신 없이 획득하고, 세션이 없으면 `null`을 반환한다. 토큰을 앱 저장소에 쓰지 않는다([R-010](research.md#r-010-신원-증명의-저장갱신-소유자--firebase-sdk에-위임)). T006·T008에 의존 `core/data/src/main/java/team/mino/core/data/auth/IdTokenProviderImpl.kt`
- [x] T011 [P] `FirebaseAuth` 인스턴스를 `@Provides`로 제공한다. T002에 의존 `core/data/src/main/java/team/mino/core/data/auth/di/FirebaseAuthModule.kt`
- [x] T012 두 원천 접근자의 `@Binds` 바인딩을 추가한다 — 구현체는 `internal`로 닫는다. 바인딩 소유 규칙은 [`dependency-injection.md`](../../conventions/dependency-injection.md). T009·T010에 의존 `core/data/src/main/java/team/mino/core/data/auth/di/AuthProviderModule.kt`

---

## 3단계: US1 - 앱을 처음 켠 사용자의 세션 확보

**목표**: 세션이 없는 사용자에게 인증 제공자가 발급한 익명 세션을 하나 확보해 주고, 몇 번을 동시에 요청해도 세션이 하나만 생기게 한다.

**독립 검증**: `./gradlew :core:data:testQaDebugUnitTest`의 `AnonymousAuthRepositoryImplTest` — Fake가 세는 익명 로그인 호출 횟수로 최초 확보(1회) · 재호출(증가 없음) · 동시 N 호출(1회)을 판정한다([quickstart.md §2](quickstart.md)). 실기기 판정(V-1·V-4·V-6)은 진입 화면 구현 이후로 이연됐다([quickstart.md §3](quickstart.md)).

- [x] T013 [P] [US1] [until:T018] 테스트용 `FakeAnonymousAuthProvider`를 쓴다 — 현재 사용자 유무를 조작할 수 있고 `signInAnonymously()` 호출 횟수를 세며, 지정한 예외를 던질 수 있다. T005에 의존 `core/data/src/test/java/team/mino/core/data/auth/FakeAnonymousAuthProvider.kt`
- [x] T015 [P] [US1] `data class AnonymousSession(val userId: String)`을 선언한다 — 필드 의미·수명은 [data-model.md §1](data-model.md). 앱 측 값 검증을 넣지 않는다 `core/domain/src/main/kotlin/team/mino/core/domain/model/AnonymousSession.kt`
- [x] T016 [US1] `suspend fun ensureSession(): AnonymousSession`을 선언한다 — 동작·실패 계약은 [contracts/anonymous-auth-repository.md](contracts/anonymous-auth-repository.md) §2. T015에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/repository/AnonymousAuthRepository.kt`
- [x] T014 [US1] [until:T018] `AnonymousAuthRepositoryImplTest`를 쓰고 실패를 확인한다 — 최초 확보 · 재호출 무왕복(TS-004 · SC-001) · 동시 호출 1회 발급(TS-003 · SC-004) · 실패 시 도메인 예외 전파. 동시성 검증은 `kotlinx-coroutines-test`를 쓴다. T018이 없는 동안에는 컴파일 실패가 red다. T013·T016에 의존 `core/data/src/test/java/team/mino/core/data/repository/AnonymousAuthRepositoryImplTest.kt`
- [x] T017 [US1] `EnsureAnonymousSessionUseCase`를 쓴다 — Repository로의 위임만 하고 규칙을 더하지 않는다. 형태는 같은 계약 §3. T016에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/EnsureAnonymousSessionUseCase.kt`
- [x] T018 [US1] `AnonymousAuthRepositoryImpl`을 구현한다 — 잠금 밖 현재 사용자 선확인(빠른 경로) → 없을 때만 `Mutex` 획득 → 잠금 안 재확인 → 익명 로그인. 구조와 그 이유는 [R-004](research.md#r-004-세션-확보의-멱등-보장--현재-사용자-선확인--mutex-직렬화). 스스로 타임아웃·재시도를 두지 않는다([R-011](research.md#r-011-자동-재시도지연-판정의-소유자--호출자진입-화면)). T005·T008·T016에 의존 `core/data/src/main/java/team/mino/core/data/repository/AnonymousAuthRepositoryImpl.kt`
- [x] T019 [US1] Repository의 `@Binds` 바인딩을 추가한다. T018에 의존 `core/data/src/main/java/team/mino/core/data/repository/di/AnonymousAuthRepositoryModule.kt`

---

## 4단계: US2 - 앱을 다시 켠 사용자의 세션 복원

**목표**: 재실행 시 네트워크 없이 같은 사용자로 이어지되, 그 세션이 백업·기기 이전을 타고 다른 기기로 복제되지 않게 한다.

**독립 검증**: 복원 경로 자체는 T018의 빠른 경로가 제공하며 T014의 재호출 케이스가 판정한다. 백업 제외는 [quickstart.md §3](quickstart.md) V-9(`adb shell bmgr`)로 판정하며, 진입 화면 구현 이후로 이연됐다. 두 파일 모두에서 `sharedpref`가 제외되어 `minSdk 29`~`targetSdk 36` 전 구간이 덮이는지는 파일로 확인한다.

- [x] T020 [P] [US2] `sharedpref` 도메인을 통째로 제외한다(API 30 이하 경로) — 파일 단위가 아니라 도메인 단위로 제외하는 이유는 [R-012](research.md#r-012-백업기기-이전-제외--sharedpref-도메인-전체-제외). `android:allowBackup`은 그대로 둔다 `app/src/main/res/xml/backup_rules.xml`
- [x] T021 [P] [US2] `cloud-backup`·`device-transfer` **양쪽**에서 `sharedpref` 도메인을 제외한다(API 31 이상 경로) — 한쪽만 고치면 반대 구간이 뚫린다([R-012](research.md#r-012-백업기기-이전-제외--sharedpref-도메인-전체-제외)) `app/src/main/res/xml/data_extraction_rules.xml`

---

## 5단계: US3 - 서버가 요청자를 검증하는 흐름

**목표**: Mino 서버로 나가는 요청에만 신원 증명이 자동으로 실리고, 호출하는 feature 모듈은 인증 코드를 한 줄도 쓰지 않는다.

**독립 검증**: `./gradlew :core:data:testQaDebugUnitTest`의 헤더 첨부 테스트 — `ktor-client-mock`으로 요청을 가로채 Mino host 요청에는 `Authorization: Bearer`가 있고, 외부 host 요청에는 없으며, 어느 요청에도 앱이 만든 사용자 식별자가 없음을 판정한다([quickstart.md §2](quickstart.md)).

- [x] T022 [P] [US3] [until:T024] 테스트용 `FakeIdTokenProvider`를 쓴다 — 반환할 토큰과 `null`, 예외를 지정할 수 있다. T006에 의존 `core/data/src/test/java/team/mino/core/data/network/FakeIdTokenProvider.kt`
- [x] T023 [US3] [until:T024] `IdentityProofAttachmentTest`를 쓰고 실패를 확인한다 — Mino host 첨부(TS-013) · 외부 host 미첨부(TS-016 · FR-011) · 헤더·본문·쿼리에 앱 생성 식별자 없음(TS-014 · FR-009) · Mino host인데 토큰이 `null`이면 요청이 나가지 않고 예외가 전파됨(A-3). 기준 host는 `BuildConfig.API_BASE_URL`에서 얻는다. 기존 `DomainExceptionMappingTest`의 `ktor-client-mock` 구성을 따른다. T024가 없는 동안에는 컴파일 실패가 red다. T022에 의존 `core/data/src/test/java/team/mino/core/data/network/IdentityProofAttachmentTest.kt`
- [x] T024 [US3] `createClientPlugin` 기반 첨부 플러그인을 구현한다 — 요청 host와 `BuildConfig.API_BASE_URL`의 host를 비교해 일치할 때만 `Authorization: Bearer`를 붙인다. 계약 A-1~A-6은 [contracts/identity-proof-attachment.md](contracts/identity-proof-attachment.md) §3이 소유한다. A-3 위반은 도메인 예외로 감싸지 않는다([R-008](research.md#r-008-신원-증명-첨부-방식--ktor-커스텀-클라이언트-플러그인) · [R-009](research.md#r-009-첨부-대상-호스트-판정--buildconfigapi_base_url의-host-비교)). T006·T023에 의존 `core/data/src/main/java/team/mino/core/data/network/plugin/MinoIdentityProofPlugin.kt`
- [x] T025 [US3] `provideHttpClient`가 `IdTokenProvider`를 주입받아 T024의 플러그인을 설치하게 한다. 기존 `convertDomainException`·`ContentNegotiation`·`Logging` 구성은 그대로 둔다. T012·T024에 의존 `core/data/src/main/java/team/mino/core/data/network/di/NetworkModule.kt`

---

## 마무리

**목적**: 대체 경로가 선 뒤에 옛 경로를 걷어내고, 이 설계로 어긋나게 된 문서를 맞춘 다음 quickstart의 검증을 실행한다.

- [x] T026 기기 식별자 기반 경로를 삭제한다 — 대상 13개 파일 목록은 [R-013](research.md#r-013-기존-기기-식별자-경로의-제거-범위) 표가 소유한다(`:core:domain` 2 · `:core:data` 8 · `:core:data` 테스트 3). `storage/DataStoreModule.kt`와 `androidx.datastore.preferences` 의존은 **남긴다**. 삭제 후 [quickstart.md §2](quickstart.md) V-10의 `grep`이 빈 결과인지 확인한다(TS-007 · FR-015). 대체 경로가 선 뒤에 지운다 — T019·T025에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/` `core/data/src/main/java/team/mino/core/data/` `core/data/src/test/java/team/mino/core/data/`
- [x] T027 [P] 매핑 지점이 Ktor validator 하나라는 §2·§3의 서술에 인증 제공자 지점을 더한다([R-006](research.md#r-006-firebase-실패의-도메인-예외-매핑-지점--task-변환-지점의-화이트리스트), [ADR 2026-08-22](../../adr/2026-08-22-domain-exception-mapping-per-source.md)). T008에 의존 `docs/conventions/error_handling.md`
- [x] T028 [P] §4의 "리프는 `:core:data`의 validator 화이트리스트와 짝으로 추가한다"의 짝이 둘이 되도록 갱신한다. T004·T008에 의존 `core/error-handling/README.md`
- [x] T029 [P] §3·§5의 디렉터리 트리·패키지 역할 표에서 `device/`를 지우고 `auth/`를 넣는다. T026에 의존 `core/data/README.md`
- [x] T030 [quickstart.md §2](quickstart.md)의 검증을 실행한다 — `:app:assembleQaDebug` · `:core:data:testQaDebugUnitTest` · `:core:data:lintQaDebug`·`:app:lintQaDebug`. Lint 데몬이 죽는 경우의 판정은 [헌법](../../constitution.md) §기술 표준과 제약의 「검증 장치의 한계」를 따른다. T026에 의존 `core/data/` `app/`

---

## 의존성과 실행 순서

- **셋업 → 기반 → 스토리 → 마무리**의 순서다. 기반의 T004는 셋업과 무관하게 시작할 수 있다(`:core:error-handling`은 Firebase를 모른다). 나머지 기반 작업은 T002에 의존한다.
- 스토리는 기반 전체가 아니라 자기가 쓰는 산출물에 의존한다. **US1**은 T005·T008·T009·T012(`:core:data`를 컴파일하려면 바인딩이 있어야 한다 — Dagger는 `@Binds` 누락을 빌드 실패로 낸다), **US3**는 T006·T008·T010·T012에 의존한다. **US2**는 리소스 XML 두 개뿐이라 어느 단계와도 병렬이다.
- US1과 US3은 서로 독립이다. US3의 플러그인은 `IdTokenProvider`만 알고 Repository를 모른다. 다만 런타임에 의미를 가지려면 세션이 확보되어 있어야 한다(계약 A-3).
- 마무리의 T026은 US1(T019)과 US3(T025)의 배선이 끝난 뒤에만 한다. 문서 작업 T027·T028은 T008 이후 언제든, T029는 T026 이후다. T030은 T026 이후 마지막에 돌린다.
- 세션 확보를 호출하는 코드(진입 화면)는 이 feature의 범위 밖이다. 그래서 [quickstart.md §3](quickstart.md)의 실기기 검증(V-1~V-9)은 이번 범위의 판정선에 들어가지 않는다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
