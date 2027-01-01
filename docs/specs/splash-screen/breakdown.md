---
version: 2.7.2
status: created
based_on:
  blueprint: { version: 3.1.0 }
created: 2026-11-22
updated: 2027-01-01
---
# 작업 목록: 스플래시 화면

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

**목적**: `:feature:splash` 모듈을 만들고 앱 그래프에 편입한다.

- [x] T001 `:feature:splash`의 빌드 스크립트를 만들고 빌드에 등록한다(`include(":feature:splash")`). 기존 진입형 feature(`feature/profile`)의 빌드 스크립트를 형태의 기준으로 삼는다 `feature/splash/build.gradle.kts` `settings.gradle.kts`
- [x] T002 앱에 `:feature:splash` 의존을 더한다 `app/build.gradle.kts`
- [x] T003 [P] 브랜드 에셋(캐릭터 5종·`gguk` 워드마크·구름 배경)을 WebP로 밀도별 배치한다. 포맷·밀도 규칙은 [component-asset-placement.md §1.1](../../conventions/component-asset-placement.md), export 절차는 [figma-design-fidelity.md §1.3](../../conventions/figma-design-fidelity.md) `feature/splash/src/main/res/drawable-mdpi/` `feature/splash/src/main/res/drawable-xhdpi/` `feature/splash/src/main/res/drawable-xxhdpi/`

---

## 2단계: 기반

**목적**: 여러 스토리가 함께 쓰는 도메인 타입과 저장소, 화면 골격. T037부터 T062까지는 화면을 바꾸지 않는 첫 PR이다([R-039](research.md)).

