---
version: 1.0.0
status: created
based_on:
  blueprint: { version: 1.0.0 }
created: 2026-12-29
updated: 2026-12-29
---
# 작업 목록: 계정 관리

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

## 1단계: 기반

**목적**: 세 스토리가 쓰는 로그인 수단 저장소와 유스케이스

- [x] T001 [until:T002] 수단 조회·추가·해제의 테스트를 쓴다 — US1·US3. 모르는 종류 제외, 프로필 등록 전의 빈 목록, 409 두 갈래의 구분, 해제 404는 성공, 나머지 실패의 전파. [contracts/identities-api.md](contracts/identities-api.md) `core/data/src/test/java/team/mino/core/data/network/UserApiFixtures.kt` `core/data/src/test/java/team/mino/core/data/network/UserApiServiceTest.kt` `core/data/src/test/java/team/mino/core/data/repository/AccountRepositoryImplTest.kt`
- [x] T002 `AccountRepository`와 데이터 계층 구현, `LogoutUseCase`, `WithdrawUseCase`를 만든다 — US1·US2·US3. [contracts/account-repository.md](contracts/account-repository.md) `core/domain/src/main/kotlin/team/mino/core/domain/model/LoginMethod.kt` `core/domain/src/main/kotlin/team/mino/core/domain/repository/AccountRepository.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/LogoutUseCase.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/WithdrawUseCase.kt` `core/data/src/main/java/team/mino/core/data/network/service/UserApiService.kt` `core/data/src/main/java/team/mino/core/data/network/dto/` `core/data/src/main/java/team/mino/core/data/datasource/` `core/data/src/main/java/team/mino/core/data/repository/`

---

## 2단계: US1 - 로그인한 계정 확인과 로그아웃

**목표**: 연결된 수단을 확인하고 로그아웃한다.

**독립 검증**: `AccountViewModelTest`와 [quickstart.md](quickstart.md)의 V-1·V-2.

- [x] T003 [US1] [until:T004] 계정 정보 화면의 테스트를 쓴다. 수단 조회와 실패 뒤 다시 시도, 조회에 실패해도 로그아웃 가능, 로그아웃의 성공·실패·중복 입력. mock 결과 전달의 테스트를 없앤다 `feature/mypage/src/test/java/team/mino/feature/mypage/account/` `feature/mypage/src/test/java/team/mino/feature/mypage/main/`
- [x] T004 [US1] 계정 정보 화면이 서버의 수단을 보이고 실제로 로그아웃하게 한다. 이메일 줄, 탈퇴 대화상자, `providerName`, 로그아웃 결과 전달을 없앤다. 추가와 해제는 T011이 맡는다. T002에 의존. [blueprint.md](blueprint.md) 구성 요소, [R-005](research.md) `feature/mypage/src/main/java/team/mino/feature/mypage/account/` `feature/mypage/src/main/java/team/mino/feature/mypage/main/` `feature/mypage/src/main/java/team/mino/feature/mypage/MyPageNavigation.kt` `feature/mypage/src/main/res/`

---

## 3단계: US2 - 회원 탈퇴

**목표**: 안내를 확인하고 계정을 지운다.

**독립 검증**: `SessionManagerTest`, `WithdrawViewModelTest`와 [quickstart.md](quickstart.md)의 V-6·V-7.

- [x] T005 [US2] [until:T007] 탈퇴의 테스트를 쓴다. 응답을 잃은 뒤의 재시도와 그런 적이 없을 때의 만료, 화면의 성공·실패·중복 입력 [R-004](research.md) `core/data/src/test/java/team/mino/core/data/session/SessionManagerTest.kt` `feature/mypage/src/test/java/team/mino/feature/mypage/withdraw/`
- [x] T006 [US2] `SessionManager`가 탈퇴 응답을 잃은 세션을 기억해 재시도를 탈퇴로 끝내게 한다. [R-004](research.md) `core/data/src/main/java/team/mino/core/data/session/SessionManager.kt`
- [x] T007 [US2] 탈퇴 화면이 실제로 탈퇴하게 하고 안내 내용을 채운다. 처리하는 동안 뒤로가기를 막고, 탈퇴 결과 전달을 없앤다. T002·T004에 의존. [blueprint.md](blueprint.md) 구성 요소 `feature/mypage/src/main/java/team/mino/feature/mypage/withdraw/` `feature/mypage/src/main/java/team/mino/feature/mypage/main/` `feature/mypage/src/main/java/team/mino/feature/mypage/MyPageNavigation.kt` `feature/mypage/src/main/res/`

---

## 4단계: US3 - 로그인 수단 연결과 해제

**목표**: 수단을 더하고 뺀다.

**독립 검증**: `LoginViewModelTest`, `AccountViewModelTest`와 [quickstart.md](quickstart.md)의 V-3 ~ V-5.

- [x] T008 [US3] [until:T011] 수단 추가와 해제의 테스트를 쓴다. 회원이어도 프로필 확인으로 넘어가지 않음, 연결 결과 세 갈래, 취소와 실패, 해제 뒤 다시 조회, 마지막 수단은 해제 불가 `feature/login/src/test/java/team/mino/feature/login/` `feature/mypage/src/test/java/team/mino/feature/mypage/account/`
- [x] T009 [US3] 전환 계약에 `add_method`와 수단 목록을 더한다. [contracts/login-launcher-add-method.md](contracts/login-launcher-add-method.md) `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/LoginLauncher.kt` `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt`
- [x] T010 [US3] 로그인 창이 `add_method`로 열리면 전달받은 수단만 보이고, 인증한 수단을 지금 계정에 연결하게 한다. T002·T009에 의존. [R-001](research.md) `feature/login/src/main/java/team/mino/feature/login/` `feature/login/src/main/res/values/strings.xml`
- [x] T011 [US3] 계정 정보 화면에서 수단 추가 창을 열고 수단을 해제하게 한다. 결과와 상관없이 목록을 다시 읽는다. T004·T010에 의존. [R-006](research.md) `feature/mypage/src/main/java/team/mino/feature/mypage/account/` `feature/mypage/src/main/java/team/mino/feature/mypage/MyPageNavigation.kt` `feature/mypage/src/main/res/`

---

## 의존성과 실행 순서

- T002가 모든 화면 작업보다 먼저다. T004, T007, T011은 같은 모듈이라 차례로 한다.
- 기기 검증([quickstart.md](quickstart.md))은 실제 계정을 만들고 지우므로 사람이 한다.

---

## 마지막 확인

- [x] FINAL 마지막 확인
