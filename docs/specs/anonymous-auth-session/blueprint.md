---
version: 1.0.0
status: created
based_on:
  spec: { version: 1.0.0 }
  constitution: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
---
# 설계: 비회원 익명 인증 세션

## 요약

회원가입 없이 사용자를 구분하는 비회원 세션을 인증 제공자가 발급하게 하고(FR-001), 앱은 그 세션을 확보·복원만 한다(FR-002). 인증 제공자는 Firebase Authentication 익명 인증이다([R-001](./research.md)). 세션의 발급·저장·갱신은 SDK가 소유하고, 앱은 세션도 신원 증명도 따로 저장하지 않는다([R-010](./research.md)).

앱의 나머지 부분에 드러나는 표면은 `:core:domain`의 `AnonymousAuthRepository.ensureSession()`과 이를 감싼 `EnsureAnonymousSessionUseCase` 하나다([R-005](./research.md)). 이 호출은 멱등이다. 이미 확보된 세션이 있으면 왕복 없이 돌려주고, 동시 호출에도 세션을 하나만 만든다(FR-004, [R-004](./research.md)). 실패는 `MinoDomainException.Network`(연결 문제)와 `MinoDomainException.Auth`(그 밖의 실패) 두 리프로 갈라 던진다(FR-013·FR-018, [R-006](./research.md)·[R-007](./research.md)). 재시도와 지연 판정은 호출하는 진입 화면이 소유하고, 데이터 레이어는 1회 확보만 제공한다([R-011](./research.md)).

Mino 서버로 나가는 요청에는 `:core:data`의 Ktor 플러그인이 Firebase ID 토큰을 `Authorization: Bearer`로 싣는다. 대상은 host가 `BuildConfig.API_BASE_URL`과 같은 요청뿐이다(FR-008·FR-011, [R-008](./research.md)·[R-009](./research.md)). 세션은 백업·기기 이전에서 빠진다(FR-007, [R-012](./research.md)). 기존 기기 식별자 경로는 제거되어 이 세션이 사용자 구분의 단일 출처다(FR-015, [R-013](./research.md)).

## 기술 컨텍스트

- **언어와 버전**: Kotlin 2.2.10, AGP 9.1.1(`gradle/libs.versions.toml`). `:core:domain`·`:core:error-handling`은 Kotlin JVM 모듈, `:core:data`는 Android 라이브러리 모듈이다
- **주요 의존성**: Firebase BOM 34.14.0의 `firebase-auth`, `kotlinx-coroutines-play-services` 1.10.2(`Task` → suspend 변환, [R-003](./research.md)), Ktor 3.3.0(`ktor-client-core`의 `createClientPlugin`), Hilt 2.59.2. 모두 `:core:data`의 `build.gradle.kts`에 선언되어 있고, Firebase 의존은 `:core:data`에만 있다([R-002](./research.md))
- **저장소**: 앱은 세션과 신원 증명을 저장하지 않는다. Firebase Auth SDK가 앱 프라이빗 `SharedPreferences`에 세션을 유지한다([R-010](./research.md)). 이 feature는 DataStore를 쓰지 않는다
- **테스트**: JUnit 4.13.2 + kotlinx-coroutines-test + `ktor-client-mock`으로 `:core:data`에서 JVM 단위 테스트를 돌린다. 원천 접근자는 Fake로 대신하고 Firebase SDK를 띄우는 테스트는 두지 않는다([R-015](./research.md)). `:core:data`는 Firebase 예외 인스턴스를 만들기 위해 `testOptions.unitTests.isReturnDefaultValues = true`를 켠다. 명령은 `.sdd-android/config.yaml`의 `impl.checks`를 따른다(`:core:data`는 `testQaDebugUnitTest`). 실기기에서만 판정되는 시나리오는 [quickstart.md](./quickstart.md)가 맡는다
- **대상 플랫폼**: Android, minSdk 29 / targetSdk 36 / compileSdk 36. minSdk 29라 백업 규칙 두 파일(`backup_rules.xml`은 API 30 이하, `data_extraction_rules.xml`은 API 31 이상)이 모두 유효 구간을 갖는다
- **성능 목표와 제약**: SC-001(재실행 시 확보 단계의 네트워크 요청 0회)은 `ensureSession()`의 잠금 밖 빠른 경로가 SDK의 메모리 상태만 읽는 것으로 만족한다. SC-004(동시 요청에도 식별자 1개)는 `Mutex` 안의 재확인으로 만족한다. SC-002(정상 경로는 브랜드 노출 시간 안, 지연은 진행 중 표시)의 임계 시간은 진입 화면 스펙이 정하고, `ensureSession()`은 스스로 타임아웃을 두지 않는다(FR-019). SC-007(만료로 인한 실패 0건)은 요청마다 SDK에 토큰을 받는 것으로 만족한다. SC-005(변조된 신원 증명의 성공률 0%)는 서버의 검증에 기대는 전제다([contracts/identity-proof-attachment.md](./contracts/identity-proof-attachment.md) §4)