- [x] T005 [P] `ProfileRegistrationRepository`에 `isRegistered(): Boolean` 인터페이스를 만든다. T006·T008이 쓴다. 계약은 [contracts/profile-registration.md](contracts/profile-registration.md) `core/domain/src/main/kotlin/team/mino/core/domain/repository/ProfileRegistrationRepository.kt`
- [x] T010 `SplashActivity`와 `SplashShell` 골격을 만들고 매니페스트에 MAIN·LAUNCHER intent-filter를 선언한다. 공개 표면은 `SplashActivity` 하나뿐이며 나머지는 `internal`이다([contracts/splash-ui.md §1](contracts/splash-ui.md)) `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt` `feature/splash/src/main/java/team/mino/feature/splash/SplashShell.kt` `feature/splash/src/main/AndroidManifest.xml`
- [x] T011 `MainActivity`의 MAIN·LAUNCHER intent-filter를 제거한다. 둘 다 LAUNCHER면 런처 아이콘이 두 개 뜨므로 T010과 같은 커밋으로 묶는다 `feature/main/src/main/AndroidManifest.xml`
- [x] T037 [P] `OnboardingProgress`에 `sessionId: String?`를 더한다(기본값 `null`). US1의 T042·T043과 US3의 T064가 쓴다. 뜻은 [data-model.md](data-model.md) §2 `core/domain/src/main/kotlin/team/mino/core/domain/model/OnboardingProgress.kt`
- [x] T038 [until:T039] `OnboardingProgressRepositoryImplTest`에 더한다. 쓰기 함수 넷이 지금 세션의 ID를 함께 적고, `reset()`이 그 값도 지우고, 저장된 적이 없으면 `null`이고, 세션이 `Active`가 아니면 아무것도 적지 않는다. 계약은 [invitation-acceptance.md](contracts/invitation-acceptance.md) §3 `core/data/src/test/java/team/mino/core/data/repository/OnboardingProgressRepositoryImplTest.kt`
- [x] T039 온보딩 기록을 쓸 때 세션 ID를 함께 저장한다(T037에 의존). 인터페이스의 시그니처는 바꾸지 않는다. 세션이 `Active`가 아니면 적지 않는다. 키는 [data-model.md](data-model.md) §4 `core/data/src/main/java/team/mino/core/data/datasource/OnboardingProgressEntry.kt` `core/data/src/main/java/team/mino/core/data/datasource/OnboardingProgressLocalDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/OnboardingProgressLocalDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/OnboardingProgressRepositoryImpl.kt`
- [x] T041 [P] [until:T043] `ResolveLocalSplashEntryUseCaseTest`를 쓴다. 지금 세션으로 마친 기록이면 `Main`, 다른 세션의 기록이나 `sessionId`가 없는 기록이면 `null`(TS-016). 조건은 [splash-entry-decision.md](contracts/splash-entry-decision.md) §4 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveLocalSplashEntryUseCaseTest.kt`
- [x] T043 `ResolveLocalSplashEntryUseCase`를 만든다(FR-011). 초대에 걸린 조건은 T064다. 규칙은 [splash-entry-decision.md](contracts/splash-entry-decision.md) §4 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveLocalSplashEntryUseCase.kt`
- [x] T044 [P] [until:T046] `LastMainTabRepositoryImplTest`를 쓴다. 저장한 값이 돌아오고, 저장한 적이 없으면 `null`이다(EC-001) `core/data/src/test/java/team/mino/core/data/repository/LastMainTabRepositoryImplTest.kt`
- [x] T045 [P] `LastMainTabRepository` 인터페이스를 만든다. 계약은 [main-entry.md](contracts/main-entry.md) `core/domain/src/main/kotlin/team/mino/core/domain/repository/LastMainTabRepository.kt`
- [x] T046 `LastMainTabRepository`의 구현과 바인딩을 만든다(T045에 의존). 공유 DataStore를 쓴다. 키는 [data-model.md](data-model.md) §4 `core/data/src/main/java/team/mino/core/data/datasource/LastMainTabLocalDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/LastMainTabLocalDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/datasource/di/LastMainTabDataSourceModule.kt` `core/data/src/main/java/team/mino/core/data/repository/LastMainTabRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/di/LastMainTabRepositoryModule.kt`
- [x] T047 [P] `EXTRA_MAIN_START_TAB`, `EXTRA_MAIN_UNAVAILABLE_INVITE_CODE`, `EXTRA_ONBOARDING_FROM_INVITE_LINK`를 더한다. 앞의 둘의 뜻은 [main-entry.md](contracts/main-entry.md), 셋째는 [splash-ui.md](contracts/splash-ui.md) §4. 뒤의 둘은 `onboarding-flow`도 쓴다 `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt`
- [x] T057 [P] [until:T059] `PendingInvitationRepositoryImplTest`를 쓴다. 마지막 것만 기억하고, `forget`은 같은 코드일 때만 지운다(TS-032). 계약은 [invitation-acceptance.md](contracts/invitation-acceptance.md) §1 `core/data/src/test/java/team/mino/core/data/repository/PendingInvitationRepositoryImplTest.kt`
- [x] T058 [P] `PendingInvitationRepository` 인터페이스를 만든다. 계약은 [invitation-acceptance.md](contracts/invitation-acceptance.md) §1 `core/domain/src/main/kotlin/team/mino/core/domain/repository/PendingInvitationRepository.kt`
- [x] T059 `PendingInvitationRepository`의 구현과 바인딩을 만든다(T058에 의존). 키는 [data-model.md](data-model.md) §4 `core/data/src/main/java/team/mino/core/data/datasource/PendingInvitationLocalDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/PendingInvitationLocalDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/datasource/di/PendingInvitationDataSourceModule.kt` `core/data/src/main/java/team/mino/core/data/repository/PendingInvitationRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/di/PendingInvitationRepositoryModule.kt`
- [x] T073 `:core:domain`에 `:core:error-handling` 의존을 `implementation`으로 더한다. T060과 T062, US1의 T042가 쓴다. 이유는 [R-040](research.md) `core/domain/build.gradle.kts`
- [x] T060 [until:T062] `AcceptInvitationUseCaseTest`를 쓴다. 상태 코드별 결과와 일시적 실패를 그대로 던지는 것을 본다(TS-028·TS-029·TS-036·EC-009). T073에 의존한다. 분류는 [invitation-acceptance.md](contracts/invitation-acceptance.md) §2 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/AcceptInvitationUseCaseTest.kt`
- [x] T061 [P] `InvitationAcceptance`를 만든다. 정의는 [invitation-acceptance.md](contracts/invitation-acceptance.md) §2 `core/domain/src/main/kotlin/team/mino/core/domain/model/InvitationAcceptance.kt`
- [x] T062 `AcceptInvitationUseCase`를 만든다(T061·T073에 의존). 있는 `JoinRoomByInviteCodeUseCase`를 쓴다. 온보딩 기록과 기억한 초대는 바꾸지 않는다. 규칙은 [invitation-acceptance.md](contracts/invitation-acceptance.md) §2(FR-018·FR-019·FR-020) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/AcceptInvitationUseCase.kt`

---

## 3단계: US1 - 브랜드 노출과 자동 전환

**목표**: 앱을 켜면 브랜드 화면이 3초 보이고, 아무것도 누르지 않아도 상태에 맞는 화면으로 넘어간다.

**독립 검증**: [quickstart.md §2](quickstart.md)의 시나리오를 기기에서 확인하고, 판정은 T040과 기반의 T041의 JVM 테스트로 확인한다.

