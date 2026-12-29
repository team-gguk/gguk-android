---
version: 1.0.0
status: created
based_on:
  blueprint: { version: 1.0.0 }
created: 2026-12-29
updated: 2026-12-29
---
# 작업 목록: 로그인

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

**목적**: SDK 의존성, 앱 키 주입, 투명 테마

- [ ] T001 카카오 저장소와 SDK 의존성, 앱 키 주입, 카카오 인증 콜백 매니페스트, R8 규칙, CI 환경변수를 더한다. `Theme.Mino.Transparent`를 공용 모듈로 옮기고 `LoginActivity`와 `RoomFormActivity`에 건다. 키가 없어도 빌드돼야 한다. [R-002](research.md), [R-003](research.md), [R-004](research.md) `settings.gradle.kts` `gradle/libs.versions.toml` `feature/login/build.gradle.kts` `feature/login/consumer-rules.pro` `feature/login/src/main/AndroidManifest.xml` `feature/roomform/src/main/AndroidManifest.xml` `feature/sharereceiver/src/main/res/values/themes.xml` `core/common/ui/src/main/res/values/themes.xml` `.github/workflows/cd-qa.yml` `.github/workflows/cd-internal.yml` `docs/operations/cd-pipeline.md`

---

## 2단계: 기반

**목적**: 모든 스토리가 쓰는 전환 계약, 로그인 유스케이스, SDK 호출, 시트