## 헌법 준수 확인

| 원칙 | 판정 | 근거 |
|---|---|---|
| [P-001] 단일 출처 문서화(SSOT) | 지킴 | 규약은 링크로만 가리킨다. 값마다 정의하는 곳이 하나다. 인증 제공자 예외의 갈래는 [contracts/identity-proof-attachment.md](./contracts/identity-proof-attachment.md) §2가, 매핑 지점의 목록과 성질은 [error_handling.md](../../conventions/error_handling.md) §3이 정한다. 코드에서는 `auth/extension/Throwable.kt` 하나만 그 열거를 든다. 첨부 판정의 기준 host는 flavor의 `API_BASE_URL` 하나다 |
| [P-002] 레이어 경계와 의존 방향 | 지킴 | Firebase 타입은 `:core:data`의 `auth/` 안에서 끝나고, `repository/`와 `network/`는 `internal` 인터페이스만 본다. `:core:domain`의 계약은 순수 Kotlin 타입(`AnonymousSession`)만 쓴다. 바인딩은 구현을 가진 `:core:data`의 `di/`(`auth/di/`·`repository/di/`)가 소유한다. feature는 `:core:domain`의 UseCase·Repository만 주입받고 `:core:data`를 모른다. 새 모듈은 없다([R-002](./research.md)) |
| [P-003] 결정과 실패는 기록으로 남는다 | 지킴 | 이 feature의 결정은 [research.md](./research.md) R-001~R-016에 있다. 다른 feature를 구속하는 결정은 ADR이 소유한다. 인증 제공자([ADR 2026-08-22](../../adr/2026-08-22-firebase-anonymous-auth-session.md)), 원천별 매핑 지점과 `Auth` 리프([ADR 2026-08-22](../../adr/2026-08-22-domain-exception-mapping-per-source.md)), 재시도 소유자([ADR 2026-08-22](../../adr/2026-08-22-session-retry-owned-by-caller.md))다. 이 설계는 새 ADR을 요구하지 않는다 |
| [P-004] 명세가 구현에 선행한다 | 지킴 | 모든 구성 요소가 spec의 FR·UX로 이어지고, spec에 없는 요구사항을 만들지 않았다. 진입 화면의 표현(문구, 임계 시간, 표시 위치)은 spec이 범위 밖으로 넘긴 것이라 끌어오지 않고, 호출자가 지킬 조건만 계약으로 둔다. `AnonymousAuthRepository.currentSession()`은 다른 feature(공유 수신)가 더한 표면이라 이 설계의 범위에 넣지 않는다 |
| [P-005] 컨벤션은 권고가 아니라 게이트 | 지킴 | 예상 가능한 실패(연결 실패, 발급 실패)는 `Task` → suspend 변환 지점 한 곳에서 화이트리스트로 `MinoDomainException`에 매핑한다. 열거 밖 예외와 `CancellationException`은 원본 그대로 다시 던진다. 성공했는데 사용자가 없는 SDK 응답과, 세션 없이 나가려는 Mino 요청은 계약 위반이라 `checkNotNull`로 버그로 전파한다. 매핑 지점이 원천마다 하나라는 규칙과 `Auth` 리프는 [error_handling.md](../../conventions/error_handling.md) §3과 [core/error-handling/README.md](../../../core/error-handling/README.md) §4에 반영되어 있다 |

## 구조