- [x] T015 [P] [US1] [until:T008] `UserRemoteDataSourceImplTest`를 쓴다 — `401`+`USER_NOT_REGISTERED`는 `false`, `401`+`UNAUTHORIZED`·`TOKEN_EXPIRED`·모르는 `errorCode`는 `Http(401)` 그대로(SC-002). 검증 대상이 `errorCode` 분기를 가진 DataSource(T008)이므로 테스트도 그쪽에 둔다 `core/data/src/test/java/team/mino/core/data/datasource/UserRemoteDataSourceImplTest.kt`
- [x] T007 [P] [US1] `UserApiService`에 `GET /api/v1/users/me` 호출을 더한다. Bearer는 기존 플러그인이 자동 첨부하므로 이 서비스가 토큰을 다루지 않는다 `core/data/src/main/java/team/mino/core/data/network/service/UserApiService.kt`
- [x] T008 [US1] `UserRemoteDataSource` 인터페이스·구현과 바인딩을 만들고, `ProfileRegistrationRepositoryImpl`은 DataSource 위임만 한다(T005·T007에 의존). 응답 대응(`200`→`true`, `401`+`USER_NOT_REGISTERED`→`false`, 그 밖의 `401`→`Http(401)` 그대로, 연결 실패→`Network`)은 [contracts/profile-registration.md](contracts/profile-registration.md)를 따르고, `errorCode` 분기는 DataSource가 갖는다 — `RepositoryImpl`은 `ApiService`를 알지도 예외를 잡지도 않는다([core/data README §3·§4·§6](../../../core/data/README.md)) `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/datasource/di/UserDataSourceModule.kt` `core/data/src/main/java/team/mino/core/data/repository/ProfileRegistrationRepositoryImpl.kt`
- [x] T009 [US1] `ProfileRegistrationRepository` 바인딩을 더한다(T008에 의존). 배치 규칙은 [dependency-injection.md](../../conventions/dependency-injection.md) `core/data/src/main/java/team/mino/core/data/repository/di/`
- [x] T016 [US1] `SplashScreen`에 브랜드 레이어(캐릭터 5종·워드마크·태그라인·구름 배경)를 구현한다. 상태와 무관하게 항상 노출한다(FR-001·UX-004) [스플래시 화면(012-1)](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-134659) `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashScreen.kt`
- [x] T018 [US1] `SplashActivity`에 전환을 배선한다 — `Main`은 `MainLauncher`, `Onboarding`은 `ProfileLauncher`에 `PROFILE_ENTRY_POINT_ONBOARDING`을 실어 열고 둘 다 `withFinish = true`(FR-003·FR-004). `OnboardingLauncher`로의 교체는 T034, 싣는 값과 로그인 전환은 T050이다 `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt`
- [x] T019 [US1] 스플래시가 터치·제스처를 소비하지 않고 전환에 영향을 주지 않게 한다(FR-005·TS-004) `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashScreen.kt`
- [x] T034 [US1] 온보딩 전환을 `ProfileLauncher` 직접 호출에서 `OnboardingLauncher`로 교체한다(T018 위에 얹는다). 전환의 규칙은 [contracts/splash-ui.md §4](contracts/splash-ui.md), 교체 근거는 [onboarding-flow contracts/onboarding-launcher.md §8](../onboarding-flow/contracts/onboarding-launcher.md)이다(FR-003). onboarding-flow의 T049가 구현했다 `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt`
- [x] T048 [US1] 메인이 받은 탭에서 시작하고, 탭이 바뀔 때마다 저장한다(T046·T047에 의존). 시작 탭의 우선순위는 [main-entry.md](contracts/main-entry.md). 저장은 `MainViewModel`이 `launchSafely`로 띄우고 실패를 잡지 않는다([error_handling.md §7](../../conventions/error_handling.md))(FR-004·EC-001) `feature/main/src/main/java/team/mino/feature/main/vm/MainViewModel.kt` `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt` `feature/main/src/main/java/team/mino/feature/main/MainShell.kt`
- [x] T074 [US1] `SplashEntry`를 `Login(hasInvite)`, `Onboarding(fromInviteLink)`, `Main`으로 다시 정의하고 `InvitedRoom`을 없앤다. 있는 `ResolveSplashEntryUseCase`가 컴파일되도록 돌려주는 값만 새 타입에 맞추고 판정은 바꾸지 않는다. US1의 T042와 US3의 T064가 쓴다. 뜻은 [data-model.md](data-model.md) §1 `core/domain/src/main/kotlin/team/mino/core/domain/model/SplashEntry.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCase.kt`
- [x] T040 [P] [US1] [until:T042] `ResolveSplashEntryUseCaseTest`를 [splash-entry-decision.md](contracts/splash-entry-decision.md) §1의 1·3·4·6번 줄, §2의 순서, §3의 실패에 맞춰 다시 쓴다. 멈춘 온보딩은 지금 세션의 `PROFILE` 기록과 `sessionId`가 없는 `PROFILE` 기록을 나눠 본다. 세션을 만드는 함수를 부르지 않는 것도 본다(TS-017·TS-002·TS-003-1·TS-003-2·TS-019·TS-020·TS-021) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCaseTest.kt`
- [x] T042 [US1] `ResolveSplashEntryUseCase`를 다시 만든다(T037·T073·T074에 의존). 세션 상태, 이어받기, 프로필, 온보딩 기록으로 정한다. 초대에 걸린 줄은 T064다. 멈춘 온보딩의 조건은 [data-model.md](data-model.md) §2, 규칙은 [splash-entry-decision.md](contracts/splash-entry-decision.md)(FR-003·FR-004·FR-010·FR-012~FR-015) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCase.kt`
- [x] T049 [US1] [until:T050] `SplashViewModelTest`를 다시 쓴다. 13초 임계와 자동 참여의 테스트를 없애고, 3초 전에는 전환하지 않음, 3초 안에 정해지면 스피너가 없음, 3초에 답이 없으면 마친 기록으로 메인, 로그인에서 돌아오면 다시 판정하고 홈으로, 마지막 탭 전달을 본다(TS-001·TS-003·TS-006·TS-016·TS-018) `feature/splash/src/test/java/team/mino/feature/splash/main/vm/SplashViewModelTest.kt`
- [x] T050 [US1] 스플래시의 정상 경로를 새 판정으로 바꾼다(T042·T043·T046·T047에 의존). 상태, 인텐트, 사이드 이펙트는 [data-model.md](data-model.md) §3에서 초대를 뺀 부분이고 전환은 [splash-ui.md](contracts/splash-ui.md) §4다. 13초 임계와 실패를 삼키던 자동 참여를 없앤다. 사이드 이펙트가 바뀌어 Route부터 Activity까지 함께 고쳐야 빌드된다. 푸시와 `SessionGuard`의 표면은 그대로 둔다. 로그인 화면이나 온보딩으로 보낼 때 푸시 도착지를 버리고 `MainEntryGate`를 닫는 동작은 PR #373에 있다. 이미 들어와 있으면 남기고, 아니면 합칠 때 넣는다([R-038](research.md))([blueprint.md](blueprint.md))(FR-001~FR-004·FR-011~FR-013·UX-002) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/` `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashRoute.kt` `feature/splash/src/main/java/team/mino/feature/splash/SplashNavHost.kt` `feature/splash/src/main/java/team/mino/feature/splash/SplashShell.kt` `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt`
- [x] T051 [US1] 진입 판정표를 바꾸는 ADR을 쓰고 ADR 2026-08-29와의 관계, 인덱스를 함께 고친다. 소유권과 `isRegistered()`를 먼저 부르는 순서는 유지하되, 순서의 근거에서 없어진 등록·수정 분기를 빼고 프로필 캐시를 비우는 것만 남긴다. 판정표와 두 기록의 정의를 두는 문서도 하나로 정한다. 근거는 [R-023, R-032](research.md) `docs/adr/`

