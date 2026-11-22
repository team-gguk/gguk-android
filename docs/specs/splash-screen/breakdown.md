---
version: 1.0.0
status: created
based_on:
  blueprint: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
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

**목적**: 두 스토리가 함께 쓰는 도메인 계약과 화면 골격. 진입 판정(`SplashEntry`·`ProfileRegistrationRepository`)은 US1의 정상 전환(T017)과 US2의 재시도 루프(T024)가 함께 쓰고, 화면 골격·상태·문구는 두 스토리의 화면 작업이 함께 쓴다.

- [x] T004 [P] `SplashEntry` 봉인 타입(`Onboarding`·`Main`)을 만든다. US1의 T017, US2의 T024가 쓴다. 정의는 [data-model.md §1.2](data-model.md) `core/domain/src/main/kotlin/team/mino/core/domain/model/SplashEntry.kt`
- [x] T005 [P] `ProfileRegistrationRepository`에 `isRegistered(): Boolean` 인터페이스를 만든다. T006·T008이 쓴다. 계약은 [contracts/profile-registration.md](contracts/profile-registration.md) `core/domain/src/main/kotlin/team/mino/core/domain/repository/ProfileRegistrationRepository.kt`
- [x] T010 `SplashActivity`와 `SplashShell` 골격을 만들고 매니페스트에 MAIN·LAUNCHER intent-filter를 선언한다. 공개 표면은 `SplashActivity` 하나뿐이며 나머지는 `internal`이다([contracts/splash-ui.md §1](contracts/splash-ui.md)) `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt` `feature/splash/src/main/java/team/mino/feature/splash/SplashShell.kt` `feature/splash/src/main/AndroidManifest.xml`
- [x] T011 `MainActivity`의 MAIN·LAUNCHER intent-filter를 제거한다. 둘 다 LAUNCHER면 런처 아이콘이 두 개 뜨므로 T010과 같은 커밋으로 묶는다 `feature/main/src/main/AndroidManifest.xml`
- [x] T012 `SplashUiState`·`SplashIntent`·`SplashSideEffect`·`SplashToast`를 정의한다. 전이표는 [data-model.md §2](data-model.md) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/`
- [x] T013 [P] 토스트 문구 2종(`네트워크 연결을 확인해주세요`, `일시적인 오류가 발생했어요`)을 더한다. 문구는 PRD `[SCR-001]` Flow C·D가 확정한 값이다 `feature/splash/src/main/res/values/strings.xml`

---

## 3단계: US1 - 브랜드 노출 및 자동 전환

**목표**: 앱을 실행하면 브랜드 화면이 3초 노출되고, 세션 확보와 진입 판정이 끝나면 온보딩 완료 여부에 맞는 화면으로 자동 이동한다.

**독립 검증**: 정상 네트워크에서 앱을 콜드 스타트해 3초(±0.5초) 뒤 프로필·온보딩 완료 여부에 맞는 화면으로 전환되는지, 그동안 스피너가 한 번도 보이지 않는지, 터치가 전환에 영향을 주지 않는지 확인한다([quickstart.md §3-A·B](quickstart.md)). 분기 규칙은 [quickstart.md §2](quickstart.md)의 JVM 테스트가 독립 검증한다.

- [x] T014 [P] [US1] [until:T006] `ResolveSplashEntryUseCaseTest`를 쓴다 — `isRegistered()`가 `false`→`Onboarding`, `true`→`Main`, 예외는 그대로 전파되고 `Onboarding`으로 오판하지 않음(TS-002·TS-003·EC-004). 네 조합으로의 확장은 T033이다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCaseTest.kt`
- [x] T015 [P] [US1] [until:T008] `UserRemoteDataSourceImplTest`를 쓴다 — `401`+`USER_NOT_REGISTERED`는 `false`, `401`+`UNAUTHORIZED`·`TOKEN_EXPIRED`·모르는 `errorCode`는 `Http(401)` 그대로(SC-002). 검증 대상이 `errorCode` 분기를 가진 DataSource(T008)이므로 테스트도 그쪽에 둔다 `core/data/src/test/java/team/mino/core/data/datasource/UserRemoteDataSourceImplTest.kt`
- [x] T007 [P] [US1] `UserApiService`에 `GET /api/v1/users/me` 호출을 더한다. Bearer는 기존 플러그인이 자동 첨부하므로 이 서비스가 토큰을 다루지 않는다 `core/data/src/main/java/team/mino/core/data/network/service/UserApiService.kt`
- [x] T008 [US1] `UserRemoteDataSource` 인터페이스·구현과 바인딩을 만들고, `ProfileRegistrationRepositoryImpl`은 DataSource 위임만 한다(T005·T007에 의존). 응답 대응(`200`→`true`, `401`+`USER_NOT_REGISTERED`→`false`, 그 밖의 `401`→`Http(401)` 그대로, 연결 실패→`Network`)은 [contracts/profile-registration.md](contracts/profile-registration.md)를 따르고, `errorCode` 분기는 DataSource가 갖는다 — `RepositoryImpl`은 `ApiService`를 알지도 예외를 잡지도 않는다([core/data README §3·§4·§6](../../../core/data/README.md)) `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/datasource/di/UserDataSourceModule.kt` `core/data/src/main/java/team/mino/core/data/repository/ProfileRegistrationRepositoryImpl.kt`
- [x] T009 [US1] `ProfileRegistrationRepository` 바인딩을 더한다(T008에 의존). 배치 규칙은 [dependency-injection.md](../../conventions/dependency-injection.md) `core/data/src/main/java/team/mino/core/data/repository/di/`
- [x] T006 [US1] `ResolveSplashEntryUseCase`를 만든다(T004·T005에 의존). 세션은 확보하지 않는다([R-012](research.md#r-012-두-usecase의-조합--resolvesplashentryusecase는-세션을-확보하지-않는다)). 두 근거의 조합은 T032다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCase.kt`
- [x] T016 [US1] `SplashScreen`에 브랜드 레이어(캐릭터 5종·워드마크·태그라인·구름 배경)를 구현한다. 상태와 무관하게 항상 노출한다(FR-001·UX-004) [스플래시 화면(012-1)](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-134659) `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashScreen.kt`
- [x] T017 [US1] `SplashViewModel`에 정상 경로를 구현한다 — 최소 노출 3초와 `EnsureAnonymousSessionUseCase`를 독립 작업으로 띄우고 **둘 다 끝났을 때** `ResolveSplashEntryUseCase`를 호출해 `NavigateTo`를 발행한다(FR-002·UX-002, [R-004](research.md#r-004-3초-최소-노출과-13초-타임아웃의-구현-형태)) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt`
- [x] T018 [US1] `SplashActivity`에 전환을 배선한다 — `Main`은 `MainLauncher`, `Onboarding`은 `ProfileLauncher`에 `PROFILE_ENTRY_POINT_ONBOARDING`을 실어 열고 둘 다 `withFinish = true`(FR-003·FR-004). `OnboardingLauncher`로의 교체는 T034다 `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt`
- [x] T019 [US1] 스플래시가 터치·제스처를 소비하지 않고 전환에 영향을 주지 않게 한다(FR-005·TS-004) `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashScreen.kt`
- [x] T033 [US1] [until:T032] `ResolveSplashEntryUseCaseTest`를 네 조합 전수로 확장한다(T014 위에 얹는다) — `등록+미완료 → Onboarding`(TS-003-1)과 `미등록+완료 → Onboarding`(EC-002-2)을 더하고, 두 Fake의 호출 기록으로 순서를 검증하며, 로컬 조회 실패가 `Main`으로 오판되지 않는 것도 함께 본다(TS-003-2·SC-002). onboarding-flow의 T048이 구현했다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCaseTest.kt`
- [x] T032 [US1] `ResolveSplashEntryUseCase`에 `OnboardingProgressRepository`를 함께 주입해 두 근거를 조합한다(T006 위에 얹는다). 세 갈래는 [contracts/splash-entry-decision.md §2](contracts/splash-entry-decision.md), `isRegistered()` 선행 호출 제약은 같은 문서 §3이다 — 순서를 바꾸면 컴파일도 테스트도 통과하면서 프로필 저장이 깨진다(FR-002·FR-003·FR-004). 같은 커밋에서 `SplashEntry`의 리프 KDoc을 갱신한다([R-018](research.md#r-018-splashentry의-리프를-그대로-두고-의미만-넓힌다)). onboarding-flow의 T047이 구현했다([R-019](research.md#r-019-이-개정의-코드-변경은-온보딩-작업이-실행한다)) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCase.kt` `core/domain/src/main/kotlin/team/mino/core/domain/model/SplashEntry.kt`
- [x] T034 [US1] 온보딩 전환을 `ProfileLauncher` 직접 호출에서 `OnboardingLauncher`로 교체한다(T018 위에 얹는다). 고정할 성질 셋은 [contracts/splash-ui.md §5](contracts/splash-ui.md), 교체 근거는 [onboarding-flow contracts/onboarding-launcher.md §8](../onboarding-flow/contracts/onboarding-launcher.md)이다(FR-003). onboarding-flow의 T049가 구현했다 `feature/splash/src/main/java/team/mino/feature/splash/SplashActivity.kt`

---

## 4단계: US2 - 진입 지점 확보 지연 및 실패 안내

**목표**: 진입 지점 확보가 늦거나 실패해도 사용자가 앱이 멈췄다고 오해하지 않게 하고, 원인이 해소되면 조작 없이 이어간다.

**독립 검증**: 네트워크를 끊고 앱 데이터를 지운 뒤 콜드 스타트해 3초에 스피너·13초에 토스트가 뜨고 어느 화면으로도 넘어가지 않는지, 네트워크를 되살리면 재실행 없이 전환되는지 확인한다([quickstart.md §3-C~F](quickstart.md)). 재실행 경로는 같은 문서 §3-G·G-1이다. 시간 전이와 토스트 갈래는 `SplashViewModelTest`(T020)가 독립 검증한다.

- [x] T020 [P] [US2] [until:T025] `SplashViewModelTest`를 쓴다 — 3초 경과 시 스피너 노출, 13초 경과 시 스피너 해제와 일시적 오류, `Network`와 그 밖(`Auth`·`Http`)이 서로 다른 토스트로 갈리는지, 토스트 반복이 10초 간격을 지키는지(TS-007~TS-010·TS-015) `feature/splash/src/test/java/team/mino/feature/splash/main/vm/SplashViewModelTest.kt`
- [x] T021 [US2] `SplashViewModel`에 스피너 전이를 더한다 — 최소 노출 3초가 지났는데 세션이 미확보면 `isSpinnerVisible = true`, 3초 안에 끝나면 한 번도 노출하지 않는다(FR-006·UX-005) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt`
- [x] T022 [US2] `SplashViewModel`에 13초 전이를 더한다 — 스피너 노출 후 10초가 더 지나면 스피너를 감추고 `ShowToast(TemporaryError)`를 발행한다. `withTimeout`을 쓰지 않는다(`TimeoutCancellationException`이 CEH로 샌다, [R-004](research.md#r-004-3초-최소-노출과-13초-타임아웃의-구현-형태)·[R-013](research.md#r-013-ceh로-새는-실패에도-재시도가-끊기지-않게-한다))(FR-007) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt`
- [x] T023 [US2] 실패 분기를 더한다 — `MinoDomainException.Network`→네트워크 문구, 그 밖의 리프(`Auth`·`Http`)→일시적 오류 문구(FR-008·FR-009·UX-007). 리프→문구 매핑은 ViewModel이 아니라 `SplashRoute`가 갖는다([error_handling.md §5·§8](../../conventions/error_handling.md)) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt` `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashRoute.kt`
- [x] T024 [US2] `SplashViewModel`에 자동 재시도 루프를 더한다 — 실패·시간 초과 뒤에도 세션 확보를 반복 호출하고 성공하면 즉시 전환한다. 횟수 상한을 두지 않으며 도메인 예외 수신에만 종속시키지 않는다(호출자 계약 C-5)(FR-010·EC-005) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt`
- [x] T025 [US2] `SplashViewModel`에 토스트 반복 억제를 더한다 — 직전 표출로부터 10초가 지나지 않으면 발행하지 않는다. 마지막 표출 시각은 UI 상태가 아니라 ViewModel 내부 값이다(UX-006) `feature/splash/src/main/java/team/mino/feature/splash/main/vm/SplashViewModel.kt`
- [x] T026 [US2] `SplashScreen`에 스피너(Material3 `CircularProgressIndicator`, 28dp)와 `MinoSnackbar`를 브랜드 레이어 **위에** 얹는다. 토스트는 좌우 20dp·화면 하단 40dp 띄운 위치다(UX-003·UX-004, 실측 근거는 [R-006](research.md#r-006-오류-토스트의-표현-수단--minosnackbar)) [스플래시_로딩 중](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=3798-166720) [스플래시_네트워크 에러](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=3798-166743) [스플래시_일시적 오류](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=3798-166766) `feature/splash/src/main/java/team/mino/feature/splash/main/screen/SplashScreen.kt`
- [x] T027 [US2] **온라인** 재실행 경로가 지연·실패 경로를 타지 않는지 확인한다 — 온보딩을 완료한 설치에서 저장된 세션이 네트워크 없이 복원되고 스피너·토스트 없이 메인 탭으로 전환된다(FR-011·TS-016-1). 절차는 [quickstart.md §3-G](quickstart.md) `docs/specs/splash-screen/quickstart.md`
- [x] T035 [US2] **오프라인** 재실행이 앱 진입 판정에서 막히는지 확인한다 — 세션은 복원되지만 판정이 끝나지 않아 3초 스피너·13초 토스트를 거쳐 스플래시에 머물고, 네트워크 복구 시 재실행 없이 전환된다(FR-010·FR-011·TS-016·EC-002·EC-006). 절차는 [quickstart.md §3-G-1](quickstart.md). 기대값이 「진입 실패」인 유일한 작업이다 — 메인 탭이 열리면 판정을 건너뛰었거나 실패를 `Main`으로 뭉갠 회귀다([R-020](research.md#r-020-오프라인-재실행이-진입-판정에서-막히는-것을-받아들인다)) `docs/specs/splash-screen/quickstart.md`

---

## 마무리

**목적**: 두 스토리에 걸친 디자인 대조, 품질 게이트, quickstart 검증.

- [x] T028 [P] Figma 대조를 수행한다 — 기본·로딩·네트워크 에러·일시적 오류 4종. 절차는 [figma-design-fidelity.md](../../conventions/figma-design-fidelity.md) [스플래시 화면(012-1)](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-134659) [스플래시_로딩 중](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=3798-166720) [스플래시_네트워크 에러](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=3798-166743) [스플래시_일시적 오류](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=3798-166766) `feature/splash/src/main/java/team/mino/feature/splash/main/screen/`
- [x] T029 `./gradlew :app:assembleQaDebug` 빌드를 확인한다. 헌법 §품질 게이트가 정한 최소선이다 `app/`
- [x] T030 [quickstart.md](quickstart.md)의 검증을 실행한다 — §1 진입점, §2 JVM 테스트, §3-A~G 수동 시나리오, §5 C-5 회귀. §2의 판정 세 갈래와 §3-H는 T032~T034가 들어온 뒤에 돌아간다 `docs/specs/splash-screen/quickstart.md`
- [x] T031 `./gradlew ktlintCheck` 통과를 확인한다 `feature/splash/` `core/domain/` `core/data/`

---

## 의존성과 실행 순서

- **셋업 → 기반 → US1 → US2 → 마무리**의 순서다. 기반의 `core/` 작업(T004·T005)은 T001 없이도 할 수 있다. T010·T011은 런처가 둘이 되는 중간 상태를 남기지 않도록 한 커밋으로 묶는다.
- **US1**은 기반만 있으면 시작할 수 있다. 데이터 경로(T007 → T008 → T009)와 판정(T006)이 끝나야 정상 경로(T017)가 서고, 그것만으로 정상 네트워크에서 동작하는 증분이다. 끝의 세 작업(T033·T032·T034)은 `docs/specs/onboarding-flow`의 `OnboardingProgressRepository`·`OnboardingLauncher`가 있어야 컴파일되는 이 spec 밖의 일정 의존이며, 실제로는 onboarding-flow의 T047~T049가 그 작업의 커밋으로 실행했다([R-019](research.md#r-019-이-개정의-코드-변경은-온보딩-작업이-실행한다)). 이 셋이 들어오기 전에는 프로필 저장 후 온보딩을 중단한 사용자가 메인 탭으로 떨어진다(SC-002 미충족). T032가 들어가면 `./gradlew :core:domain:test :feature:splash:test`로 함께 회귀를 본다.
- **US2**는 US1의 T017에 의존한다. 지연·실패 전이가 정상 경로의 상태 기계 위에 얹히고, 두 스토리가 같은 `SplashViewModel`을 공유하기 때문이다. T021~T025는 같은 파일을 고치므로 한 사람이 순차로 처리한다. T027·T035는 화면이 완성된(T026) 뒤 기기 네트워크 상태만 바꿔 연달아 확인한다.
- **마무리**의 T028은 화면 구현이 끝나는 대로 다른 작업과 병행할 수 있다. T030의 §2 판정 세 갈래와 §3-H는 T032~T034 이후에만 돌아간다. 이 저장소에는 PR을 검증하는 CI가 없으므로 T029·T031은 로컬에서 직접 돌린다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