```text
core/domain/src/main/kotlin/team/mino/core/domain/
├── model/AnonymousSession.kt                  # userId 하나
├── repository/AnonymousAuthRepository.kt      # ensureSession()
└── usecase/EnsureAnonymousSessionUseCase.kt   # Repository 위임

core/error-handling/src/main/kotlin/team/mino/core/errorhandling/
└── MinoDomainException.kt                     # Auth 리프

core/data/
├── build.gradle.kts                           # firebase-auth · coroutines-play-services · isReturnDefaultValues
└── src/
    ├── main/java/team/mino/core/data/
    │   ├── auth/
    │   │   ├── AnonymousAuthProvider.kt(+Impl)   # 세션 확보 원천 접근자 (internal)
    │   │   ├── IdTokenProvider.kt(+Impl)         # 신원 증명 획득 (internal)
    │   │   ├── extension/Task.kt                 # awaitDomain — 단일 매핑 지점
    │   │   ├── extension/Throwable.kt            # toDomainExceptionOrSelf — 화이트리스트
    │   │   └── di/
    │   │       ├── FirebaseAuthModule.kt         # FirebaseAuth @Provides
    │   │       └── AuthProviderModule.kt         # 접근자 @Binds
    │   ├── network/
    │   │   ├── plugin/MinoIdentityProofPlugin.kt # Bearer 첨부 (internal)
    │   │   └── di/NetworkModule.kt               # 플러그인 설치, IdTokenProvider 주입
    │   └── repository/
    │       ├── AnonymousAuthRepositoryImpl.kt    # 멱등 확보 (Mutex)
    │       └── di/AnonymousAuthRepositoryModule.kt
    └── test/java/team/mino/core/data/
        ├── auth/FakeAnonymousAuthProvider.kt
        ├── auth/FirebaseAuthExceptionMappingTest.kt
        ├── network/FakeIdTokenProvider.kt
        ├── network/IdentityProofAttachmentTest.kt
        └── repository/AnonymousAuthRepositoryImplTest.kt

app/src/main/res/xml/
├── backup_rules.xml                           # sharedpref 제외 (API 30 이하)
└── data_extraction_rules.xml                  # cloud-backup·device-transfer에서 sharedpref 제외 (API 31 이상)
```

**구조 결정**: 새 모듈을 만들지 않고 기존 `:core:domain`·`:core:data`·`:core:error-handling` 안에 둔다([R-002](./research.md)). 모듈 책임과 의존 방향은 [modularization.md](../../architecture/modularization.md), 바인딩 소유는 [dependency-injection.md](../../conventions/dependency-injection.md), 패키지 배치는 [core/data/README.md](../../../core/data/README.md)와 [core/domain/README.md](../../../core/domain/README.md)를 따른다. 인증 제공자 SDK는 `auth/`에 인터페이스·구현체 쌍으로 두고, 위임만 하는 DataSource 계층을 끼우지 않는다([R-014](./research.md)). 접근자는 사용처에 따라 둘로 나눈다. `AnonymousAuthProvider`는 Repository가, `IdTokenProvider`는 네트워크 플러그인이 쓴다. 신원 증명 첨부는 `HttpClient` 구성에 있어 feature와 `ApiService`는 인증 코드를 쓰지 않는다. 신원 증명은 도메인 모델로 올리지 않고 `:core:data` 안의 문자열로만 다룬다([R-016](./research.md)). 이 feature는 화면을 만들지 않는다. 세션 확보를 부르는 화면은 다른 feature가 소유한다.

## 설계

### 구성 요소