---

## 4단계: US2 - 도착지를 정하지 못할 때의 안내

**목표**: 늦거나 실패해도 앱이 멈춘 것으로 보이지 않고, 원인이 풀리면 스스로 이어진다.

**독립 검증**: [quickstart.md §3](quickstart.md)의 시나리오를 기기에서 확인하고, 시점과 간격은 T053의 JVM 테스트로 확인한다.

- [x] T021 [US2] `SplashViewModel`에 스피너 전이를 더한다 — 최소 노출 3초가 지났는데 도착지가 정해지지 않았으면 `isSpinnerVisible = true`, 3초 안에 끝나면 한 번도 노출하지 않는다(FR-006·UX-005) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt`
- [x] T023 [US2] 실패 분기를 더한다. 문구는 T056이 바꾼다 — `MinoDomainException.Network`→네트워크 문구, 그 밖의 리프(`Auth`·`Http`)→일시적 오류 문구(FR-008·FR-009·UX-007). 리프→문구 매핑은 ViewModel이 아니라 `SplashRoute`가 갖는다([error_handling.md §5·§8](../../conventions/error_handling.md)) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt` `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashRoute.kt`
- [x] T025 [US2] `SplashViewModel`에 토스트 반복 억제를 더한다 — 직전 표출로부터 10초가 지나지 않으면 발행하지 않는다. 마지막 표출 시각은 UI 상태가 아니라 ViewModel 내부 값이다(UX-006) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt`
- [x] T053 [US2] [until:T054] `SplashViewModelTest`에 더한다. 스피너는 도착지가 정해질 때까지 유지, 3초 전의 실패는 3초에 알림, 실패가 없으면 알리지 않음, 직전 안내에서 10초, 이어받기 실패와 매핑되지 않은 실패에도 재시도가 이어짐, 안내 중에 정해지면 바로 전환(TS-007·TS-012·TS-014·TS-015·TS-022·EC-003·EC-005·EC-008) `feature/splash/src/test/java/team/mino/feature/splash/main/vm/SplashViewModelTest.kt`
- [x] T054 [US2] `SplashViewModel`의 재시도와 안내 시점을 맞춘다(T050에 의존). 규칙은 [splash-ui.md](contracts/splash-ui.md) §3(FR-006·FR-010·UX-005·UX-006) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt`
- [x] T055 [US2] `SplashScreen`의 자체 토스트를 없애고 스피너를 소개 문구 아래로 옮긴다. 토스트 인자가 사라지므로 Route의 호출도 함께 고친다. 요소는 [splash-ui.md](contracts/splash-ui.md) §2(FR-006·UX-001·UX-004) [늦어질 때](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-292368) `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashScreen.kt` `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashScreenPreview.kt` `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashRoute.kt`
- [x] T056 [US2] `SplashRoute`가 실패를 셸의 스낵바로 올린다(T055와 `group-room-form`의 공용 스낵바에 의존). 3초 뒤 거두는 것은 셸이 한다([R-037](research.md)). 문구를 [splash-ui.md](contracts/splash-ui.md) §2의 표로 바꾸고 옛 문구를 지운다(FR-008·FR-009·UX-007·UX-008) [인터넷 끊김](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-292396) [불러오지 못함](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-292459) `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashRoute.kt` `feature/splash/src/main/res/values/strings.xml`

