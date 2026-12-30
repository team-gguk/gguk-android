---
version: 2.0.0
status: created
based_on:
  blueprint: { version: 2.0.0 }
created: 2026-11-22
updated: 2026-12-29
---
# 작업 목록: 인증 세션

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

---

## 1단계: 셋업

**목적**: Firebase 의존성과 실행 환경. 이미 갖춰져 있다.

- [x] T001 [P] `firebase-auth`(버전 없이 `firebase-bom`으로 정렬)와 `kotlinx-coroutines-play-services`(`coroutines` 버전 참조) 라이브러리 별칭을 추가한다([R-002](research.md#r-002-firebase-auth-sdk의-소속-모듈--coredata) · [R-003](research.md#r-003-firebase-task--suspend-변환--kotlinx-coroutines-play-services)) `gradle/libs.versions.toml`
- [x] T002 `:core:data`에 `implementation(platform(libs.firebase.bom))` · `libs.firebase.auth` · `libs.kotlinx.coroutines.play.services`를 추가한다. `:core:domain`·`:core:error-handling`의 빌드 스크립트는 건드리지 않는다([헌법](../../constitution.md) [P-002]). T001에 의존 `core/data/build.gradle.kts`
- [x] T003 [P] Firebase 콘솔에서 이 프로젝트의 익명 인증 제공자가 사용 설정되어 있고 `app/google-services.json`의 flavor별 applicationId(`com.mino.gguk.qa`·`com.mino.gguk`)가 등록되어 있는지 확인한다([quickstart.md §1](quickstart.md) P-1 · P-2). 코드 변경 없음 `docs/specs/anonymous-auth-session/quickstart.md`

---

## 2단계: 기반

**목적**: 모든 스토리가 쓰는 세션 표면과 `SessionManager`. 발급·갱신·이어받기·교체·종료가 잠금 하나를 나눠 쓰므로 쪼개지 않고 여기서 함께 만든다. 스토리 단계는 이 위에 화면과 요청을 잇는다. 옛 표면은 모두 옮긴 뒤 마무리에서 지워 작업마다 컴파일되게 한다.

- [x] T004 [P] 리프 `class Auth(cause: Throwable)`를 추가한다 — US1·US3 공통. 선언 형태는 [contracts/domain-exception-auth-leaf.md](contracts/domain-exception-auth-leaf.md) §1이 소유한다. 기존 리프·생성자는 손대지 않는다 `core/error-handling/src/main/kotlin/team/mino/core/errorhandling/MinoDomainException.kt`
- [x] T007 [until:T008] 예외 매핑 테스트를 쓰고 실패를 확인한다 — 연결 실패 → `Network`, 발급 실패 → `Auth`, 열거 밖 예외 → 원본 그대로, `CancellationException` → 원본 그대로. 네 케이스는 [quickstart.md §2](quickstart.md) 표가 소유한다. T004에 의존 `core/data/src/test/java/team/mino/core/data/auth/FirebaseAuthExceptionMappingTest.kt`
- [x] T008 `Task<T>.awaitDomain()`과 그것이 호출하는 매핑 함수를 구현한다 — US1·US3 공통. 화이트리스트 분류 기준은 [contracts/identity-proof-attachment.md](contracts/identity-proof-attachment.md) §2, 매핑의 성질(열거 밖 rethrow · `CancellationException` 보존)은 [`error_handling.md`](../../conventions/error_handling.md) §3이 소유한다. 각 갈래의 SDK 예외 클래스 목록을 이 작업에서 확정하고, 열거를 넓히는 상위 타입 분기를 두지 않는다. 매핑 함수는 T007이 `Task` 없이 단위 검증할 수 있도록 `internal`로 분리한다([R-006](research.md#r-006-firebase-실패의-도메인-예외-매핑-지점--task-변환-지점의-화이트리스트)). T004·T007에 의존 `core/data/src/main/java/team/mino/core/data/auth/extension/Task.kt` `core/data/src/main/java/team/mino/core/data/auth/extension/Throwable.kt`
- [x] T011 [P] `FirebaseAuth` 인스턴스를 `@Provides`로 제공한다. T002에 의존 `core/data/src/main/java/team/mino/core/data/auth/di/FirebaseAuthModule.kt`
- [x] T031 세션의 도메인 타입, `SessionRepository`, 위임 UseCase 두 개를 만든다 — US1~US6 공통. [data-model.md](data-model.md) §1, [contracts/session-repository.md](contracts/session-repository.md) `core/domain/src/main/kotlin/team/mino/core/domain/model/Session.kt` `core/domain/src/main/kotlin/team/mino/core/domain/repository/SessionRepository.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/StartGuestSessionUseCase.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResumeLegacySessionUseCase.kt`
- [x] T032 `SessionStore`를 만들고 `noBackupFilesDir`의 전용 DataStore로 바인딩한다 — US1~US6 공통. [data-model.md](data-model.md) §2, [R-018](research.md) `core/data/src/main/java/team/mino/core/data/session/SessionStore.kt` `core/data/src/main/java/team/mino/core/data/session/SessionStoreImpl.kt` `core/data/src/main/java/team/mino/core/data/session/di/SessionModule.kt`
- [x] T033 `LegacyAuthProvider`를 만들고 바인딩을 더한다 — US5·US6이 쓴다. [contracts/identity-proof-attachment.md](contracts/identity-proof-attachment.md) §3 `core/data/src/main/java/team/mino/core/data/auth/LegacyAuthProvider.kt` `core/data/src/main/java/team/mino/core/data/auth/LegacyAuthProviderImpl.kt` `core/data/src/main/java/team/mino/core/data/auth/di/AuthProviderModule.kt`
- [x] T034 인증 API 서비스와 DTO, `@SessionlessClient`를 만든다 — US1·US3·US5·US6이 쓴다. 본문을 로그로 남기지 않고 로그인만 응답을 60초 기다린다. [contracts/auth-api.md](contracts/auth-api.md), [R-021](research.md), [R-026](research.md) `core/data/src/main/java/team/mino/core/data/network/service/AuthApiService.kt` `core/data/src/main/java/team/mino/core/data/network/dto/request/AuthRequest.kt` `core/data/src/main/java/team/mino/core/data/network/dto/response/AuthTokenResponse.kt` `core/data/src/main/java/team/mino/core/data/network/di/NetworkModule.kt`
- [x] T035 [until:T036] `SessionManagerTest`를 쓴다 — US1·US3~US6. [quickstart.md](quickstart.md) §1의 `SessionManager`·`SessionStore` 줄이 정한 경우를 `MockEngine`과 Fake로 확인한다 `core/data/src/test/java/team/mino/core/data/session/SessionManagerTest.kt` `core/data/src/test/java/team/mino/core/data/session/SessionFakes.kt`
- [x] T036 `SessionTokenProvider`, `SessionManager`, `SessionRepositoryImpl`과 바인딩을 만든다 — US1~US6 공통. 마지막 방을 지우는 함수를 홈 설정에 더한다. 전이는 [data-model.md](data-model.md) §3·§4, 실패 판정은 [contracts/auth-api.md](contracts/auth-api.md), 취소와 재요청은 [R-024](research.md) `core/data/src/main/java/team/mino/core/data/session/SessionTokenProvider.kt` `core/data/src/main/java/team/mino/core/data/session/SessionManager.kt` `core/data/src/main/java/team/mino/core/data/session/di/SessionModule.kt` `core/data/src/main/java/team/mino/core/data/repository/SessionRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/di/SessionRepositoryModule.kt` `core/data/src/main/java/team/mino/core/data/datasource/HomePreferencesLocalDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/HomePreferencesLocalDataSourceImpl.kt` `core/data/src/test/java/team/mino/core/data/`

---

## 3단계: US1 - 둘러보기를 누른 사용자의 비회원 세션 발급

**목표**: 둘러보기를 눌렀을 때만 비회원 세션이 생긴다.

**독립 검증**: `LoginViewModelTest`, `RoomListViewModelTest`와 [quickstart.md](quickstart.md) §2의 V-1·V-2.

- [x] T037 [US1] 둘러보기만 `StartGuestSessionUseCase`를 부르고, 실패를 두 갈래의 대화상자로 알리게 한다. 소셜 로그인 버튼은 `login`이 잇기 전까지 세션을 만들지 않는다. [contracts/session-repository.md](contracts/session-repository.md) S-1 `feature/login/src/main/java/team/mino/feature/login/main/` `feature/login/src/test/java/team/mino/feature/login/main/vm/LoginViewModelTest.kt`
- [x] T038 [P] [US1] 방 목록이 세션을 확보하는 호출을 없앤다. [blueprint.md](blueprint.md) 구성 요소 `RoomListViewModel` `feature/room/src/main/java/team/mino/feature/room/main/vm/RoomListViewModel.kt` `feature/room/src/test/java/team/mino/feature/room/`

---

## 4단계: US2 - 앱을 다시 켠 사용자의 세션 복원

**목표**: 네트워크 없이 같은 세션으로 이어지고, 세션이 백업으로 복제되지 않는다.

**독립 검증**: `SplashViewModelTest`, `ShareReceiverViewModelTest`와 [quickstart.md](quickstart.md) §2의 V-3·V-9.

- [x] T020 [P] [US2] `sharedpref` 도메인을 통째로 제외한다(API 30 이하 경로) — 파일 단위가 아니라 도메인 단위로 제외하는 이유는 [R-012](research.md#r-012-백업기기-이전-제외--sharedpref-도메인-전체-제외). `android:allowBackup`은 그대로 둔다 `app/src/main/res/xml/backup_rules.xml`
- [x] T021 [P] [US2] `cloud-backup`·`device-transfer` **양쪽**에서 `sharedpref` 도메인을 제외한다(API 31 이상 경로) — 한쪽만 고치면 반대 구간이 뚫린다([R-012](research.md#r-012-백업기기-이전-제외--sharedpref-도메인-전체-제외)) `app/src/main/res/xml/data_extraction_rules.xml`
- [x] T039 [US2] 스플래시가 `SessionState`로 가르고, 진입 판정이 실패하면 상태를 다시 읽게 한다. 이어받기의 재시도(US5)도 같은 루프라 함께 넣는다. [contracts/session-repository.md](contracts/session-repository.md) S-2~S-4 `feature/splash/src/main/java/team/mino/feature/splash/main/vm/` `feature/splash/src/test/java/team/mino/feature/splash/main/vm/SplashViewModelTest.kt`
- [x] T040 [P] [US2] 공유 수신이 `Active`일 때만 방을 조회하게 한다. [contracts/session-repository.md](contracts/session-repository.md) S-6 `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/picker/vm/ShareReceiverViewModel.kt` `feature/sharereceiver/src/test/java/team/mino/feature/sharereceiver/`

---

## 5단계: US3 - 서버가 요청자를 확인하는 흐름

**목표**: 요청에 토큰이 붙고, 만료되면 사용자 모르게 갱신된다.

**독립 검증**: `IdentityProofAttachmentTest`와 [quickstart.md](quickstart.md) §2의 V-6.

- [x] T041 [US3] [until:T042] 첨부 테스트를 새 계약으로 고친다. [contracts/identity-proof-attachment.md](contracts/identity-proof-attachment.md) A-1~A-8 `core/data/src/test/java/team/mino/core/data/network/IdentityProofAttachmentTest.kt` `core/data/src/test/java/team/mino/core/data/network/FakeSessionTokenProvider.kt`
- [x] T042 [US3] 첨부 플러그인을 토큰 갱신과 재전송, 늦은 응답 폐기까지 맡게 고치고, 기본 클라이언트에 `convertDomainException()` 뒤로 설치한다. 기본 클라이언트의 로그에서 `Authorization`을 가린다. [contracts/identity-proof-attachment.md](contracts/identity-proof-attachment.md) §2, [R-020](research.md) `core/data/src/main/java/team/mino/core/data/network/plugin/MinoIdentityProofPlugin.kt` `core/data/src/main/java/team/mino/core/data/network/di/NetworkModule.kt`

---

## 6단계: US4 - 세션을 더는 갱신할 수 없게 된 사용자

**목표**: 어느 화면에서든 로그인 화면으로 한 번 이동하고 이유를 안내한다.

**독립 검증**: [quickstart.md](quickstart.md) §2의 V-7·V-8.

- [x] T043 [US4] `SessionFreeActivity`를 만들어 스플래시·로그인·공유 수신에 달고, `SessionGuard`를 만들어 앱 시작 때 켠다. 스플래시는 가드가 열었을 때 최소 노출을 생략한다. [R-023](research.md) `core/navigation/src/main/java/team/mino/core/navigation/entry/SessionFreeActivity.kt` `core/navigation/src/main/java/team/mino/core/navigation/deeplink/SplashDeepLinkIntentFactory.kt` `app/build.gradle.kts` `app/src/main/java/team/mino/session/SessionGuard.kt` `app/src/main/java/team/mino/MinoApplication.kt` `feature/splash/src/main/java/team/mino/feature/splash/` `feature/login/src/main/java/team/mino/feature/login/LoginActivity.kt` `feature/sharereceiver/src/main/java/team/mino/feature/sharereceiver/ShareReceiverActivity.kt`
- [x] T044 [US4] 로그인 화면이 세션이 끝난 이유를 한 번 꺼내 안내한다. [contracts/session-repository.md](contracts/session-repository.md) S-5 `feature/login/src/main/java/team/mino/feature/login/main/` `feature/login/src/test/java/team/mino/feature/login/main/vm/LoginViewModelTest.kt`

---

## 7단계: US5 · US6

US5(이어받기)의 세션 처리는 T033·T036이, 화면은 T039가 맡는다. 독립 검증은 `SessionManagerTest`와 [quickstart.md](quickstart.md) §2의 V-4·V-5다. US6(교체와 종료)의 세션 처리는 T036이, 이동은 T043이 맡는다. 독립 검증은 `SessionManagerTest`다. 로그인·로그아웃·탈퇴 화면은 `login`과 `account-management`가 만든다. 따로 둘 작업은 없다.

---

## 마무리

**목적**: 옛 경로를 지우고 기록과 문서를 맞춘 뒤 검증한다.

- [x] T026 기기 식별자 기반 경로를 삭제한다 — 대상 13개 파일 목록은 [R-013](research.md#r-013-기존-기기-식별자-경로의-제거-범위) 표가 소유한다(`:core:domain` 2 · `:core:data` 8 · `:core:data` 테스트 3). `storage/DataStoreModule.kt`와 `androidx.datastore.preferences` 의존은 **남긴다**. 삭제 후 [quickstart.md §2](quickstart.md) V-10의 `grep`이 빈 결과인지 확인한다(TS-007 · FR-015). 대체 경로가 선 뒤에 지운다 — T019·T025에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/` `core/data/src/main/java/team/mino/core/data/` `core/data/src/test/java/team/mino/core/data/`
- [x] T027 [P] 매핑 지점이 Ktor validator 하나라는 §2·§3의 서술에 인증 제공자 지점을 더한다([R-006](research.md#r-006-firebase-실패의-도메인-예외-매핑-지점--task-변환-지점의-화이트리스트), [ADR 2026-08-22](../../adr/2026-08-22-domain-exception-mapping-per-source.md)). T008에 의존 `docs/conventions/error_handling.md`
- [x] T028 [P] §4의 "리프는 `:core:data`의 validator 화이트리스트와 짝으로 추가한다"의 짝이 둘이 되도록 갱신한다. T004·T008에 의존 `core/error-handling/README.md`
- [x] T029 [P] §3·§5의 디렉터리 트리·패키지 역할 표에서 `device/`를 지우고 `auth/`를 넣는다. T026에 의존 `core/data/README.md`
- [x] T030 [quickstart.md §2](quickstart.md)의 검증을 실행한다 — `:app:assembleQaDebug` · `:core:data:testQaDebugUnitTest` · `:core:data:lintQaDebug`·`:app:lintQaDebug`. Lint 데몬이 죽는 경우의 판정은 [헌법](../../constitution.md) §기술 표준과 제약의 「검증 장치의 한계」를 따른다. T026에 의존 `core/data/` `app/`
- [x] T045 옛 익명 인증 표면과 그 테스트·Fake를 지우고, 그것을 가리키는 주석을 고친다. [quickstart.md](quickstart.md) V-10의 `grep`이 비어야 한다 `core/domain/src/main/kotlin/team/mino/core/domain/` `core/data/src/main/java/team/mino/core/data/auth/` `core/data/src/main/java/team/mino/core/data/repository/` `core/data/src/test/java/team/mino/core/data/` `feature/sharereceiver/src/test/java/team/mino/feature/sharereceiver/fake/` `feature/room/src/test/java/team/mino/feature/room/fake/`
- [x] T046 [P] 세션 소유자를 바꾼 새 ADR을 쓰고 옛 ADR의 상태와 끊긴 링크를 고친다. `Auth`의 뜻과 패키지 설명을 맞춘다. [blueprint.md](blueprint.md) [P-003] `docs/adr/` `docs/conventions/error_handling.md` `core/data/README.md`
- [x] T047 [quickstart.md](quickstart.md) §1의 자동 검증을 실행한다. §2의 기기 검증은 QA 서버와 기기가 준비되면 한다 `docs/specs/anonymous-auth-session/quickstart.md`

---

## 폐기된 작업

- [x] T005 [dropped] `internal interface AnonymousAuthProvider`(`currentUserId()` · `signInAnonymously()`)를 선언한다 — US1용. 시그니처는 contracts/identity-proof-attachment.md §1이 소유한다 `core/data/src/main/java/team/mino/core/data/auth/AnonymousAuthProvider.kt`
  - **폐기 사유**: 세션을 꾹 서버가 발급하게 되어 `SessionRepository`와 `SessionManager`로 대체되었다
  - **조치**: T045에서 지운다
- [x] T006 [dropped] `internal interface IdTokenProvider`(`getIdToken()`)를 선언한다 — US3용. 같은 계약 §1 `core/data/src/main/java/team/mino/core/data/auth/IdTokenProvider.kt`
  - **폐기 사유**: ID 토큰 대신 저장된 access 토큰을 붙이고 갱신하게 되어 계약이 바뀌었다
  - **조치**: T045에서 지운다
- [x] T009 [dropped] `AnonymousAuthProviderImpl`을 구현한다 — US1용. `FirebaseAuth`의 현재 사용자 조회(왕복 없음)와 익명 로그인을 T008을 통과시켜 노출한다. T005·T008에 의존 `core/data/src/main/java/team/mino/core/data/auth/AnonymousAuthProviderImpl.kt`
  - **폐기 사유**: 세션을 꾹 서버가 발급하게 되어 `SessionRepository`와 `SessionManager`로 대체되었다
  - **조치**: T045에서 지운다
- [x] T010 [dropped] `IdTokenProviderImpl`을 구현한다 — US3용. 현재 세션의 ID 토큰을 강제 갱신 없이 획득하고, 세션이 없으면 `null`을 반환한다. 토큰을 앱 저장소에 쓰지 않는다(R-010). T006·T008에 의존 `core/data/src/main/java/team/mino/core/data/auth/IdTokenProviderImpl.kt`
  - **폐기 사유**: ID 토큰 대신 저장된 access 토큰을 붙이고 갱신하게 되어 계약이 바뀌었다
  - **조치**: T045에서 지운다
- [x] T012 [dropped] 두 원천 접근자의 `@Binds` 바인딩을 추가한다 — 구현체는 `internal`로 닫는다. 바인딩 소유 규칙은 [`dependency-injection.md`](../../conventions/dependency-injection.md). T009·T010에 의존 `core/data/src/main/java/team/mino/core/data/auth/di/AuthProviderModule.kt`
  - **폐기 사유**: 바인딩할 접근자가 `LegacyAuthProvider`로 바뀌었다
  - **조치**: T033에서 더하고 T045에서 옛 바인딩을 지운다
- [x] T013 [US1] [dropped] 테스트용 `FakeAnonymousAuthProvider`를 쓴다 — 현재 사용자 유무를 조작할 수 있고 `signInAnonymously()` 호출 횟수를 세며, 지정한 예외를 던질 수 있다. T005에 의존 `core/data/src/test/java/team/mino/core/data/auth/FakeAnonymousAuthProvider.kt`
  - **폐기 사유**: 세션을 꾹 서버가 발급하게 되어 `SessionRepository`와 `SessionManager`로 대체되었다
  - **조치**: T045에서 지운다
- [x] T014 [US1] [dropped] `AnonymousAuthRepositoryImplTest`를 쓰고 실패를 확인한다 — 최초 확보 · 재호출 무왕복(TS-004 · SC-001) · 동시 호출 1회 발급(TS-003 · SC-004) · 실패 시 도메인 예외 전파. 동시성 검증은 `kotlinx-coroutines-test`를 쓴다. T018이 없는 동안에는 컴파일 실패가 red다. T013·T016에 의존 `core/data/src/test/java/team/mino/core/data/repository/AnonymousAuthRepositoryImplTest.kt`
  - **폐기 사유**: 세션을 꾹 서버가 발급하게 되어 `SessionRepository`와 `SessionManager`로 대체되었다
  - **조치**: T045에서 지운다
- [x] T015 [US1] [dropped] `data class AnonymousSession(val userId: String)`을 선언한다 — 필드 의미·수명은 data-model.md §1. 앱 측 값 검증을 넣지 않는다 `core/domain/src/main/kotlin/team/mino/core/domain/model/AnonymousSession.kt`
  - **폐기 사유**: 세션을 꾹 서버가 발급하게 되어 `SessionRepository`와 `SessionManager`로 대체되었다
  - **조치**: T045에서 지운다
- [x] T016 [US1] [dropped] `suspend fun ensureSession(): AnonymousSession`을 선언한다 — 동작·실패 계약은 contracts/anonymous-auth-repository.md §2. T015에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/repository/AnonymousAuthRepository.kt`
  - **폐기 사유**: 세션을 꾹 서버가 발급하게 되어 `SessionRepository`와 `SessionManager`로 대체되었다
  - **조치**: T045에서 지운다
- [x] T017 [US1] [dropped] `EnsureAnonymousSessionUseCase`를 쓴다 — Repository로의 위임만 하고 규칙을 더하지 않는다. 형태는 같은 계약 §3. T016에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/EnsureAnonymousSessionUseCase.kt`
  - **폐기 사유**: 세션을 꾹 서버가 발급하게 되어 `SessionRepository`와 `SessionManager`로 대체되었다
  - **조치**: T045에서 지운다
- [x] T018 [US1] [dropped] `AnonymousAuthRepositoryImpl`을 구현한다 — 잠금 밖 현재 사용자 선확인(빠른 경로) → 없을 때만 `Mutex` 획득 → 잠금 안 재확인 → 익명 로그인. 구조와 그 이유는 R-004. 스스로 타임아웃·재시도를 두지 않는다(R-011). T005·T008·T016에 의존 `core/data/src/main/java/team/mino/core/data/repository/AnonymousAuthRepositoryImpl.kt`
  - **폐기 사유**: 세션을 꾹 서버가 발급하게 되어 `SessionRepository`와 `SessionManager`로 대체되었다
  - **조치**: T045에서 지운다
- [x] T019 [US1] [dropped] Repository의 `@Binds` 바인딩을 추가한다. T018에 의존 `core/data/src/main/java/team/mino/core/data/repository/di/AnonymousAuthRepositoryModule.kt`
  - **폐기 사유**: 세션을 꾹 서버가 발급하게 되어 `SessionRepository`와 `SessionManager`로 대체되었다
  - **조치**: T045에서 지운다
- [x] T022 [US3] [dropped] 테스트용 `FakeIdTokenProvider`를 쓴다 — 반환할 토큰과 `null`, 예외를 지정할 수 있다. T006에 의존 `core/data/src/test/java/team/mino/core/data/network/FakeIdTokenProvider.kt`
  - **폐기 사유**: ID 토큰 대신 저장된 access 토큰을 붙이고 갱신하게 되어 계약이 바뀌었다
  - **조치**: T041이 새 Fake로 대체하고 T045에서 지운다
- [x] T023 [US3] [dropped] `IdentityProofAttachmentTest`를 쓰고 실패를 확인한다 — Mino host 첨부(TS-013) · 외부 host 미첨부(TS-016 · FR-011) · 헤더·본문·쿼리에 앱 생성 식별자 없음(TS-014 · FR-009) · Mino host인데 토큰이 `null`이면 요청이 나가지 않고 예외가 전파됨(A-3). 기준 host는 `BuildConfig.API_BASE_URL`에서 얻는다. 기존 `DomainExceptionMappingTest`의 `ktor-client-mock` 구성을 따른다. T024가 없는 동안에는 컴파일 실패가 red다. T022에 의존 `core/data/src/test/java/team/mino/core/data/network/IdentityProofAttachmentTest.kt`
  - **폐기 사유**: ID 토큰 대신 저장된 access 토큰을 붙이고 갱신하게 되어 계약이 바뀌었다
  - **조치**: T041에서 고친다
- [x] T024 [US3] [dropped] `createClientPlugin` 기반 첨부 플러그인을 구현한다 — 요청 host와 `BuildConfig.API_BASE_URL`의 host를 비교해 일치할 때만 `Authorization: Bearer`를 붙인다. 계약 A-1~A-6은 contracts/identity-proof-attachment.md §3이 소유한다. A-3 위반은 도메인 예외로 감싸지 않는다(R-008 · R-009). T006·T023에 의존 `core/data/src/main/java/team/mino/core/data/network/plugin/MinoIdentityProofPlugin.kt`
  - **폐기 사유**: ID 토큰 대신 저장된 access 토큰을 붙이고 갱신하게 되어 계약이 바뀌었다
  - **조치**: T042에서 고친다
- [x] T025 [US3] [dropped] `provideHttpClient`가 `IdTokenProvider`를 주입받아 T024의 플러그인을 설치하게 한다. 기존 `convertDomainException`·`ContentNegotiation`·`Logging` 구성은 그대로 둔다. T012·T024에 의존 `core/data/src/main/java/team/mino/core/data/network/di/NetworkModule.kt`
  - **폐기 사유**: ID 토큰 대신 저장된 access 토큰을 붙이고 갱신하게 되어 계약이 바뀌었다
  - **조치**: T042에서 고친다

---

## 의존성과 실행 순서

- 기반은 T031 → T032·T033·T034 → T035 → T036 순서다. 이후의 모든 작업이 T036에 의존한다.
- US1, US2, US3은 서로 독립이다. T042가 들어가기 전의 빌드는 새 세션으로 서버를 쓸 수 없으므로 US1부터 US4까지 함께 병합한다.
- US4의 T043은 T039 뒤에 한다(같은 화면을 고친다). T044는 T037 뒤다.
- T045는 옛 표면을 쓰는 곳을 모두 옮긴 T037~T042 뒤에 한다. T047이 마지막이다.
- `login`과 `account-management`는 T031이 끝나면 인터페이스를, T036이 끝나면 동작을 쓸 수 있다.

---

## 마지막 확인

- [x] FINAL 마지막 확인