| 구성 요소 | 위치 | 책임 | 관련 요구사항 |
|---|---|---|---|
| `AnonymousSession` | `core/domain/src/main/kotlin/team/mino/core/domain/model/AnonymousSession.kt` | `data class AnonymousSession(val userId: String)`. 인증 제공자가 부여한 사용자 식별자를 담는다. 앱은 형식을 다시 검증하지 않는다([data-model.md](./data-model.md) §1) | FR-001, FR-002 |
| `AnonymousAuthRepository` | `core/domain/src/main/kotlin/team/mino/core/domain/repository/AnonymousAuthRepository.kt` | `suspend fun ensureSession(): AnonymousSession`. 멱등하고, 이미 확보된 세션은 왕복 없이 돌려주며, 어떤 호출도 세션을 폐기하지 않는다. 실패는 `Network`·`Auth`로 던지고 취소는 전파한다. 스스로 타임아웃을 두지 않는다. 세션을 폐기하는 멤버는 두지 않는다([계약](./contracts/anonymous-auth-repository.md) §2) | FR-001, FR-002, FR-004, FR-014, FR-015, FR-017, FR-019 |
| `EnsureAnonymousSessionUseCase` | `core/domain/src/main/kotlin/team/mino/core/domain/usecase/EnsureAnonymousSessionUseCase.kt` | `suspend operator fun invoke(): AnonymousSession`. Repository에 위임하고 규칙을 더하지 않는다. 호출자는 이 UseCase를 주입받는다([R-005](./research.md), [계약](./contracts/anonymous-auth-repository.md) §3) | FR-001, FR-003 |
| `AnonymousAuthRepositoryImpl` · `AnonymousAuthRepositoryModule` | `core/data/src/main/java/team/mino/core/data/repository/` · `repository/di/` | 잠금 밖에서 `currentUserId()`를 먼저 확인해 있으면 바로 반환하고, 없을 때만 `Mutex` 안에서 다시 확인한 뒤 `signInAnonymously()`를 부른다([R-004](./research.md)). 재설치 뒤에는 SDK에 세션이 없으므로 같은 경로로 새 세션을 받는다. 신규 사용자와 구분하는 분기가 없어 이전 데이터가 없는 상태를 오류로 만들지 않는다. 바인딩은 `@Binds @Singleton` | FR-001, FR-002, FR-004, FR-006, FR-014, FR-017, UX-004 |
| `AnonymousAuthProvider` · `AnonymousAuthProviderImpl` | `core/data/src/main/java/team/mino/core/data/auth/` | `internal`. `suspend fun currentUserId(): String?`는 SDK가 복원해 들고 있는 `currentUser`를 읽어 왕복이 없다. `suspend fun signInAnonymously(): String`은 `awaitDomain()`을 거쳐 발급하고, 성공했는데 사용자가 없으면 `checkNotNull`로 버그로 전파한다. SDK 타입은 이 인터페이스 밖으로 나가지 않는다([계약](./contracts/identity-proof-attachment.md) §1) | FR-001, FR-002, FR-006 |
| `IdTokenProvider` · `IdTokenProviderImpl` | `core/data/src/main/java/team/mino/core/data/auth/` | `internal`. `suspend fun getIdToken(): String?`. 세션이 없으면 `null`이다. `getIdToken(false)`로 유효한 캐시 토큰을 쓰고 만료가 임박하면 SDK가 갱신한다. 토큰을 저장하지 않는다([R-010](./research.md)). 토큰은 SDK가 서명한 JWT다([R-001](./research.md)) | FR-010, FR-012 |
| `FirebaseAuthModule` · `AuthProviderModule` | `core/data/src/main/java/team/mino/core/data/auth/di/` | `FirebaseAuth.getInstance()`를 `@Provides @Singleton`으로 제공하고, 두 접근자를 `@Binds @Singleton`으로 묶는다. 기본 `FirebaseApp`의 초기화는 `:app`의 `google-services.json` 처리에 맡긴다 | FR-001 |
| `awaitDomain` · `toDomainExceptionOrSelf` | `core/data/src/main/java/team/mino/core/data/auth/extension/Task.kt` · `Throwable.kt` | `internal suspend fun <T> Task<T>.awaitDomain(): T`. 모든 인증 제공자 호출이 통과하는 단일 매핑 지점이다. `FirebaseNetworkException`은 `Network`로, `FirebaseTooManyRequestsException`과 `FirebaseAuthException`은 `Auth`로 바꾼다. 열거 밖 예외와 `CancellationException`은 원본 그대로 다시 던진다. 상위 타입 분기를 더하지 않는다([R-006](./research.md), [계약](./contracts/identity-proof-attachment.md) §2) | FR-013, FR-018 |
| `MinoDomainException.Auth` | `core/error-handling/src/main/kotlin/team/mino/core/errorhandling/MinoDomainException.kt` | `class Auth(cause: Throwable) : MinoDomainException(cause = cause)`. 연결은 됐으나 인증 제공자가 세션·신원 증명을 발급하지 못한 경우다. 기존 `Network`와 함께 두 갈래를 가르는 유일한 근거다([R-007](./research.md), [계약](./contracts/domain-exception-auth-leaf.md)) | FR-013, FR-018 |
| `minoIdentityProofPlugin` | `core/data/src/main/java/team/mino/core/data/network/plugin/MinoIdentityProofPlugin.kt` | `internal fun minoIdentityProofPlugin(idTokenProvider: IdTokenProvider): ClientPlugin<Unit>`. `onRequest`에서 요청 host가 `Url(BuildConfig.API_BASE_URL).host`와 같을 때만 `Authorization: Bearer <토큰>`을 붙이고, 앱이 만든 식별자는 싣지 않는다. 토큰이 `null`이면 헤더 없이 내보내지 않고 `checkNotNull`로 전파한다. host가 바뀌는 리다이렉트에서는 Ktor `HttpRedirect`가 `Authorization`을 떼어 낸다([R-008](./research.md)·[R-009](./research.md), [계약](./contracts/identity-proof-attachment.md) §3 A-1~A-6) | FR-003, FR-008, FR-009, FR-011, FR-012, FR-016 |
| `NetworkModule` | `core/data/src/main/java/team/mino/core/data/network/di/NetworkModule.kt` | `provideHttpClient(idTokenProvider: IdTokenProvider)`. `defaultRequest`가 base URL을 채운 뒤 판정이 돌도록 플러그인을 클라이언트 구성에 설치한다. 호출자는 인증 코드를 쓰지 않는다 | FR-008 |
| 백업 제외 규칙 | `app/src/main/res/xml/backup_rules.xml` · `app/src/main/res/xml/data_extraction_rules.xml` | `sharedpref` 도메인을 통째로 제외한다. API 30 이하는 `full-backup-content`, API 31 이상은 `cloud-backup`과 `device-transfer` 양쪽이다. `android:allowBackup="true"`는 그대로다([R-012](./research.md)) | FR-007 |
| 호출자 계약 C-1~C-8 | [contracts/anonymous-auth-repository.md](./contracts/anonymous-auth-repository.md) §4 | 진입 화면이 지킬 조건이다. 첫 Mino 요청보다 먼저 호출하고, 정상 반환 전에는 다음 화면으로 가지 않는다. 실패하면 조작 없이 상한 없이 다시 부르고, 재시도 루프를 도메인 예외 수신에만 묶지 않는다. `Network`와 `Auth`를 다른 안내로 보이고, 지연은 진행 중으로 알리다 임계를 넘으면 `Auth` 안내로 합류시킨다. 정상 속도 경로에는 아무 표현도 보이지 않는다. 표현의 구체값과 임계 시간은 진입 화면 스펙이 정한다([R-011](./research.md)) | FR-003, FR-005, FR-016, FR-018, FR-019, UX-001, UX-002, UX-003 |