---

## 5단계: US3 - 초대 링크로 들어온 사용자

**목표**: 초대 링크를 누른 사용자를 상태에 맞는 화면으로 보내고, 프로필이 있는 회원은 바로 방에 참여시킨다.

**독립 검증**: [quickstart.md §4](quickstart.md)의 시나리오를 기기에서 확인한다. 참여의 결과 분류는 기반의 T060, 초대를 지우고 남기는 조건은 T063·T067의 JVM 테스트로 확인한다.

- [x] T066 [US3] 메인이 `EXTRA_MAIN_UNAVAILABLE_INVITE_CODE`를 받으면 홈 위에 참여할 수 없다는 확인창을 띄우며 그 초대를 지운다(T047·T048·T059와 `group-room-form`의 `MinoConfirmDialog`에 의존). 규칙은 [main-entry.md](contracts/main-entry.md), 문구는 spec UX-009(FR-019) [참여할 수 없는 초대](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-299152) `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt` `feature/main/src/main/java/team/mino/feature/main/MainShell.kt` `feature/main/src/main/java/team/mino/feature/main/vm/MainViewModel.kt` `feature/main/src/main/res/values/strings.xml`
- [x] T063 [US3] [until:T064] 두 판정 테스트에 초대를 더한다. [splash-entry-decision.md](contracts/splash-entry-decision.md) §1의 1번 줄의 `hasInvite`와 2·5번 줄, 4번 줄의 `fromInviteLink`, 줄의 우선순위, 6번 줄에서 비회원의 초대를 지우는 것, §4의 초대 조건을 본다(TS-023~TS-026·TS-030·TS-031·TS-037·EC-010·EC-011·EC-013) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCaseTest.kt` `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveLocalSplashEntryUseCaseTest.kt`
- [x] T064 [US3] `SplashEntry.JoinInvitation`을 더하고 두 판정에 초대를 넣는다(T042·T043·T058에 의존). `isInviteLinkEntry` 인자가 생긴다. 멈춘 온보딩의 줄은 이 인자로 `fromInviteLink`를 채운다([R-036](research.md)). 규칙은 [splash-entry-decision.md](contracts/splash-entry-decision.md)(FR-016·FR-017·FR-018·FR-021·FR-022) `core/domain/src/main/kotlin/team/mino/core/domain/model/SplashEntry.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCase.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveLocalSplashEntryUseCase.kt`
- [x] T067 [US3] [until:T068] `SplashViewModelTest`에 초대를 더한다. 판정보다 먼저 저장, 로그인 뒤 참여, 결과별 전환, 참여한 뒤 완료 기록과 초대 삭제의 순서, 참여할 수 없으면 초대를 남긴 채 코드를 메인에 넘김, 일시적 실패에서 초대가 남음, 3초 전 실패는 3초에 확인창, 확인창 동안 스피너 숨김, 다시 시도, 나중에 하기, 세션이 끝난 실패는 로그인, 매핑되지 않은 실패에도 확인창을 띄우고 예외를 다시 던짐, 온보딩을 멈춘 회원은 참여하지 않고 `fromInviteLink`를 실어 온보딩으로(TS-027·TS-029·TS-033~TS-037·EC-010·EC-014·EC-015·EC-016) `feature/splash/src/test/java/team/mino/feature/splash/main/vm/SplashViewModelTest.kt`
- [x] T068 [US3] `SplashViewModel`에 초대의 저장과 참여, 결과를 받은 뒤의 기록과 초대 삭제, 확인창 상태를 더하고 전환을 배선한다(T059·T062·T064·T066에 의존). 온보딩에는 초대 코드를 싣지 않고, `EXTRA_ONBOARDING_FROM_INVITE_LINK`로 링크로 들어왔는지만 싣는다. 기록과 삭제의 순서는 [invitation-acceptance.md](contracts/invitation-acceptance.md) §2다. 상태와 전이는 [data-model.md](data-model.md) §3, 시간은 [splash-ui.md](contracts/splash-ui.md) §3이다. 사이드 이펙트가 늘어 Route부터 Activity까지 함께 고친다(FR-006·FR-018~FR-022) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/` `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashRoute.kt` `feature/splash/src/main/java/team/mino/feature/splash/SplashNavHost.kt` `feature/splash/src/main/java/team/mino/feature/splash/SplashShell.kt` `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt`
- [x] T069 [US3] 스플래시에 참여하지 못했다는 확인창을 얹는다(T068과 `group-room-form`의 `MinoConfirmDialog`에 의존). 시안이 없어 참여할 수 없는 초대의 모양을 따른다. 요소와 문구는 [splash-ui.md](contracts/splash-ui.md) §2(UX-001·UX-010) [참여할 수 없는 초대](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-299152) `feature/splash/src/main/java/team/mino/feature/splash/main/screen/` `feature/splash/src/main/res/values/strings.xml`
- [x] T070 [US3] 초대 링크로 들어온 진입을 다룬다(T068에 의존). 앱이 켜져 있었으면 태스크를 비우고 다시 열고, 최근 앱에서 되살아난 링크는 쓰지 않으며, 화면이 다시 만들어져도 링크를 한 번만 쓴다. 푸시 도착지가 있는 인텐트는 새 링크로 다루지 않는다. 규칙은 [splash-ui.md](contracts/splash-ui.md) §1, 근거는 [R-029, R-035](research.md)(FR-016·FR-018) `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt` `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt` `feature/splash/src/test/java/team/mino/feature/splash/main/vm/SplashViewModelTest.kt`