- [ ] T002 [P] 전환 계약의 상수를 더한다 — US1~US5 공통. [contracts/login-launcher.md](contracts/login-launcher.md) `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/LoginLauncher.kt` `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ProfileLauncher.kt`
- [ ] T003 [until:T004] 두 유스케이스의 테스트를 쓴다 — US1·US3·US4. 계정 구분 세 갈래, 전후 조회의 실패가 로그인을 실패시키지 않음, 프로필이 있을 때만 온보딩 완료 기록, 프로필 확인 실패의 전파. [R-005](research.md), [R-006](research.md) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/LoginUseCaseTest.kt` `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ConfirmLoginProfileUseCaseTest.kt`
- [ ] T004 `LoginResult`, `LoginUseCase`, `ConfirmLoginProfileUseCase`를 만든다 — US1·US3·US4. [blueprint.md](blueprint.md) 구성 요소 `core/domain/src/main/kotlin/team/mino/core/domain/model/LoginResult.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/LoginUseCase.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ConfirmLoginProfileUseCase.kt`
- [ ] T005 `SocialLoginClient`와 카카오·구글 구현, `SocialLoginInitializer`를 만들고 앱 시작에 초기화한다 — US1·US3. 키가 비어 있으면 SDK를 부르지 않는다. T001에 의존 [blueprint.md](blueprint.md) 구성 요소 `feature/login/src/main/java/team/mino/feature/login/auth/` `feature/login/src/main/java/team/mino/feature/login/di/` `app/src/main/java/team/mino/MinoApplication.kt`
- [ ] T006 [P] 시트에 진행 중 표시와 닫기 막기를 더하고 `LoginTermsNotice`를 만든다 — US1·US3. 약관 안내는 Figma에 없어 디자인 시스템으로 그린다 `core/common/ui/src/main/java/team/mino/core/common/ui/component/login/` `core/common/ui/src/main/res/values/strings.xml`

---

## 3단계: US1 - 로그인 화면에서 소셜 로그인

**목표**: 카카오나 구글로 로그인해 계정에 맞는 화면에 도착한다.

**독립 검증**: `LoginViewModelTest`, `SplashViewModelTest`와 [quickstart.md](quickstart.md) §3의 V-1~V-5.

- [ ] T007 [US1] [until:T008] 로그인 화면의 테스트를 쓴다. 성공, 취소, 두 갈래 실패, 진행 중 입력 무시, 이미 회원일 때, 프로필 확인만 다시 시도, 초대 확인 대화상자, 이전 중 표시와 이전 실패 `feature/login/src/test/java/team/mino/feature/login/`
- [ ] T008 [US1] `LoginActivity`가 진입 맥락에 따라 화면과 시트를 그리고, 로그인 단계와 실패를 처리하고, 결과를 싣게 한다. 초대 확인 대화상자(US2), 시트(US3), 기록 이전 표시(US4), X 버튼(US5)도 한 화면이라 여기서 만든다. T002·T004·T005·T006에 의존. [blueprint.md](blueprint.md) 주요 흐름 `feature/login/src/main/java/team/mino/feature/login/` `feature/login/src/main/res/values/strings.xml`
- [ ] T009 [US1] 스플래시가 초대로 온 비회원을 로그인 화면으로 보내고, 돌아온 뒤에도 비회원이면 참여 없이 진행하게 한다. mock 시트와 참여용 시트 문구를 없앤다. T008에 의존 `feature/splash/src/` `core/common/ui/src/main/java/team/mino/core/common/ui/component/login/LoginSheet.kt` `core/common/ui/src/main/res/values/strings.xml`

---

## 4단계: US2 - 로그인하지 않고 둘러보기

**목표**: 비회원이 방에 참여하지 않고 온보딩을 마친다.

**독립 검증**: `OnboardingFlowViewModelTest`와 [quickstart.md](quickstart.md) §3의 V-7·V-9.

- [ ] T010 [US2] 온보딩이 비회원이면 초대 코드를 쓰지 않고 들고 있고, 프로필 저장 뒤 튜토리얼로 가게 한다. 프로필 화면의 로그인 결과를 받아 홈이나 초대받은 방으로 보낸다. [contracts/login-launcher.md](contracts/login-launcher.md) §3 `feature/onboarding/src/`

---

## 5단계: US3 - 앱을 쓰다가 로그인 시트로 로그인

**목표**: 하던 일을 잃지 않고 로그인한다.

**독립 검증**: 각 모듈의 ViewModel 테스트와 [quickstart.md](quickstart.md) §3의 V-7·V-8.

- [ ] T011 [US3] `RoomFormActivity`가 폼보다 먼저 로그인 여부를 가르고, 폼 안의 mock 로그인을 없앤다. [R-004](research.md) `feature/roomform/src/`
- [ ] T012 [P] [US3] 온보딩의 프로필 화면에 비회원용 로그인 버튼을 두고, 로그인 결과에 따라 입력을 남기거나 화면을 닫는다 `feature/profile/src/`
- [ ] T013 [P] [US3] 마이페이지가 회원 여부를 세션에서 읽고 `LoginLauncher`를 열게 한다. mock 로그인을 없앤다. 로그아웃과 탈퇴의 mock은 `account-management`가 맡는다 `feature/mypage/src/`

---

## 6단계: US4 - 비회원 기록을 로그인한 계정으로 옮기기

**목표**: 로그인한 뒤 화면에 이전 계정의 데이터가 남지 않는다.

**독립 검증**: 두 모듈의 ViewModel 테스트와 [quickstart.md](quickstart.md) §3의 V-6.

- [ ] T014 [US4] 홈과 알림이 `Active.id`가 바뀌면 처음부터 다시 조회하게 한다 `feature/home/src/` `feature/notifications/src/`

---

## 7단계: US5 - 업데이트한 기존 사용자가 예전 공동방을 열기

**목표**: 예전 공동방을 누르면 로그인하고 그 방으로 이어진다.

**독립 검증**: `RoomListViewModelTest`, `HomeViewModelRoomSheetTest`.

- [ ] T015 [US5] 방 목록이 비회원의 공동방 열기를 막고 로그인으로 보낸다. 방 카드와 다른 탭·푸시가 남긴 요청을 모두 막는다. 로그인하면 그 방을 열고, 없어졌으면 안내한다 `feature/room/src/`
- [ ] T016 [US5] 홈의 방 시트에서 같은 규칙을 지킨다. T014에 의존 `feature/home/src/`

---

## 마무리

**목적**: 결정의 기록

- [ ] T017 SDK 채택과 로그인 시트의 Activity화를 ADR로 남긴다. [R-001](research.md), [R-002](research.md) `docs/adr/`

---

## 의존성과 실행 순서

- T001이 T005보다, T002~T006이 T008보다 먼저다.
- T009~T016은 T008의 전환 계약에 기댄다. 서로 다른 모듈이라 T011~T013은 순서를 바꿔도 된다.
- 기기 검증([quickstart.md](quickstart.md) §3)은 앱 키가 있어야 한다. 키를 받은 뒤 사람이 한다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