이 설계는 다른 feature가 만든 표면을 전제로 쓴다. 어느 쪽도 이 feature가 고치지 않는다.

- 진입 화면(스플래시 소유, `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt`): `EnsureAnonymousSessionUseCase`를 첫 Mino 요청보다 먼저 부르고 호출자 계약 C-1~C-8을 지키는 쪽이다. 실패 안내, 지연 표시, 자동 재시도는 이 화면이 구현한다.
- `AnonymousAuthRepository.currentSession(): AnonymousSession?`(공유 수신 feature가 더한 멤버): 왕복 없이 로컬 세션만 조회하고 발급하지 않는다. `ensureSession()`의 계약을 바꾸지 않는다.

기존 기기 식별자 경로(`DeviceRepository`, `EnsureDeviceIdUseCase`, `device/` 패키지와 그 테스트)는 저장소에 남아 있지 않다. 제거 범위는 [R-013](./research.md)이 정하고, 남지 않았는지는 [quickstart.md](./quickstart.md)의 V-10이 확인한다(FR-015).

### 주요 흐름

**US1. 앱을 처음 켠 사용자의 세션 확보**

1. 진입 화면이 첫 Mino 요청보다 먼저 `EnsureAnonymousSessionUseCase()`를 부른다(C-1). UseCase는 `AnonymousAuthRepository.ensureSession()`에 위임한다.
2. `AnonymousAuthRepositoryImpl`이 잠금 밖에서 `AnonymousAuthProvider.currentUserId()`를 읽는다. 최초 실행이라 `null`이다.
3. `Mutex`를 잡고 다시 확인한다. 동시에 들어온 다른 호출이 이미 발급했으면 그 값을 쓴다. 여전히 없으면 `signInAnonymously()`가 `firebaseAuth.signInAnonymously().awaitDomain()`으로 발급받는다. 동시 호출이 몇 건이어도 발급은 한 번이다(SC-004).
4. 성공하면 `AnonymousSession(userId)`가 돌아간다. SDK가 세션을 앱 프라이빗 `SharedPreferences`에 유지하고, 이 영역은 백업 규칙이 제외한다.
5. 실패하면 `awaitDomain`이 `FirebaseNetworkException`을 `Network`로, `FirebaseTooManyRequestsException`·`FirebaseAuthException`을 `Auth`로 바꿔 던진다. 열거 밖 예외는 원본 그대로 간다.
6. 진입 화면은 리프에 따라 다른 안내를 보이고(C-6), 진입 화면에 머문 채 조작 없이 다시 부른다(C-2·C-3·C-5). 지연은 진행 중으로 알리다가 임계를 넘으면 `Auth` 안내로 합류시킨다(C-7). 정상 속도로 끝나면 아무 표현 없이 다음 화면으로 간다(C-8).