---

## 마무리

**목적**: 세 스토리에 걸친 디자인 대조와 기기 확인.

- [x] T071 spec의 화면 다섯을 Figma와 대조하고 어긋난 값을 고친다. 절차는 [figma-design-fidelity.md](../../conventions/figma-design-fidelity.md) [스플래시](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-292348) [늦어질 때](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-292368) [인터넷 끊김](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-292396) [불러오지 못함](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-292459) [참여할 수 없는 초대](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-299152) `feature/splash/src/main/java/team/mino/feature/splash/main/screen/` `app/src/main/res/`
- [ ] T072 [quickstart.md](quickstart.md)를 처음부터 끝까지 실행한다 `docs/specs/splash-screen/quickstart.md`

---

## 폐기된 작업

- [x] T004 [P] [dropped] `SplashEntry` 봉인 타입(`Onboarding`·`Main`)을 만든다. US1의 T017, US2의 T024가 쓴다. 정의는 [data-model.md §1.2](data-model.md) `core/domain/src/main/kotlin/team/mino/core/domain/model/SplashEntry.kt`
  - **폐기 사유**: `SplashEntry`의 리프가 바뀌었다([R-023](research.md)).
  - **조치**: T074와 T064가 다시 정의한다.
- [x] T006 [US1] [dropped] `ResolveSplashEntryUseCase`를 만든다(T004·T005에 의존). 세션은 확보하지 않는다([R-012](research.md)). 두 근거의 조합은 T032다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCase.kt`
  - **폐기 사유**: 세션 처리가 판정 안으로 들어오고 판정표가 바뀌었다([R-022](research.md)).
  - **조치**: T042가 같은 파일을 다시 쓴다.
- [x] T012 [dropped] `SplashUiState`·`SplashIntent`·`SplashSideEffect`·`SplashToast`를 정의한다. 전이표는 [data-model.md §2](data-model.md) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/`
  - **폐기 사유**: 상태, 인텐트, 사이드 이펙트가 바뀌었다([data-model.md](data-model.md) §3).
  - **조치**: T050과 T068이 다시 쓴다.
- [x] T013 [P] [dropped] 토스트 문구 2종(`네트워크 연결을 확인해주세요`, `일시적인 오류가 발생했어요`)을 더한다. 문구는 PRD `[SCR-001]` Flow C·D가 확정한 값이다 `feature/splash/src/main/res/values/strings.xml`
  - **폐기 사유**: spec이 문구를 바꿨다(FR-008·FR-009).
  - **조치**: T056이 옛 문구를 지운다.
- [x] T014 [P] [US1] [dropped] `ResolveSplashEntryUseCaseTest`를 쓴다 — `isRegistered()`가 `false`→`Onboarding`, `true`→`Main`, 예외는 그대로 전파되고 `Onboarding`으로 오판하지 않음(TS-002·TS-003·EC-004). 네 조합으로의 확장은 T033이다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCaseTest.kt`
  - **폐기 사유**: 검증하던 판정이 바뀌었다.
  - **조치**: T040이 같은 파일을 다시 쓴다.
- [x] T017 [US1] [dropped] `SplashViewModel`에 정상 경로를 구현한다 — 최소 노출 3초와 `EnsureAnonymousSessionUseCase`를 독립 작업으로 띄우고 **둘 다 끝났을 때** `ResolveSplashEntryUseCase`를 호출해 `NavigateTo`를 발행한다(FR-002·UX-002, [R-004](research.md)) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt`
  - **폐기 사유**: 스플래시가 세션을 만들지 않고, 서버의 답을 3초까지만 기다리는 경우가 생겼다([R-024](research.md)).
  - **조치**: T050이 다시 쓴다.
- [x] T020 [P] [US2] [dropped] `SplashViewModelTest`를 쓴다 — 3초 경과 시 스피너 노출, 13초 경과 시 스피너 해제와 일시적 오류, `Network`와 그 밖(`Auth`·`Http`)이 서로 다른 토스트로 갈리는지, 토스트 반복이 10초 간격을 지키는지(TS-007~TS-010·TS-015) `feature/splash/src/test/java/team/mino/feature/splash/main/vm/SplashViewModelTest.kt`
  - **폐기 사유**: 13초 임계가 없어졌다([R-021](research.md)).
  - **조치**: T049, T053, T067이 같은 파일을 다시 쓴다.
- [x] T022 [US2] [dropped] `SplashViewModel`에 13초 전이를 더한다 — 스피너 노출 후 10초가 더 지나면 스피너를 감추고 `ShowToast(TemporaryError)`를 발행한다. `withTimeout`을 쓰지 않는다(`TimeoutCancellationException`이 CEH로 샌다, [R-004](research.md)·[R-013](research.md))(FR-007) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt`
  - **폐기 사유**: 13초 임계가 없어졌다([R-021](research.md)).
  - **조치**: T050이 코드를 지운다.
- [x] T024 [US2] [dropped] `SplashViewModel`에 자동 재시도 루프를 더한다 — 실패·시간 초과 뒤에도 세션 확보를 반복 호출하고 성공하면 즉시 전환한다. 횟수 상한을 두지 않으며 도메인 예외 수신에만 종속시키지 않는다(호출자 계약 C-5)(FR-010·EC-005) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt`
  - **폐기 사유**: 세션 확보를 되풀이하던 것이 판정 전체의 재시도로 바뀌었다.
  - **조치**: T054가 다시 맞춘다.
- [x] T026 [US2] [dropped] `SplashScreen`에 스피너(Material3 `CircularProgressIndicator`, 28dp)와 `MinoSnackbar`를 브랜드 레이어 **위에** 얹는다. 토스트는 좌우 20dp·화면 하단 40dp 띄운 위치다(UX-003·UX-004, 실측 근거는 [R-006](research.md)) [스플래시_로딩 중](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=3798-166720) [스플래시_네트워크 에러](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=3798-166743) [스플래시_일시적 오류](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=3798-166766) `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashScreen.kt`
  - **폐기 사유**: 스낵바를 셸이 그리고 스피너의 위치가 바뀌었다([R-027](research.md)).
  - **조치**: T055가 자체 토스트를 지운다.
- [x] T027 [US2] [dropped] **온라인** 재실행 경로가 지연·실패 경로를 타지 않는지 확인한다 — 온보딩을 완료한 설치에서 저장된 세션이 네트워크 없이 복원되고 스피너·토스트 없이 메인 탭으로 전환된다(FR-011·TS-016-1). 절차는 [quickstart.md §3-G](quickstart.md) `docs/specs/splash-screen/quickstart.md`
  - **폐기 사유**: 확인하던 화면과 판정이 바뀌었다.
  - **조치**: 조치 불필요. T072가 다시 확인한다.
- [x] T028 [P] [dropped] Figma 대조를 수행한다 — 기본·로딩·네트워크 에러·일시적 오류 4종. 절차는 [figma-design-fidelity.md](../../conventions/figma-design-fidelity.md) [스플래시 화면(012-1)](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-134659) [스플래시_로딩 중](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=3798-166720) [스플래시_네트워크 에러](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=3798-166743) [스플래시_일시적 오류](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=3798-166766) `feature/splash/src/main/java/team/mino/feature/splash/main/screen/`
  - **폐기 사유**: 대조하던 시안이 바뀌었다.
  - **조치**: 조치 불필요. T071이 다시 대조한다.
- [x] T029 [dropped] `./gradlew :app:assembleQaDebug` 빌드를 확인한다. 헌법 §품질 게이트가 정한 최소선이다 `app/`
  - **폐기 사유**: 개정 전 코드의 빌드 확인이다.
  - **조치**: 조치 불필요. 작업마다의 검사와 마지막 확인이 대신한다.
- [x] T030 [dropped] [quickstart.md](quickstart.md)의 검증을 실행한다 — §1 진입점, §2 JVM 테스트, §3-A~G 수동 시나리오, §5 C-5 회귀. §2의 판정 세 갈래와 §3-H는 T032~T034가 들어온 뒤에 돌아간다 `docs/specs/splash-screen/quickstart.md`
  - **폐기 사유**: 검증 가이드를 다시 썼다.
  - **조치**: 조치 불필요. T072가 다시 실행한다.