**US2. 앱을 다시 켠 사용자의 세션 복원**

1. 진입 화면이 같은 방식으로 `ensureSession()`을 부른다.
2. SDK가 초기화 때 `SharedPreferences`에서 세션을 복원해 두었으므로 잠금 밖의 `currentUserId()`가 바로 값을 준다. 네트워크 왕복 없이 이전과 같은 `userId`가 돌아간다(SC-001, 오프라인에서도 같다).
3. 세션을 폐기하는 호출 경로가 없고 미사용 기간을 따지는 로직도 없으므로, 오래 켜지 않았어도 같은 `userId`로 복원된다(FR-014·FR-017).
4. 앱을 지우고 다시 설치했거나 백업·기기 이전으로 설치된 단말에는 복원할 세션이 없다. 2단계에서 `null`이 나와 US1의 발급 경로를 타고, 다른 `userId`를 받는다. 신규 사용자와 같은 경로라 오류로 표현되지 않는다(FR-006·FR-007·UX-004).

**US3. 서버가 요청자를 검증하는 흐름**

1. feature가 `ApiService`를 거쳐 Mino 서버 API를 부른다. 호출자는 인증 코드를 쓰지 않는다.
2. `HttpClient`의 `defaultRequest`가 base URL을 채운 뒤 `minoIdentityProofPlugin`의 `onRequest`가 돈다. 요청 host가 `API_BASE_URL`의 host와 다르면 아무것도 붙이지 않는다(FR-011).
3. host가 같으면 `IdTokenProvider.getIdToken()`을 부른다. `IdTokenProviderImpl`은 `currentUser.getIdToken(false).awaitDomain()`으로 SDK의 캐시 토큰을 받고, 만료가 임박했으면 SDK가 갱신한 토큰을 받는다(FR-012).
4. 플러그인이 `Authorization: Bearer <토큰>`을 붙인다. 앱이 만든 식별자는 헤더·본문·쿼리 어디에도 싣지 않는다(FR-009). 서버는 토큰을 검증해 사용자를 특정한다([계약](./contracts/identity-proof-attachment.md) §4).
5. 세션 없이 요청이 나가려 하면(토큰이 `null`) 헤더 없이 내보내지 않고 `checkNotNull`이 버그로 전파한다(FR-016·SC-009). 토큰 획득이 실패하면 매핑된 도메인 예외가 요청 호출부로 전파되고, 호출자의 `runCatchingDomain`이 받는다. 세션은 폐기되지 않는다(EC-008).

## 부속 산출물

- [research.md](./research.md): 결정과 기각한 대안
- [data-model.md](./data-model.md): 엔티티, 필드, 관계, 검증 규칙
- [contracts/](./contracts/): 외부에 드러나는 인터페이스의 계약
- [quickstart.md](./quickstart.md): 끝에서 끝까지 동작함을 확인하는 실행 절차