- [x] T031 [dropped] `./gradlew ktlintCheck` 통과를 확인한다 `feature/splash/` `core/domain/` `core/data/`
  - **폐기 사유**: 개정 전 코드의 확인이다.
  - **조치**: 조치 불필요. 작업마다의 검사가 대신한다.
- [x] T032 [US1] [dropped] `ResolveSplashEntryUseCase`에 `OnboardingProgressRepository`를 함께 주입해 두 근거를 조합한다(T006 위에 얹는다). 세 갈래는 [contracts/splash-entry-decision.md §2](contracts/splash-entry-decision.md), `isRegistered()` 선행 호출 제약은 같은 문서 §3이다 — 순서를 바꾸면 컴파일도 테스트도 통과하면서 프로필 저장이 깨진다(FR-002·FR-003·FR-004). 같은 커밋에서 `SplashEntry`의 리프 KDoc을 갱신한다([R-018](research.md)). onboarding-flow의 T047이 구현했다([R-019](research.md)) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCase.kt` `core/domain/src/main/kotlin/team/mino/core/domain/model/SplashEntry.kt`
  - **폐기 사유**: 완료 기록이 없다는 것만으로 온보딩을 열지 않는다([R-023](research.md)).
  - **조치**: T042가 같은 파일을 다시 쓴다.
- [x] T033 [US1] [dropped] `ResolveSplashEntryUseCaseTest`를 네 조합 전수로 확장한다(T014 위에 얹는다) — `등록+미완료 → Onboarding`(TS-003-1)과 `미등록+완료 → Onboarding`(EC-002-2)을 더하고, 두 Fake의 호출 기록으로 순서를 검증하며, 로컬 조회 실패가 `Main`으로 오판되지 않는 것도 함께 본다(TS-003-2·SC-002). onboarding-flow의 T048이 구현했다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCaseTest.kt`
  - **폐기 사유**: 검증하던 판정이 바뀌었다.
  - **조치**: T040이 같은 파일을 다시 쓴다.
- [x] T035 [US2] [dropped] **오프라인** 재실행이 앱 진입 판정에서 막히는지 확인한다 — 세션은 복원되지만 판정이 끝나지 않아 3초 스피너·13초 토스트를 거쳐 스플래시에 머물고, 네트워크 복구 시 재실행 없이 전환된다(FR-010·FR-011·TS-016·EC-002·EC-006). 절차는 [quickstart.md §3-G-1](quickstart.md). 기대값이 「진입 실패」인 유일한 작업이다 — 메인 탭이 열리면 판정을 건너뛰었거나 실패를 `Main`으로 뭉갠 회귀다([R-020](research.md)) `docs/specs/splash-screen/quickstart.md`
  - **폐기 사유**: spec FR-011이 오프라인 재실행을 메인 탭으로 보낸다([R-024](research.md)).
  - **조치**: 조치 불필요. T072가 바뀐 기대값으로 확인한다.

---

## 의존성과 실행 순서

- **기반 → US1 → US2 → US3 → 마무리**의 순서다. 세 스토리가 `SplashViewModel`과 `SplashRoute`를 함께 고치므로 스토리를 동시에 진행하지 않는다.
- **앱 전체가 빌드되지 않는 구간이 두 번 있다.** T074부터 T050 전까지와 T064부터 T068 전까지다. `SplashEntry`가 먼저 바뀌고 `:feature:splash`가 나중에 따라오기 때문이다. 바꾸는 모듈의 앱 코드는 작업마다 빌드된다. `:core:domain`의 테스트는 T040과 T042가 끝나야 컴파일된다. 이 구간을 나눠 병합하지 않는다.
- **기반을 먼저 `develop`에 넣는다.** `onboarding-flow`가 이것을 받아 구현을 시작한다([R-039](research.md)).
- **푸시 PR #373을 기다리지 않는다.** `SplashActivity`, `MainActivity`, `MainShell`이 겹치므로 나중에 머지하는 쪽이 맞춘다([R-038](research.md)).
- **US1과 US2**만으로 초대 없는 실행이 완성된다. 다만 T050이 옛 자동 참여를 없애므로 US3을 마치기 전에는 배포하지 않는다.
- **공용 확인창과 스낵바는 [`group-room-form`](../group-room-form/breakdown.md)의 T091~T093이 만든다.** 그 PR이 `develop`에 들어간 뒤 이 브랜치에 병합하고 T056, T066, T069를 한다. 앞의 작업은 기다리지 않는다([R-037](research.md)).
- **`onboarding-flow`와 함께 배포한다.** T068 뒤로는 온보딩에 초대 코드를 싣지 않는다. 온보딩이 저장소에서 읽도록 바뀌기 전에는 프로필이 없는 회원과 온보딩을 멈춘 회원의 초대가 처리되지 않는다. 둘 다 `develop`에 들어간 뒤에 배포한다([blueprint.md](blueprint.md)의 「다른 feature와 맞출 것」).

---

## 마지막 확인

- [ ] FINAL 마지막 확인
