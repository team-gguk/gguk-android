---
version: 2.3.0
status: created
based_on:
  blueprint: { version: 2.0.1 }
created: 2026-11-22
updated: 2026-12-31
---
# 작업 목록: 프로필 설정 및 수정 (Profile Setup & Edit)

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

**목적**: `:feature:profile`을 빌드에 등록하고, 이후 단계의 테스트가 실행될 수 있게 만든다.

- [x] T001 `:feature:profile`을 빌드에 등록한다(`include(":feature:profile")`) `settings.gradle.kts`
- [x] T002 `:feature:profile`의 빌드 스크립트를 만든다 — `alias(libs.plugins.mino.android.feature)` + `namespace = "team.mino.feature.profile"` + `testImplementation(libs.kotlinx.coroutines.test)`(T038의 실행 전제). 버전 카탈로그에 새 항목을 만들지 않는다([blueprint.md §기술 컨텍스트](blueprint.md)) `feature/profile/build.gradle.kts`
- [x] T003 앱의 진입형 feature 목록에 `implementation(project(":feature:profile"))`를 더한다 `app/build.gradle.kts`
- [x] T004 `:core:domain`에 `testImplementation(libs.junit)`을 더한다 — T007·T010의 실행 전제다 `core/domain/build.gradle.kts`

---

## 2단계: 기반

**목적**: 두 진입점이 공유하는 화면 한 벌(FR-001)과, 그 화면이 서기 위한 도메인·데이터·디자인 시스템·전환 계약. 묶음마다 어느 스토리가 쓰는지 제목에 적는다. 뒤쪽 작업 가운데 앞 작업의 산출물을 바꾸는 것(타입 변경, 원격 연동, 기본 아바타)은 그 산출물을 만든 작업 바로 뒤에 둔다.

### 도메인 계약 (`:core:domain`) — US1·US2·US3 전부가 쓴다

- [x] T005 [P] `Profile` 모델을 만든다([data-model.md §1](data-model.md)). T061이 아바타 필드 타입을 바꾼다 `core/domain/src/main/kotlin/team/mino/core/domain/model/Profile.kt`
- [x] T006 [P] `ProfileRepository` 인터페이스를 만든다([repository 계약](contracts/profile-repository-contract.md)). T062가 `refreshProfile()`을 더한다 `core/domain/src/main/kotlin/team/mino/core/domain/repository/ProfileRepository.kt`
- [x] T007 [P] [until:T008] `ValidateNicknameUseCaseTest`를 쓰고 실패를 확인한다. 케이스는 repository 계약 §테스트 계약이 지정한 `민`·`abc1`·`  민호  `·공백만·한글 30자·낱자 `ㄱㄱ`의 6건이다. T120이 기대값을 바꾼다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ValidateNicknameUseCaseTest.kt`
- [x] T087 [until:T008] `ValidateNicknameUseCaseTest`에 중간 공백 케이스 1건을 더한다. 검증 대상은 [repository 계약 §테스트 계약](contracts/profile-repository-contract.md)이 소유하며, 회귀 방지용이다([R-048](research.md#r-048-분석이-드러낸-문서의-빈틈--계약이-요구한-검증이-작업이-되지-못했다)). T120이 기대값을 바꾼다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ValidateNicknameUseCaseTest.kt`
- [x] T008 `ValidateNicknameUseCase`를 구현한다(T007을 통과시킨다). T122가 규칙을 바꾼다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ValidateNicknameUseCase.kt`
- [x] T009 [until:T011] 도메인 테스트용 `FakeProfileRepository`를 `SaveProfileUseCaseTest.kt` 안의 `private class`로 쓴다. 저장 값 보관과 예외 주입을 지원한다(T010이 쓴다). 별도 파일은 만들지 않는다([R-046](research.md#r-046-develop-대조로-드러난-사실--도메인-테스트-fake는-별도-파일이-아니다)). T064가 이어받는다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/SaveProfileUseCaseTest.kt`
- [x] T010 [until:T011] `SaveProfileUseCaseTest`를 쓰고 실패를 확인한다 — trim된 값 저장 · 무효 입력 차단 · Repository 예외 전파 3건. T064가 새 타입으로 갱신한다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/SaveProfileUseCaseTest.kt`
- [x] T011 `SaveProfileUseCase`를 구현한다(T010을 통과시킨다). T065가 파라미터 타입을 바꾼다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/SaveProfileUseCase.kt`
- [x] T060 [P] `ProfileAvatar` enum 12항목을 만든다. 선언 순서는 `MinoProfileAvatar`와 같게 두고(T077의 전제), 그림·서버 문자열을 갖지 않는다([data-model.md §1](data-model.md), [R-037](research.md#r-037-아바타-식별자--도메인-profileavatar-enum-서버-표현은-avatarcolor-문자열)). T106이 13번째 항목을 더한다 `core/domain/src/main/kotlin/team/mino/core/domain/model/ProfileAvatar.kt`
- [x] T061 `Profile`의 필드를 `avatarId: Int`에서 `avatar: ProfileAvatar`로 바꾸고, KDoc의 `Avatar { id: integer }` 근거 서술을 걷어낸다(그 스키마는 배포 문서에 없다). T060에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/model/Profile.kt`
- [x] T062 [P] `ProfileRepository`에 `suspend fun refreshProfile()`을 더한다. 미등록은 실패가 아니라는 계약과 `saveProfile`의 "원격 성공 → 캐시 갱신" 순서를 KDoc에 싣고, "지금은 발화 원천이 없다" 단서를 지운다([repository 계약](contracts/profile-repository-contract.md), [R-039](research.md#r-039-repository-표면--observeprofile--refreshprofile--saveprofile-세-멤버-부분-재검토됨2026-12-30)). T160이 저장 함수를 둘로 나눈다 `core/domain/src/main/kotlin/team/mino/core/domain/repository/ProfileRepository.kt`
- [x] T064 [until:T065] `SaveProfileUseCaseTest`를 새 타입으로 갱신하고 실패를 확인한다. 검증 대상 3건(trim 저장·무효 입력 차단·예외 전파)은 그대로이고, 파일 안의 `private class FakeProfileRepository`에 `refreshProfile()`과 아바타 타입을 함께 반영한다([R-046](research.md#r-046-develop-대조로-드러난-사실--도메인-테스트-fake는-별도-파일이-아니다)). T061·T062에 의존 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/SaveProfileUseCaseTest.kt`
- [x] T065 `SaveProfileUseCase`의 파라미터를 `avatarId: Int`에서 `avatar: ProfileAvatar`로 바꾼다(T064를 통과시킨다). `ValidateNicknameUseCase`는 건드리지 않는다. T160이 저장 방식을 더한다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/SaveProfileUseCase.kt`
- [x] T106 [P] `ProfileAvatar`에 13번째 항목을 마지막에 선언하고 `Default`가 그것을 가리키게 한다. KDoc의 "고정 12종"을 "선택 12종 + 기본 1종"으로 고치고, "'값 없음'이 아니라 고르지 않은 프로필이 갖게 되는 값"이라는 성격을 [`RoomColor.GRAY`](../../../core/domain/src/main/kotlin/team/mino/core/domain/model/RoomColor.kt)와 같이 적는다([data-model.md §1](data-model.md), [R-053](research.md#r-053-기본-아바타의-자리--도메인은-13항목-디자인-시스템-팔레트는-12종-그대로-부분-재검토됨2026-12-30)). `selectable` 목록은 두지 않는다. 마지막에 선언해야 기존 12항목의 `ordinal`이 보존된다. 이 작업으로 `ProfileAvatarMapping`의 전수 `when`이 깨져 T109가 강제된다 `core/domain/src/main/kotlin/team/mino/core/domain/model/ProfileAvatar.kt`
- [x] T119 [P] `ProfileSaveMode`를 만들고 `ProfileAvatar`에 `selectable`을 더한다([data-model.md](data-model.md) §1). 세 스토리의 저장과 아바타 목록이 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/ProfileSaveMode.kt` `core/domain/src/main/kotlin/team/mino/core/domain/model/ProfileAvatar.kt`
- [x] T120 [until:T122] `ValidateNicknameUseCaseTest`를 [repository 계약](contracts/profile-repository-contract.md) 「테스트 계약」의 값으로 다시 쓰고 실패를 확인한다. 자모·숫자·내부 공백은 허용으로, 15자 초과는 거절로 기대값이 뒤집히고 분해형(NFD) 한글이 더해진다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ValidateNicknameUseCaseTest.kt`
- [x] T121 `String.toNormalizedNickname()`을 만든다([data-model.md](data-model.md) §2의 정규화 1·2). 판정, 저장, 화면의 비교가 함께 쓴다 `core/domain/src/main/kotlin/team/mino/core/domain/model/Nickname.kt`
- [x] T122 `ValidateNicknameUseCase`가 정규화한 값의 문자와 길이를 함께 판정하게 한다([data-model.md](data-model.md) §2, FR-002·FR-014). 길이가 이 판정의 몫이 아니라던 KDoc도 고친다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ValidateNicknameUseCase.kt`
- [x] T124 [until:T160] 도메인 테스트의 `ProfileRepository` fake를 새 표면에 맞춘다. 검증 대상은 바꾸지 않는다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/LoginUseCaseTest.kt` `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ConfirmLoginProfileUseCaseTest.kt`
- [x] T125 [until:T160] `SaveProfileUseCaseTest`를 [repository 계약](contracts/profile-repository-contract.md) 「테스트 계약」대로 고치고 실패를 확인한다. `mode`마다 부르는 함수, 정규화한 값, 무효일 때 부르지 않는 것, 예외 전파를 본다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/SaveProfileUseCaseTest.kt`
- [x] T160 `ProfileRepository`의 `saveProfile()`을 `registerProfile()`과 `updateProfile()`로 나누고, `SaveProfileUseCase`가 `mode`에 맞는 함수를 부르게 한다([repository 계약](contracts/profile-repository-contract.md)) `core/domain/src/main/kotlin/team/mino/core/domain/repository/ProfileRepository.kt` `core/domain/src/main/kotlin/team/mino/core/domain/usecase/SaveProfileUseCase.kt`

### 로컬 캐시와 원격 연동 (`:core:data`) — US1의 저장, US2의 프리필과 갱신이 쓴다

원문 스키마·협의 항목·레이어 구성은 [API 계약](contracts/profile-api-contract.md)이 소유한다.

- [x] T012 [until:T013] `ProfileLocalDataSourceImplTest`를 쓰고 실패를 확인한다 — 저장→`observeProfile()` 왕복 · 키가 하나만 있을 때 `null` · 두 키가 한 번에 쓰이는지. T073이 갱신한다 `core/data/src/test/java/team/mino/core/data/datasource/ProfileLocalDataSourceImplTest.kt`
- [x] T013 `ProfileLocalDataSource` 인터페이스와 `ProfileLocalDataSourceImpl`을 구현한다. 기존 공유 `DataStore<Preferences>`(`core/data/src/main/java/team/mino/core/data/storage/DataStoreModule.kt`)를 주입받고 새 인스턴스를 만들지 않는다. 키와 미저장 판정은 [data-model.md §3](data-model.md)을 따른다. T072가 반환 타입·키·`clearProfile()`을 바꾼다 `core/data/src/main/java/team/mino/core/data/datasource/ProfileLocalDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/ProfileLocalDataSourceImpl.kt`
- [x] T014 `ProfileDataSourceModule`을 쓴다([DI 규칙](../../conventions/dependency-injection.md)). 원격 바인딩을 더했던 T074는 폐기됐고 T092가 로컬 바인딩만 남긴다 `core/data/src/main/java/team/mino/core/data/datasource/di/ProfileDataSourceModule.kt`
- [x] T015 [P] [until:T016] `ProfileRepositoryImplTest`를 쓰고 실패를 확인한다 — DataSource를 Fake로 두고 위임이 그대로인지 본다. T075가 다시 쓴다 `core/data/src/test/java/team/mino/core/data/repository/ProfileRepositoryImplTest.kt`
- [x] T016 `ProfileRepositoryImpl`을 구현한다. 이 시점에는 매퍼를 만들지 않는다([repository 계약 §저장 계층](contracts/profile-repository-contract.md)). T076이 원격을 앞에 두고 매퍼를 도입한다 `core/data/src/main/java/team/mino/core/data/repository/ProfileRepositoryImpl.kt`
- [x] T017 `ProfileRepositoryModule`을 쓴다 `core/data/src/main/java/team/mino/core/data/repository/di/ProfileRepositoryModule.kt`
- [x] T066 [P] 원격 DTO 3종을 만든다 — `ProfileRequest`(+`AvatarRequest`) · `ProfileResponse`(+`AvatarResponse`, `avatar`는 nullable) · `ErrorResponse`. `ErrorResponse`는 공용 타입이라 프로필 이름을 갖지 않는다. 봉투는 만들지 않는다 — `dto/response/MinoResponse.kt`가 이미 있고 [ADR 2026-08-27](../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md)이 그것을 지배한다([R-047](research.md#r-047-develop-재대조--420의-대조가-옛-트리를-근거로-했다), [API 계약 §3](contracts/profile-api-contract.md)) `core/data/src/main/java/team/mino/core/data/network/dto/request/ProfileRequest.kt` `core/data/src/main/java/team/mino/core/data/network/dto/response/ProfileResponse.kt` `core/data/src/main/java/team/mino/core/data/network/dto/response/ErrorResponse.kt`
- [x] T073 [until:T072] `ProfileLocalDataSourceImplTest`를 갱신한다 — 기존 3건을 `ProfileEntry`로 옮기고 `clearProfile()` 후 `null` 1건을 더한다. 타입이 바뀌어 red를 컴파일 실패로만 얻으므로 T072와 한 묶음으로 처리한다 `core/data/src/test/java/team/mino/core/data/datasource/ProfileLocalDataSourceImplTest.kt`
- [x] T072 `ProfileEntry` DTO를 만들고 `ProfileLocalDataSource`(+`Impl`)를 바꾼다. `network/dto/`에 두지 않는다 — 서버 계약이 아니라 캐시 표현이며, 로컬 DataSource의 자리는 [`core/data/README.md`](../../../core/data/README.md) §5가 정한다. 반환 타입 `Profile` → `ProfileEntry`, `clearProfile()` 추가, 아바타 키 `profile_avatar_id`(Int) → `profile_avatar`(String, enum 이름). 키 상수는 구현체 안에 남기고([data-model.md §3](data-model.md), [R-042](research.md#r-042-로컬-캐시-datasource는-profileentry-dto를-반환한다)) 마이그레이션은 두지 않는다 `core/data/src/main/java/team/mino/core/data/datasource/ProfileEntry.kt` `core/data/src/main/java/team/mino/core/data/datasource/ProfileLocalDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/ProfileLocalDataSourceImpl.kt`
- [x] T067 [P] [until:T068] `ProfileMapperTest`를 쓰고 실패를 확인한다 — 아바타 색 왕복 12종([API 계약 §2 아바타 값 표](contracts/profile-api-contract.md)의 값을 그대로 쓴다) · `gray` → 기본 아바타(보내지 않는 값이지만 받을 수는 있다) · 모르는 문자열 → 기본 아바타 · `avatar == null` → 기본 아바타. 12종을 하나씩 다 적는다 — 대응이 선언 순서와 어긋나 루프로 돌리면 검증이 자기 자신을 증명한다([R-044](research.md#r-044-아바타-서버-문자열--12종이-방-팔레트-12색에-1대1로-대응한다)). T060·T066에 의존하고, T107이 13종으로 넓힌다 `core/data/src/test/java/team/mino/core/data/repository/mapper/ProfileMapperTest.kt`
- [x] T068 `ProfileMapper`를 구현한다(T067을 통과시킨다). 아바타 색 표를 이 파일 하나가 소유하고, 값은 [API 계약 §2 아바타 값 표](contracts/profile-api-contract.md)가 소유한다(`Person1`→`red` … `Person12`→`violet`). 이 시점에는 서버 `enum` 13개 중 `gray`를 쓰지 않는다(T108이 13행으로 넓힌다). 표를 `ordinal`로 파생하지 않는다 — 대응이 `RoomColor` 선언 순서와 어긋나 조용히 틀린 값이 나간다([R-044](research.md#r-044-아바타-서버-문자열--12종이-방-팔레트-12색에-1대1로-대응한다)). `ProfileEntry` ↔ `Profile` 변환도 여기다(T072와 짝) `core/data/src/main/java/team/mino/core/data/repository/mapper/ProfileMapper.kt`
- [x] T075 [until:T076] `ProfileRepositoryImplTest`를 다시 쓰고 실패를 확인한다 — Fake DataSource 둘로 ① 캐시 비었을 때 등록 호출 ② 캐시 있을 때 수정 호출 ③ 원격 실패 시 캐시 불변(FR-012·SC-006) ④ `refreshProfile()`이 미등록에서 캐시를 비우고 예외를 던지지 않는지 ⑤ `409`의 전파. T072에 의존한다(원격 Fake가 구현하던 인터페이스는 폐기된 T071의 것이고, T093이 바꾼다). T128이 분기 기준을 바꾼다 `core/data/src/test/java/team/mino/core/data/repository/ProfileRepositoryImplTest.kt`
- [x] T076 `ProfileRepositoryImpl`을 다시 구현한다(T075를 통과시킨다). 원격을 앞에 두고 로컬을 캐시로 내린다. 분기는 여기 하나뿐이고([R-038](research.md#r-038-등록수정-분기--서버에-직접-묻고-캐시가-그-답을-들고-있는다-재검토됨2026-12-30)) 변환의 경계도 여기다 — DTO가 밖으로 나가지 않는다. 불변식 4건은 [repository 계약 §저장의 불변식](contracts/profile-repository-contract.md)을 따른다. T130이 분기 기준을 바꾼다 `core/data/src/main/java/team/mino/core/data/repository/ProfileRepositoryImpl.kt`
- [x] T088 [P] [until:T089] `UserApiServiceTest`를 쓰고 실패를 확인한다 — `MockEngine`으로 ① `MinoResponse<T>` 봉투(`{data}`) 해제 ② `401` + `USER_NOT_REGISTERED` → `getMe()`가 `null` · `hasProfile()`이 `false` ③ `401` + `UNAUTHORIZED`의 전파 ④ `409`의 전파 ⑤ `hasProfile()`이 성공 본문 스키마에 의존하지 않는지(`{"data":{"id":1}}`처럼 `ProfileResponse`를 만족하지 않는 본문에도 `true`). ⑤는 T091이 넘겨주는 검증이며 가장 잃기 쉬운 성질이다([R-049](research.md#r-049-develop-통합-재대조--user-태그-엔드포인트의-소유자는-userapiservice-하나다)). 폐기된 T069의 케이스 넷을 이 파일이 흡수한다 `core/data/src/test/java/team/mino/core/data/network/UserApiServiceTest.kt`
- [x] T089 `UserApiService`를 넓힌다(T088을 통과시킨다). 기존 `getMe()`(Unit)를 `hasProfile(): Boolean`으로 바꾸고 본문 미역직렬화를 유지한 뒤, `getMe(): ProfileResponse?`·`register()`·`updateMe()` 셋을 더한다. `401` 판정은 `ErrorResponse` DTO를 쓰는 private 헬퍼 하나로 두고 `hasProfile()`·`getMe()`가 공유한다([API 계약 §3](contracts/profile-api-contract.md), [ADR 2026-08-28](../../adr/2026-08-28-error-body-type-and-no-error-code-leaf.md)). 봉투 해제는 `body<MinoResponse<T>>().data`이고 반환 타입에 `MinoResponse`가 드러나지 않는다 `core/data/src/main/java/team/mino/core/data/network/service/UserApiService.kt`
- [x] T091 [until:T090] `UserRemoteDataSourceImplTest`를 정리한다 — `401` 판정 케이스는 T088로 옮겼으므로 여기 남기지 않고, 네 함수가 서비스로 위임하는지만 남긴다. `{"data":{"id":1}}` 픽스처가 지키던 성질은 버리는 것이 아니라 T088로 옮기는 것이므로, 옮겨졌는지 확인하고 지운다. T088에 의존 `core/data/src/test/java/team/mino/core/data/datasource/UserRemoteDataSourceImplTest.kt`
- [x] T090 `UserRemoteDataSource`(+`Impl`)에 `getMe()`·`register()`·`updateMe()` 셋을 더한다. 기존 `isRegistered()`의 시그니처와 KDoc 계약은 그대로 둔다(splash-screen이 쓴다). `Impl`의 `Json.parseToJsonElement` 수동 파싱과 `USER_NOT_REGISTERED` 상수를 걷어내고 위임만 남긴다 — Ktor 타입이 `network/` 밖으로 나가지 않아야 [`core/data/README.md`](../../../core/data/README.md) §5를 지킨다. 함수 추가와 파싱 제거를 한 작업에서 한다. T089에 의존. T130이 `register()`의 반환을 바꾼다 `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSourceImpl.kt`
- [x] T092 `ProfileDataSourceModule`에서 원격 바인딩을 지우고 로컬 바인딩 하나만 남긴다. 원격은 `UserDataSourceModule`이 이미 갖고 있어 더할 것이 없다(폐기된 T074를 되돌린다). 중복 바인딩을 남기면 Hilt가 컴파일 단계에서 잡는다 `core/data/src/main/java/team/mino/core/data/datasource/di/ProfileDataSourceModule.kt`
- [x] T093 [until:T094] `ProfileRepositoryImplTest`의 원격 Fake를 `UserRemoteDataSource`로 바꾼다. 검증 대상 5건(T075가 정한 것)은 그대로이고, 쓰지 않는 `isRegistered()`는 기본 구현으로 채운다. T090에 의존 `core/data/src/test/java/team/mino/core/data/repository/ProfileRepositoryImplTest.kt`
- [x] T094 `ProfileRepositoryImpl`의 주입 대상을 `UserRemoteDataSource`로 바꾼다(T093을 통과시킨다). 생성자 파라미터 타입 한 줄이고 본문 로직은 손대지 않는다 — 등록/수정 분기와 "원격 성공 → 캐시 갱신" 순서는 T076이 이미 옳게 만들었다 `core/data/src/main/java/team/mino/core/data/repository/ProfileRepositoryImpl.kt`
- [x] T095 폐기된 T069·T070·T071의 산출물을 지운다. T089~T094가 모두 끝난 뒤에 지운다 — 먼저 지우면 컴파일이 서지 않아 중간 상태를 확인할 수 없다. 지운 뒤 `grep -rn "ProfileApiService\|ProfileRemoteDataSource" core/ feature/`가 비어야 한다 `core/data/src/main/java/team/mino/core/data/network/service/ProfileApiService.kt` `core/data/src/main/java/team/mino/core/data/datasource/ProfileRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/ProfileRemoteDataSourceImpl.kt` `core/data/src/test/java/team/mino/core/data/network/ProfileApiServiceTest.kt`
- [x] T107 [until:T108] `ProfileMapperTest`를 13종 왕복으로 갱신하고 실패를 확인한다 — 기존 12종에 기본 아바타 ↔ `gray`를 양방향으로 더한다([API 계약 §2 아바타 값 표](contracts/profile-api-contract.md)). 모르는 문자열·`avatar == null` → 기본 아바타 케이스는 그대로 두되 기대값이 바뀐 것(`Person1` → 13번째 항목)을 반영한다. 13종을 하나씩 다 적는다([R-044](research.md#r-044-아바타-서버-문자열--12종이-방-팔레트-12색에-1대1로-대응한다)). T106에 의존 `core/data/src/test/java/team/mino/core/data/repository/mapper/ProfileMapperTest.kt`
- [x] T108 `ProfileMapper`의 색 표를 13행으로 넓힌다(T107을 통과시킨다). 기본 아바타 → `gray` 한 줄을 더하고, KDoc의 "서버 `enum`의 13번째 값 `gray`는 여기에 없다 … 내보낼 일이 없다"를 걷어낸다([R-053](research.md#r-053-기본-아바타의-자리--도메인은-13항목-디자인-시스템-팔레트는-12종-그대로-부분-재검토됨2026-12-30)). [`RoomMapper`](../../../core/data/src/main/java/team/mino/core/data/repository/mapper/RoomMapper.kt)가 미선택 방을 `gray`로 보내는 것과 같은 규칙이다. 표를 `ordinal`로 파생하지 않는 것은 그대로다. `AVATAR_COLORS`는 `Map`이라 줄을 빠뜨려도 컴파일이 잡지 못하고 `getValue`가 저장 시점에 던지므로 T107이 그 자리를 지킨다 `core/data/src/main/java/team/mino/core/data/repository/mapper/ProfileMapper.kt`
- [x] T127 [until:T130] `UserRemoteDataSourceImplTest`에 `register()`의 `409`는 `null`, `400`과 `401`은 전파를 더하고 실패를 확인한다([API 계약](contracts/profile-api-contract.md) §3) `core/data/src/test/java/team/mino/core/data/datasource/UserRemoteDataSourceImplTest.kt`
- [x] T128 [until:T130] `ProfileRepositoryImplTest`를 고치고 실패를 확인한다. 캐시 유무와 관계없이 함수가 엔드포인트를 정하는지, `409` 뒤에 같은 값으로 수정하고 그 응답을 캐시에 쓰는지, 실패하면 캐시가 그대로인지 본다([repository 계약](contracts/profile-repository-contract.md) 「테스트 계약」) `core/data/src/test/java/team/mino/core/data/repository/ProfileRepositoryImplTest.kt`
- [x] T129 [until:T130] 다른 feature의 테스트가 가진 `ProfileRepository` fake를 새 표면에 맞춘다. 검증 대상은 바꾸지 않는다 `feature/room/src/test/java/team/mino/feature/room/fake/` `feature/mypage/src/test/java/team/mino/feature/mypage/main/vm/MyPageViewModelTest.kt` `feature/login/src/test/java/team/mino/feature/login/main/vm/LoginViewModelTest.kt`
- [x] T130 원격의 `register()`가 `409`를 `null`로 돌려주게 하고, `ProfileRepositoryImpl`에 등록과 수정을 구현한다([repository 계약](contracts/profile-repository-contract.md) 「저장의 불변식」, [R-057·R-058](research.md)). 캐시로 가르던 분기를 지운다(FR-007) `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSourceImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/ProfileRepositoryImpl.kt`

### 디자인 시스템 (`:core:design-system`) — US1의 썸네일·그리드와 화면 상단 바가 쓴다

- [x] T018 아바타 12종 에셋을 밀도별 WebP로 배치한다 — 배경 원과 캐릭터가 래스터로 합성돼 있어 벡터 대상이 아니다([ADR](../../adr/2026-08-01-webp-for-raster-images.md)). 배치 근거는 [아바타 소유 ADR](../../adr/2026-08-25-profile-avatar-assets-in-design-system.md)이다. Figma 노드 2314-95672. T103이 기본 아바타 1종을 더한다 `core/design-system/src/main/res/drawable-mdpi/` `core/design-system/src/main/res/drawable-xhdpi/` `core/design-system/src/main/res/drawable-xxhdpi/`
- [x] T019 `MinoProfileAvatar` enum 12항목과 `token/ProfileAvatarTokens.kt`를 쓴다. enum은 그림과 크기만 안다([data-model.md §4](data-model.md)). Figma 노드 2314-95672 `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/`
- [x] T020 `MinoProfileAvatarImage`와 `MinoProfileAvatarDefaults`를 구현한다. 공개 API는 [design-system 계약 §1](contracts/design-system-contract.md)을 따른다. 선택 상태의 시각 표시는 그리지 않는다([R-028](research.md#r-028-아바타-선택-상태의-시각-표시를-만들지-않는다-재검토됨2026-12-30)) — `selected`는 접근성 시맨틱만 싣는다. 테두리는 에셋에 없어 컴포넌트가 그린다. Figma 노드 2314-95672. T104가 `avatar`를 nullable로 넓힌다. T131이 선택 테두리를 그린다 `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/`
- [x] T021 `ProfileAvatarPreview.kt`를 쓴다([design-system README §6.4](../../../core/design-system/README.md)). T105가 장면을 더한다 `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/ProfileAvatarPreview.kt`
- [x] T022 [P] `MinoTopNavigation`·`MinoTopNavigationDefaults`·`token/TopNavigationTokens.kt`를 구현한다. `Platform=iOS` variant를 구현한다([R-027](research.md#r-027-상단-바는-화면-목업이-쓰는-ios-variant를-따른다)) — 바 44dp·가운데 제목·`Headline2Bold`·`MinoIcons.ChevronLeft`. 상태 표시줄 인셋을 갖지 않고, `backEnabled` 파라미터를 두지 않는다([R-034](research.md#r-034-minotopnavigation에-backenabled-파라미터를-두지-않는다)). 대조 노드는 화면 인스턴스 2314-95704(= DS 16215-20433) `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/`
- [x] T023 `TopNavigationPreview.kt`를 쓴다 `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/TopNavigationPreview.kt`
- [x] T056 `MinoIcons.ChevronLeft`를 더하고 `MinoIconsPreview.kt` 카탈로그에 등록한다. 절차는 [design-system README §5.2](../../../core/design-system/README.md)를 따른다. T057이 쓴다. Figma 노드 2314-95704의 Back 서브트리 `core/design-system/src/main/java/team/mino/core/designsystem/foundation/icons/icons/ChevronLeft.kt` `core/design-system/src/main/java/team/mino/core/designsystem/foundation/icons/MinoIconsPreview.kt`
- [x] T057 `MinoTopNavigation`을 `Platform=iOS` variant로 전환한다 — 바 56→44dp, 제목 좌측→가운데, `Heading2Bold`→`Headline2Bold`, `ArrowLeft`→`ChevronLeft`, `ContentSpacing` 토큰 제거, `backEnabled`·`DisabledBackIconColor` 제거([R-027](research.md#r-027-상단-바는-화면-목업이-쓰는-ios-variant를-따른다)·[R-034](research.md#r-034-minotopnavigation에-backenabled-파라미터를-두지-않는다)). T056에 의존 `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/`
- [x] T103 [P] 기본 아바타 에셋을 밀도별 WebP로 배치한다 — 기존 12종과 같은 형식이다([ADR](../../adr/2026-08-01-webp-for-raster-images.md)). 원본은 010-1의 상단 썸네일 노드 2314-95665이다. 내려받을 때 목록 첫 항목(2314-95674)과 다른 그림인지 눈으로 확인하고, 배경 원의 hex를 디자인 시스템 회색 토큰과 대조해 기록해 둔다(T117이 그 기록으로 `gray` 대응 근거를 닫는다) `core/design-system/src/main/res/drawable-mdpi/` `core/design-system/src/main/res/drawable-xhdpi/` `core/design-system/src/main/res/drawable-xxhdpi/`
- [x] T104 `MinoProfileAvatarImage`의 `avatar` 파라미터를 `MinoProfileAvatar?`로 바꾸고 `null`이면 기본 아바타 그림을 그린다. 공개 표면은 [design-system 계약 §1](contracts/design-system-contract.md)을 따른다. `MinoProfileAvatar` 열거·`MinoProfileAvatarSize`·`MinoProfileAvatarDefaults`·`token/`은 고치지 않는다 — 기본 아바타를 열거 항목으로 만들지 않는 것이 이 설계의 핵심이다([R-053](research.md#r-053-기본-아바타의-자리--도메인은-13항목-디자인-시스템-팔레트는-12종-그대로-부분-재검토됨2026-12-30)). 규칙은 [`RoomThumbnailFallback`](../../../core/common/ui/src/main/java/team/mino/core/common/ui/component/RoomThumbnailFallback.kt)의 `null -> room_thumbnail_gray`와 같다. 테두리·지름·선택 시맨틱은 그대로다. T103에 의존 `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/MinoProfileAvatarImage.kt`
- [x] T105 `ProfileAvatarPreview.kt`에 `avatar = null` 장면을 더한다 — 그리드 자리와 썸네일 자리 각각 한 장씩 두어 기본 그림이 12종과 다른지 카탈로그에서 바로 보이게 한다([design-system README §6.4](../../../core/design-system/README.md)). T104에 의존 `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/ProfileAvatarPreview.kt`
- [x] T131 [P] `MinoProfileAvatarImage`가 `selected`일 때 테두리를 그리게 하고 프리뷰에 선택 장면을 더한다([디자인 시스템 계약](contracts/design-system-contract.md) §1, FR-003). 값은 Figma에서 실측한다 [프로필 수정](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-495116) `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/MinoProfileAvatarImage.kt` `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/token/ProfileAvatarTokens.kt` `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/ProfileAvatarPreview.kt`
- [x] T132 [P] `MinoButton`에 `loading`을 더하고 프리뷰에 진행 중 장면을 더한다([디자인 시스템 계약](contracts/design-system-contract.md) §3). US1의 저장이 쓴다. `Loading`을 지원하지 않는다던 KDoc도 고친다 `core/design-system/src/main/java/team/mino/core/designsystem/component/button/MinoButton.kt` `core/design-system/src/main/java/team/mino/core/designsystem/component/button/token/ButtonTokens.kt` `core/design-system/src/main/java/team/mino/core/designsystem/component/button/ButtonPreview.kt`
- [x] T133 `ActionAreaAction`에 `loading`을 더해 `MinoButton`에 넘긴다([디자인 시스템 계약](contracts/design-system-contract.md) §3) `core/design-system/src/main/java/team/mino/core/designsystem/component/actionarea/MinoActionArea.kt` `core/design-system/src/main/java/team/mino/core/designsystem/component/actionarea/ActionAreaPreview.kt`

### 전환 계약 (`:core:navigation`) — US1의 결과 반환과 진입점 해석이 쓴다

- [x] T024 [P] `ProfileLauncher` 인터페이스와 진입점 값 상수 2개(`PROFILE_ENTRY_POINT_ONBOARDING`·`PROFILE_ENTRY_POINT_EDIT`)를 만든다. 값이 계약 파일에 오는 이유는 [R-033](research.md#r-033-진입점-값-상수는-extratagkt가-아니라-전환-계약-파일이-갖는다)에 있다 `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ProfileLauncher.kt`
- [x] T025 [P] `ExtraTag.kt`에 키 `EXTRA_PROFILE_ENTRY_POINT`만 더한다. 이 파일은 키 전용이라 값 상수는 T024가 갖는다 `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt`

### feature 골격 (`:feature:profile`) — 세 스토리가 공유하는 화면 자체

- [x] T026 [P] `ProfileEntryPoint`를 쓴다. Intent extra 문자열 ↔ enum 해석을 갖고, 알 수 없는 값은 `MyPage`로 읽는다([data-model.md §5](data-model.md)) `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileEntryPoint.kt`
- [x] T027 [P] enum ↔ `avatarId` 매핑을 쓴다. 선언 순서를 1부터 매기는 임시 매핑이라는 사실을 이 파일에 주석으로 남긴다([R-018](research.md#r-018-아바타-식별자--서버-계약을-따라-int-재검토됨2026-08-28)). T077이 통째로 대체한다 `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileAvatarId.kt`
- [x] T077 `ProfileAvatarId.kt`를 `ProfileAvatarMapping.kt`로 다시 쓴다. `Int` 매핑을 걷어내고 `ProfileAvatar` ↔ `MinoProfileAvatar`를 전수 `when`으로 잇는다 — `ordinal`은 목록이 어긋나도 컴파일이 통과한다([data-model.md §4](data-model.md)). `DefaultProfileAvatar`는 유지하되 값은 `ProfileAvatar.Default`에서 가져온다. 임시 `Int` 매핑은 근거였던 서버 스키마가 실재하지 않아 폐기됐다([R-037](research.md#r-037-아바타-식별자--도메인-profileavatar-enum-서버-표현은-avatarcolor-문자열)). T060에 의존하고, T109가 `image`를 nullable로 바꾼다 `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileAvatarId.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileAvatarMapping.kt`
- [x] T028 [P] `ProfileDestinations.kt`를 쓴다. `internal data class ProfileMain(val entryPoint: String) : Route`이고 `typeMap`은 없다([screen 계약 §Route](contracts/profile-screen-contract.md)) `feature/profile/src/main/java/team/mino/feature/profile/ProfileDestinations.kt`
- [x] T029 `ProfileUiState`·`ProfileIntent`·`ProfileSideEffect`를 선언한다. 필드는 [data-model.md §5](data-model.md), 인텐트·사이드이펙트 축은 [screen 계약](contracts/profile-screen-contract.md)을 따른다. T110이 파생 `displayedAvatar`를 지운다(필드는 그대로) `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileUiState.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileIntent.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileSideEffect.kt`
- [x] T030 `ProfileViewModel` 골격을 쓴다. MVI 컨테이너 배선과 `savedStateHandle.toRoute<ProfileMain>()`로 진입점 복원까지만 하고, 인텐트 처리는 US1~US3이 얹는다. T135가 진입 경로를 읽는 방법을 바꾼다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T031 `ProfileAvatarGrid`를 쓴다. 4열 × 3행 고정 `Column`+`Row`이고 `LazyVerticalGrid`를 쓰지 않는다([R-026](research.md#r-026-아바타-그리드의-배치--화면이-소유하고-lazyverticalgrid를-쓰지-않는다)). Figma 노드 2314-95672 `feature/profile/src/main/java/team/mino/feature/profile/main/component/ProfileAvatarGrid.kt`
- [x] T032 `ProfileScreen`을 쓴다. stateless이며 [screen 계약 §화면 구성](contracts/profile-screen-contract.md)의 6자리를 배치한다. 상단 바와 액션 영역은 고정이고 본문만 스크롤한다([R-032](research.md#r-032-화면은-상단-바와-액션-영역을-고정하고-본문만-스크롤한다)). 자체 `Scaffold`를 열지 않는다 [010-1 프로필 설정_기본](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95662&m=dev) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt`
- [x] T033 `ProfileRoute`를 쓴다. 상태 수집과 인텐트 전달까지만 하고, 실패 통로는 T042가 얹는다 `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileRoute.kt`
- [x] T034 `ProfileShell.kt`와 `ProfileNavHost.kt`를 쓴다. `MinoScaffold` + `rememberNavController` + `TrackScreenViews`, `screen<ProfileMain>` 등록([R-011](research.md#r-011-화면-그래프--화면이-하나여도-profilenavhost를-유지한다), UX-006) `feature/profile/src/main/java/team/mino/feature/profile/ProfileShell.kt` `feature/profile/src/main/java/team/mino/feature/profile/ProfileNavHost.kt`
- [x] T035 `ProfileActivity.kt`와 매니페스트를 쓴다. extra를 읽어 시작 라우트에 싣고 셸을 호스팅한다. Activity는 `exported="false"`이다. 결과 반환은 T043이 얹는다 `feature/profile/src/main/java/team/mino/feature/profile/ProfileActivity.kt` `feature/profile/src/main/AndroidManifest.xml`
- [x] T036 `ProfileLauncherImpl`과 `ProfileNavigationModule`을 쓴다([launcher 계약 §구현](contracts/profile-launcher-contract.md)) `feature/profile/src/main/java/team/mino/feature/profile/di/ProfileLauncherImpl.kt` `feature/profile/src/main/java/team/mino/feature/profile/di/ProfileNavigationModule.kt`
- [x] T134 [until:T136] `FakeProfileRepository`를 새 표면에 맞추고, `ProfileViewModelTest`가 `SavedStateHandle`의 `entryPoint`로 두 경로를 나눠 만들게 한다([화면 계약](contracts/profile-screen-contract.md) §7). 온보딩은 등록, 마이페이지는 수정을 부르는 케이스를 더하고 아바타를 도메인 값으로 옮긴다 `feature/profile/src/test/java/team/mino/feature/profile/fake/FakeProfileRepository.kt` `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T135 `ProfileViewModel`이 진입 경로를 프로퍼티 이름으로 읽고([R-065](research.md)), `ProfileEntryPoint`가 아는 `ProfileSaveMode`로 저장하게 한다 `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileEntryPoint.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T136 화면의 아바타를 `MinoProfileAvatar?`에서 도메인 `ProfileAvatar`로 바꾼다([R-061](research.md), [data-model.md](data-model.md) §4·§5, FR-003·UX-005). 목록은 `ProfileAvatar.selectable`을 돌고, 그림에서 도메인으로 가는 대응은 지운다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileUiState.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileIntent.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileAvatarMapping.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/component/ProfileAvatarGrid.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreenPreview.kt`

---

## 3단계: US1 - 온보딩에서 프로필을 처음 만든다

**목표**: 프로필이 없는 사용자가 닉네임과 아바타를 정해 저장하고, 온보딩이 다음 단계로 넘어갈 근거(`RESULT_OK`)를 받는다. 뒤로가기 버튼은 없고 시스템 뒤로가기는 앱을 백그라운드로 보낸다.

**독립 검증**: `ProfileViewModelTest`의 온보딩 케이스와 [quickstart.md](quickstart.md) §4의 1·2·3·5·6번을 통과한다.

- [x] T037 [US1] [until:T040] feature 테스트용 `FakeProfileRepository`를 쓴다. `observeProfile()`에 값을 미리 채우고 `saveProfile()`이 예외를 던지게 할 수 있어야 한다. T078이 `refreshProfile()`을 더한다 `feature/profile/src/test/java/team/mino/feature/profile/fake/FakeProfileRepository.kt`
- [x] T078 [US1] [until:T046] feature 테스트용 `FakeProfileRepository`에 `refreshProfile()`을 구현한다. 갱신 호출 횟수 관측과 예외 주입을 지원한다(T079가 쓴다). T062에 의존 `feature/profile/src/test/java/team/mino/feature/profile/fake/FakeProfileRepository.kt`
- [x] T038 [US1] [until:T040] `ProfileViewModelTest`를 쓰고 실패를 확인한다 — 닉네임 입력 → 저장 활성 · 아바타 단일 선택 · 저장 성공 시 `SaveCompleted` · 저장 중 두 번째 `SaveClicked` 무시(UX-003, EC-004) · 저장 실패 시 입력값 보존(FR-012, SC-006). T079가 새 타입으로 옮긴다 `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T039 [US1] `ProfileViewModel`에 `NicknameChanged`·`AvatarSelected` 처리를 구현한다. 판정은 `ValidateNicknameUseCase`가 하고(FR-002, UX-002) 아바타는 항상 단일 선택으로 교체한다(FR-003, TS-004) `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T040 [US1] `ProfileViewModel`에 `SaveClicked` 처리를 구현한다. `isSaving` 가드 → `launchSafely` + `runCatchingDomain`으로 `SaveProfileUseCase(nickname, selectedAvatar ?: 기본 아바타의 id)` 호출 → 성공 시 `SaveCompleted`, 실패 시 `emitDomainError`, 어느 쪽이든 `isSaving=false`([에러 처리 규약](../../conventions/error_handling.md) §4, EC-002). T080이 넘기는 아바타 타입을 바꾼다. T138이 저장 중의 처리를 바꾼다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T041 [US1] `ProfileScreen`에 썸네일·그리드 선택 반영과 `저장` 활성 조건을 배선한다. 파생 값 계산은 [data-model.md §5](data-model.md)를 따르고, 비활성 버튼은 인텐트를 만들지 않는다(UX-004, EC-011) [010-2 프로필 설정_입력 완료](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95709&m=dev) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt`
- [x] T042 [US1] `ProfileRoute`에 실패 통로를 배선한다. `CollectDomainError`로 받아 `LocalSnackbarHostState`에 띄우고, 리프 → 문구 매핑을 이 파일의 `messageResOf`에 둔다. 문구는 문자열 리소스다([feature-module.md](../../architecture/feature-module.md) 4장 스켈레톤, 에러 처리 규약 §8). T141이 문구를 바꾼다 `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileRoute.kt` `feature/profile/src/main/res/values/strings.xml`
- [x] T043 [US1] `ProfileActivity`에 결과 반환을 배선한다. `SaveCompleted`를 받아 `setResult(RESULT_OK)` 후 `finish()`한다([launcher 계약 §결과](contracts/profile-launcher-contract.md), FR-008의 이동 부분) `feature/profile/src/main/java/team/mino/feature/profile/ProfileActivity.kt`
- [x] T137 [US1] [until:T138] `ProfileViewModelTest`의 저장 케이스를 고치고 실패를 확인한다. 1초 전과 뒤의 진행 표시(UX-003), 저장 중 `저장`·`지우기` 무시(EC-004), 성공한 뒤에도 유지되는 `isSaving`, 실패한 뒤의 입력과 재시도(TS-006), 활성 조건(TS-001·TS-002), 기본 아바타 저장(TS-023)을 본다 `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T138 [US1] 저장의 처리를 [화면 계약](contracts/profile-screen-contract.md) §4의 1~4로 바꾼다. `isSaveProgressVisible`을 더하고, 저장 중에는 `SaveClicked`와 `ClearClicked`를 무시한다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileUiState.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T139 [US1] [until:T140] `ProfileViewModelTest`에 뒤로가기 케이스를 더하고 실패를 확인한다. 온보딩은 저장 중에도 `MoveToBackground`(TS-028), 마이페이지에서 고치지 않았으면 `Close`(TS-009)다 `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T140 [US1] 뒤로가기를 `BackClicked` 하나로 받아 `MoveToBackground`나 `Close`로 내보내고 Activity가 실행하게 한다([화면 계약](contracts/profile-screen-contract.md) §2·§3, FR-020). 화면의 버튼과 시스템 뒤로가기가 같은 인텐트를 보내고, 온보딩의 뒤로가기를 삼키던 빈 `BackHandler`는 없앤다. 마이페이지의 확인창은 T146이 더한다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileIntent.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileSideEffect.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileRoute.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt` `feature/profile/src/main/java/team/mino/feature/profile/ProfileNavHost.kt` `feature/profile/src/main/java/team/mino/feature/profile/ProfileShell.kt` `feature/profile/src/main/java/team/mino/feature/profile/ProfileActivity.kt`
- [x] T141 [US1] 저장 실패의 안내를 UX-008의 문구 하나로 합치고 `Auth`는 안내하지 않는다([화면 계약](contracts/profile-screen-contract.md) §4, [R-066](research.md)). 쓰지 않게 된 문자열은 지운다 `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileRoute.kt` `feature/profile/src/main/res/values/strings.xml`
- [x] T142 [US1] `저장` 버튼에 진행 표시를 잇고 아바타 목록의 제목을 바꾼다([화면 계약](contracts/profile-screen-contract.md) §6, FR-001) [프로필 설정 - 비회원](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-292564) [프로필 설정 - 입력 완료](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-294890) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt` `feature/profile/src/main/res/values/strings.xml`

---

## 4단계: US2 - 마이페이지에서 프로필을 수정한다

**목표**: 프로필이 있는 사용자가 저장된 값에서 시작해 고치고, 바꾼 내용이 있을 때만 저장하며, 버리고 나갈 때는 확인을 받는다. 저장하면 마이페이지가 완료를 알린다.

**독립 검증**: `ProfileViewModelTest`의 마이페이지 케이스, `MyPageViewModelTest`, [quickstart.md](quickstart.md) §4의 9·10번을 통과한다.

- [x] T045 [US2] [until:T046] `ProfileViewModelTest`에 프리필 케이스를 더한다. `observeProfile()`의 첫 값이 `nickname`·`selectedAvatar`를 채우고 `isNicknameValid=true`·`isNicknameTouched=false`가 되는지 본다(FR-006, TS-008) `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T046 [US2] `ProfileViewModel`에 `observeProfile()` 구독 프리필을 구현한다. 화면이 따로 조회를 걸지 않는다([screen 계약 §Intent](contracts/profile-screen-contract.md)). 목록 밖 `avatarId`는 기본 아바타로 대체한다([data-model.md §4](data-model.md)). T081이 진입 시 갱신을 더한다. T144가 채우는 방식을 바꾼다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T143 [US2] [until:T144] `ProfileViewModelTest`의 채우기 케이스를 [화면 계약](contracts/profile-screen-contract.md) §5의 1~4로 바꾸고 비교 케이스를 더한 뒤 실패를 확인한다. TS-008, TS-031, EC-007, 고친 뒤 도착한 새 값, 첫 값이 `null`일 때의 한 번뿐인 갱신, 온보딩이 캐시를 읽지 않는 것을 본다 `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T144 [US2] 저장된 값을 구독해 채우고 비교 기준으로 삼는다([화면 계약](contracts/profile-screen-contract.md) §5, [data-model.md](data-model.md) §4의 `savedProfile`·`isUnedited`·`hasChanges`·`isSaveEnabled`, FR-004·FR-006). 한 번만 읽던 `prefill()`, 갱신 뒤 다시 채우던 `prefillIfAllowed()`, `needsRefresh`를 지운다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileUiState.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileEntryPoint.kt`
- [x] T163 [US2] 지워진 `needsRefresh`와 캐시로 가르던 저장을 근거로 적은 KDoc을 고친다. 동작은 바꾸지 않는다([R-057](research.md)) `core/data/src/main/java/team/mino/core/data/repository/ProfileRegistrationRepositoryImpl.kt`
- [x] T145 [US2] [until:T146] `ProfileViewModelTest`에 취소 확인 케이스를 더하고 실패를 확인한다. TS-030, EC-017, 저장 중의 뒤로가기 무시(EC-020)를 본다 `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T146 [US2] 바꾼 내용이 있을 때 확인창을 여는 `BackClicked`와 `LeaveConfirmed`·`LeaveDismissed`를 구현한다([화면 계약](contracts/profile-screen-contract.md) §2, FR-013). 마이페이지에서 저장 중이면 무시한다(UX-003) `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileIntent.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileUiState.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T147 [US2] `ProfileScreen`에 취소 확인창을 더한다([화면 계약](contracts/profile-screen-contract.md) §6, UX-010) [프로필 수정 - 취소 확인창](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-495934) `feature/profile/src/main/java/team/mino/feature/profile/main/component/ProfileLeaveDialog.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt` `feature/profile/src/main/res/values/strings.xml`
- [x] T148 [US2] [until:T161] `MyPageViewModelTest`에 저장했다는 결과를 받으면 완료 안내를 한 번 내보내는 케이스를 더하고 실패를 확인한다(UX-009) `feature/mypage/src/test/java/team/mino/feature/mypage/main/vm/MyPageViewModelTest.kt`
- [x] T161 [US2] `MyPageRoute`가 `ProfileLauncher`로 프로필을 직접 열고, `RESULT_OK`를 인텐트로 받아 완료 스낵바를 한 번 띄우게 한다([launcher 계약](contracts/profile-launcher-contract.md) 「결과」, [R-064](research.md), FR-009·UX-009) [마이페이지 - 프로필 저장 완료](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-496331) `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageIntent.kt` `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageSideEffect.kt` `feature/mypage/src/main/java/team/mino/feature/mypage/main/vm/MyPageViewModel.kt` `feature/mypage/src/main/java/team/mino/feature/mypage/main/screen/MyPageRoute.kt` `feature/mypage/src/main/java/team/mino/feature/mypage/MyPageNavigation.kt` `feature/mypage/src/main/res/values/strings.xml`
- [x] T162 [US2] 셸에서 마이페이지로 내려오던 `onNavigateToProfileEdit` 콜백을 끝까지 지운다([R-064](research.md)) `feature/mypage/src/main/java/team/mino/feature/mypage/MyPageNavigation.kt` `feature/main/src/main/java/team/mino/feature/main/MainNavHost.kt` `feature/main/src/main/java/team/mino/feature/main/MainShell.kt` `feature/main/src/main/java/team/mino/feature/main/MainActivity.kt`

---

## 5단계: US3 - 닉네임 입력 오류를 고치고 입력을 초기화한다

**목표**: 규칙에 맞지 않는 닉네임을 칸에서 바로 알려 주고, 15자를 넘는 입력도 자르지 않고 오류로 보이며, `지우기`로 입력을 한 번에 되돌린다.

**독립 검증**: T120의 도메인 테스트와 T151의 화면 테스트를 통과하고, 오류 프리뷰가 Figma와 같다.

- [x] T048 [US3] [until:T049] `ProfileViewModelTest`에 오류 표시·지우기 케이스를 더한다 — 진입 직후 오류 미표시(TS-001) · 무효 입력 후 오류(TS-012·TS-013) · 해소(TS-014) · `지우기` 후 초기 상태 복귀(TS-015) `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T049 [US3] `ProfileViewModel`에 `ClearClicked` 처리와 `isNicknameTouched` 전이를 구현한다(FR-005, TS-015) `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T111 [P] [US3] 닉네임 오류 문구 `한글·영문 2글자 이상을 입력해주세요.` 한 줄을 문자열 리소스에 더한다. 기존 `profile_nickname_helper`(`최대 15자까지 입력할 수 있어요.`)는 그대로 둔다. 두 문구의 역할은 [data-model.md §7](data-model.md)이 소유한다. T153이 문구를 바꾼다 `feature/profile/src/main/res/values/strings.xml`
- [x] T050 [US3] `ProfileScreen`에 닉네임 오류 표시를 배선한다. `MinoTextField`의 `status`·`helperText`로만 표시하고 팝업·토스트를 쓰지 않는다(FR-011, UX-001). T112가 `helperText`를 오류 사유로 가른다 [010-3 프로필 설정_입력 오류](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95754&m=dev) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt`
- [x] T151 [US3] [until:T152] `ProfileViewModelTest`의 오류와 지우기 케이스를 고치고 실패를 확인한다. 15자에서 자르는 케이스 3건은 지운다. 15자를 넘긴 값이 잘리지 않고 오류가 되는 것(TS-017·TS-020), 직접 모두 지운 칸의 오류(EC-010), 지우기의 활성 조건과 결과(TS-015·TS-016·EC-012), 고치면 풀리는 오류(TS-012·TS-014)를 본다 `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T152 [US3] 15자 절단과 `NICKNAME_MAX_LENGTH`를 지워 닉네임을 그대로 담고(FR-014), `isClearEnabled`를 [data-model.md](data-model.md) §4의 식으로 바꾼다(FR-005) `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileUiState.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T153 [US3] 닉네임 칸 안의 안내와 오류 문구를 UX-001로 바꾼다 [프로필 설정 - 닉네임 입력 오류](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-295238) `feature/profile/src/main/res/values/strings.xml`

---

## 6단계: US4 - 온보딩 중인 비회원이 로그인한다

**목표**: 온보딩의 비회원이 입력을 잃지 않고 공용 로그인 시트로 로그인한다. 시트의 동작과 프로필 확인은 `login`이 맡는다.

**독립 검증**: 노출과 신호는 T154가, 시트를 여닫는 흐름은 [quickstart.md](quickstart.md) §4의 4·7·8번이 확인한다.

- [x] T154 [US4] [until:T155] `ProfileViewModelTest`에 로그인 케이스를 더하고 실패를 확인한다. `LoginClicked`가 `OpenLogin`을 내보내는 것, 저장 중의 무시(EC-004), 버튼의 노출(FR-016, TS-032·TS-033), 회원이 된 뒤 남는 입력(TS-036)을 본다 `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T155 [US4] 로그인 버튼을 콜백 대신 `LoginClicked`와 `OpenLogin`으로 잇는다([화면 계약](contracts/profile-screen-contract.md) §2·§3, FR-017). 로그인 결과를 화면의 결과로 옮기는 부분(FR-018)은 [launcher 계약](contracts/profile-launcher-contract.md) 「결과」와 같은지만 확인한다 [프로필 설정 - 비회원](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-292564) [프로필 설정 - 회원](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=6909-293775) `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileIntent.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileSideEffect.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileRoute.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt` `feature/profile/src/main/java/team/mino/feature/profile/ProfileNavHost.kt` `feature/profile/src/main/java/team/mino/feature/profile/ProfileShell.kt` `feature/profile/src/main/java/team/mino/feature/profile/ProfileActivity.kt`

---

## 마무리

**목적**: 여러 스토리에 걸친 작업. 원격 연동과 기본 아바타의 feature 배선은 세 스토리가 만든 ViewModel·화면·테스트를 함께 고치므로 여기서 닫는다. 이어서 프리뷰, 디자인 대조, 문서, quickstart의 기기 확인, 품질 게이트를 둔다.

### 원격 연동의 feature 배선 — US1의 저장과 US2의 프리필

- [x] T080 `ProfileViewModel`의 `SaveClicked` 처리에서 넘기는 아바타 타입을 바꾼다. `selectedAvatar ?: 기본 아바타`를 `ProfileAvatar`로 옮겨 넘기고, `isSaving` 가드·`launchSafely`·`runCatchingDomain` 배선은 그대로 둔다(미리 뚫어 둔 실패 통로가 이제 실제로 발화한다). T114가 기본값의 출처를 도메인으로 옮긴다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`

### 기본 아바타의 feature 배선 — US1의 썸네일·저장, US2의 프리필, US3의 안내 문구

T109 → T110 → T113 → {T112, T114}는 도중에 빌드가 서지 않으므로 한 사람이 이어서 처리한다.

- [x] T109 `ProfileAvatarMapping`의 `image` 반환 타입을 `MinoProfileAvatar?`로 바꾸고 기본 아바타만 `null`로 보낸다. 전수 `when`을 13항목으로 채우고 반대 방향(`profileAvatar`)은 12항목 그대로 둔다. `DefaultProfileAvatar` 상수를 지워 기본값의 단일 출처를 `ProfileAvatar.Default` 하나로 모은다(헌법 원칙 I, [data-model.md §4](data-model.md)). T104·T106에 의존. T136이 반대 방향의 대응을 지운다 `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileAvatarMapping.kt`
- [x] T110 `ProfileUiState`에서 파생 프로퍼티 `displayedAvatar`를 지운다. 썸네일 값을 화면이 계산하지 않고 컴포넌트가 `null`을 직접 다룬다([data-model.md §5](data-model.md)). 필드는 하나도 바꾸지 않는다 — `selectedAvatar`의 `null`이 "고르지 않음"이라는 뜻도 그대로다. T109에 의존 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileUiState.kt`
- [x] T113 [until:T114] `ProfileViewModelTest`에 기본 아바타 케이스 2건을 더하고 실패를 확인한다 — ① 아바타를 고르지 않고 저장하면 `ProfileAvatar.Default`가 넘어가고, 그 값이 선택 12종 어느 것도 아니다(TS-023) ② 기본 아바타로 저장된 프로필을 프리필하면 `selectedAvatar`가 `null`이 되고 `isClearEnabled`가 거짓이다([R-053](research.md#r-053-기본-아바타의-자리--도메인은-13항목-디자인-시스템-팔레트는-12종-그대로-부분-재검토됨2026-12-30)). ①은 `ProfileAvatar.Default`와만 비교하면 red를 얻지 못하므로 "12종에 속하지 않는다"를 함께 단언한다. T109에 의존 `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T112 `ProfileScreen`에 썸네일 nullable 전달과 안내 문구 분기를 배선한다 — ① `MinoProfileAvatarImage(avatar = state.selectedAvatar, ...)`로 그대로 넘겨 화면이 기본값을 고르지 않는다(FR-015) ② `helperText`를 `state.isNicknameErrorVisible`로 갈아 끼운다 — 참이면 오류 문구, 거짓이면 기존 helper다(FR-011, [R-054](research.md#r-054-닉네임-안내-문구--평상시와-오류를-다른-문구로-가른다-재검토됨2026-12-30)). `status` 배선과 `required = true`는 손대지 않고 새 상태 필드를 만들지 않는다. T110·T111에 의존 [010-1 프로필 설정_기본](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95662&m=dev) [010-3 프로필 설정_입력 오류](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95754&m=dev) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt`
- [x] T114 `ProfileViewModel.save()`가 넘기는 아바타를 `current.selectedAvatar?.profileAvatar ?: ProfileAvatar.Default`로 바꾼다(T113을 통과시킨다). 기본값을 이 파일에 복제하지 않는다(헌법 원칙 I). `isSaving` 가드·`launchSafely`·`runCatchingDomain` 배선과 `prefill()`은 손대지 않는다. T100과 같은 파일이라 순차 처리한다. T136이 상태의 타입을 바꾼다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`

### 프리뷰와 디자인 대조

- [x] T052 [P] `ProfileScreenPreview.kt`를 쓴다. [quickstart.md §3](quickstart.md)의 4가지 상태와 진입점별 뒤로가기 2장을 `@UiModePreviews`로 둔다. T115가 갱신한다 `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreenPreview.kt`
- [x] T115 `ProfileScreenPreview.kt`를 갱신한다. [quickstart.md §3](quickstart.md)의 두 확인이 프리뷰만으로 드러나야 한다 — 진입 직후 장면의 썸네일이 그리드 12칸과 다른 그림인지(TS-022), 평상시와 오류 장면의 안내 문구가 서로 다른지(TS-025). 기존 4장에서 확인되면 장면 수를 늘리지 않는다. T112에 의존 `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreenPreview.kt`
- [x] T053 Figma 대조를 수행한다. 대상은 신설한 `MinoProfileAvatarImage`·`MinoTopNavigation`과 화면 배치이고, 절차와 토큰/실측 판정 기준은 [figma-design-fidelity.md](../../conventions/figma-design-fidelity.md)를 따른다. T086이 아바타 색 대응 한 칸을, T117이 기본 아바타 에셋과 안내 문구 자리를 더한다 [010-1 프로필 설정_기본](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95662&m=dev) [010-2 프로필 설정_입력 완료](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95709&m=dev) [010-3 프로필 설정_입력 오류](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95754&m=dev) `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/` `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/`
- [x] T086 [P] `Person10` ↔ `brown` 대응을 디자인에 확인한다. 확정되면 [API 계약 §2](contracts/profile-api-contract.md)의 디자인 확인 항목을 닫고, 다른 색이면 `ProfileMapper`(T068)의 표 한 줄만 고친다. 나머지 11종은 배경 원 색이 디자인 시스템 토큰과 hex 단위로 일치해 확인이 필요 없다 — `Person10`만 대응 토큰이 없어 남은 색으로 소거 배정했다([R-044](research.md#r-044-아바타-서버-문자열--12종이-방-팔레트-12색에-1대1로-대응한다)) `docs/specs/profile/contracts/profile-api-contract.md` `core/data/src/main/java/team/mino/core/data/repository/mapper/ProfileMapper.kt`
- [x] T117 [P] [quickstart.md §6](quickstart.md)의 디자인 대조 2건을 수행한다 — ① 기본 아바타 에셋: 목록 첫 항목과 다른 그림인지, T103이 기록한 배경 hex가 디자인 시스템 회색 토큰과 맞는지 본다. 맞으면 [quickstart.md §5](quickstart.md)의 "기본 아바타 ↔ `gray` 대응이 옳은지" 항목을 닫는다 ② 안내 문구 자리: 평상시·오류 두 상태에서 위치·크기·색이 원본(2314-95662 · 2314-95761)과 같은지 본다. 오류 문구의 글자가 원본과 다른 것은 위반이 아니라 spec이 확정한 의도다([R-054](research.md#r-054-닉네임-안내-문구--평상시와-오류를-다른-문구로-가른다-재검토됨2026-12-30)). 절차는 [figma-design-fidelity.md](../../conventions/figma-design-fidelity.md)를 따른다. T103·T112에 의존 `docs/specs/profile/quickstart.md` `core/design-system/src/main/res/` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt`

### 문서

- [x] T058 `:feature:profile`을 모듈 목록 SSOT의 §모듈 구성에 등록한다. [헌법](../../constitution.md) §기술 표준이 이 문서를 모듈 목록의 단일 출처로 지정한다. 신규 모듈을 만드는 작업에는 항상 이 등록이 딸린다 `docs/architecture/modularization.md`
- [x] T059 아바타 12종 소유 결정을 ADR로 승격하고 [ADR README](../../adr/README.md) 인덱스에 올린다. 헌법 Governance의 "기록 없는 예외는 없다"를 충족한다([R-035](research.md#r-035-아바타-12종의-소유-결정을-adr로-승격했다)) `docs/adr/2026-08-25-profile-avatar-assets-in-design-system.md` `docs/adr/README.md`
- [x] T098 [P] `ApiService`의 소유 단위를 ADR로 승격하고 [ADR README](../../adr/README.md) 인덱스에 올린다. `ApiService`를 feature가 아니라 OpenAPI 태그 단위로 두고 태그당 소유자를 하나로 한다는 규칙은 서버를 소비하는 모든 feature를 구속한다([R-049](research.md#r-049-develop-통합-재대조--user-태그-엔드포인트의-소유자는-userapiservice-하나다)). 같은 작업에서 [에러 본문 ADR](../../adr/2026-08-28-error-body-type-and-no-error-code-leaf.md)의 "소비 지점은 `ProfileApiService.getMe()` 하나"라는 거짓이 된 서술도 바로잡았다(결정은 유지, `Accepted` 그대로) `docs/adr/2026-08-28-api-service-owned-per-server-tag.md` `docs/adr/2026-08-28-error-body-type-and-no-error-code-leaf.md` `docs/adr/README.md`
- [x] T085 `ErrorResponse`와 `errorCode` 취급의 소유 결정을 ADR로 승격하고 [ADR README](../../adr/README.md) 인덱스에 올린다. `errorCode`를 도메인 예외로 올리지 않고 필요한 곳에서 지역 처리한다는 판단은 서버를 소비하는 모든 feature를 구속한다([R-040](research.md#r-040-응답-봉투와-에러-코드--공용-dto를-신설한다) 보정, [R-047](research.md#r-047-develop-재대조--420의-대조가-옛-트리를-근거로-했다)). 봉투는 [ADR 2026-08-27](../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md)이 이미 승격해 두어 범위에서 빠진다. `/adr-writer`를 쓴다 `docs/adr/2026-08-28-error-body-type-and-no-error-code-leaf.md` `docs/adr/README.md`

### 기기 확인

- [x] T054 [quickstart.md §4-1·§4-2](quickstart.md)의 기기 확인(1~17번)을 수행한다. 확인할 수 없는 항목은 같은 문서 §5가 이미 열거했다. 통과하지 못한 항목은 사유와 함께 남긴다. 원격 연동 뒤의 경로는 T082·T083이 이어받는다 `docs/specs/profile/quickstart.md`
- [x] T082 [quickstart.md §4-1·4-2](quickstart.md)의 등록·수정 경로 기기 확인 17항목을 수행한다. 요청 본문의 `avatar.color`가 고른 아바타의 색인지(6번 `orange` · 14번 `red`) 로그캣으로 확인하고, 등록/수정 엔드포인트 선택도 함께 본다. 10번은 TS-019(선택 아바타가 보조 수단에 전달되는지)를 겸한다. 개인방 생성(8번)은 서버 쪽에서 확인한다. Firebase 익명 세션이 먼저 확보돼 있어야 한다(같은 문서 §선행 조건) `docs/specs/profile/quickstart.md`
- [x] T083 [quickstart.md §4-3](quickstart.md)의 실패 경로 기기 확인 5항목을 수행한다. 처음 기기로 확인되는 구간이다(FR-012·SC-006·UX-003). 20번은 서버가 긴 닉네임을 거절하는 상태 코드를 실측해 [API 계약 §2](contracts/profile-api-contract.md) 4번에 적는다(실측 `400`). 15자 상한(T100) 이후 20번은 재현되지 않으며, 그때의 관측은 기록으로 남고 상한 검증은 T102가 이어받는다 `docs/specs/profile/quickstart.md` `docs/specs/profile/contracts/profile-api-contract.md`
- [x] T096 [quickstart.md §4-4](quickstart.md)의 스플래시 회귀 기기 확인 3항목을 수행한다. 미등록 콜드 스타트가 온보딩으로, 등록 후 재시작이 메인으로 가는지, 그리고 비행기 모드 콜드 스타트가 온보딩으로 떨어지지 않는지 본다. 셋째가 핵심이다 — `401`이 아닌 실패를 미등록으로 뭉개면 세션이 깨진 기존 사용자가 온보딩에 떨어진다. T088~T095에 의존 `docs/specs/profile/quickstart.md`
- [x] T102 [quickstart.md §4-5](quickstart.md)의 상한 기기 확인 4항목(23~26번)을 수행한다. 23·24번은 한글로 확인해야 의미가 있다 — 코드 유닛으로 세도 되는 근거가 "허용 문자가 전부 BMP 안"이기 때문이다([ADR 2026-08-25](../../adr/2026-08-25-grapheme-count-for-text-input.md)). `adb shell input text`로는 한글이 들어가지 않으므로 직접 타이핑한다. 25번은 아무것도 나타나지 않는 것이 기대 동작이고, 26번은 15자 경계값이 서버 `maxLength: 15`를 통과하는지 본다. T100에 의존하며 실서버·익명 세션이 필요하다 `docs/specs/profile/quickstart.md`
- [x] T116 [quickstart.md §4-6](quickstart.md)의 기기 확인 7항목(27~33번)을 수행한다. 28번이 가장 중요하다 — 아바타를 고르지 않고 저장했을 때 요청 본문의 `avatar.color`가 `gray`인지 로그캣으로 본다. `red`가 나가면 기본 아바타가 12종 중 하나로 바꿔치기된 것이고, 저장이 예외로 죽으면 T108의 색 표에서 13번째 줄이 빠진 것이다. 29·30번은 서로 갈려야 하고(기본 아바타 = 선택 없음 / 고른 아바타 = 선택 있음) 31~33번은 문구 교체다. 실서버와 익명 세션이 필요하다([quickstart.md §선행 조건](quickstart.md)). T112·T114에 의존 `docs/specs/profile/quickstart.md`

### 품질 게이트

- [x] T055 품질 게이트를 실행한다 — `./gradlew :core:domain:test :core:data:test :feature:profile:testDebugUnitTest :app:assembleQaDebug`([헌법](../../constitution.md) §품질 게이트). 로컬 `lintDebug`는 데몬이 죽을 수 있고, 죽었다고 검증이 수행된 것으로 보지 않는다 `core/domain/` `core/data/` `feature/profile/` `app/`
- [x] T084 품질 게이트를 실행한다 — `./gradlew :core:domain:test :core:data:test :feature:profile:testDebugUnitTest :app:assembleQaDebug`([헌법](../../constitution.md) §품질 게이트). 로컬 `lintDebug`는 데몬이 죽을 수 있고, 죽었다고 검증이 수행된 것으로 보지 않는다 `core/domain/` `core/data/` `feature/profile/` `app/`
- [x] T097 품질 게이트를 다시 실행한다 — `./gradlew :core:domain:test :core:data:test :feature:profile:testDebugUnitTest :feature:splash:testDebugUnitTest :app:assembleQaDebug`. T084와 달리 `:feature:splash`를 포함한다 — `user` 태그 통합(T088~T095)이 그 feature의 데이터 계층을 고쳤기 때문이다([헌법](../../constitution.md) §품질 게이트) `core/domain/` `core/data/` `feature/profile/` `feature/splash/` `app/`
- [x] T118 품질 게이트를 실행한다 — `./gradlew :core:domain:test :core:data:test :feature:profile:testDebugUnitTest :app:assembleQaDebug`([헌법](../../constitution.md) §품질 게이트). `:core:design-system`에 테스트 소스가 없으므로 `assembleQaDebug`가 그 모듈의 컴파일을 받는다. 로컬 `lintDebug`는 데몬이 죽을 수 있고, 죽었다고 검증이 수행된 것으로 보지 않는다. T097의 명령으로 한 번에 받아도 된다 `core/domain/` `core/data/` `core/design-system/` `feature/profile/` `app/`

### spec 2차 개정의 마무리

위쪽의 완료된 작업이 적은 quickstart의 절 번호(§4-1 등)는 그때의 문서를 가리킨다.

- [x] T156 프리뷰를 [quickstart.md](quickstart.md) §3의 장면으로 맞추고 Figma와 대조한다 `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreenPreview.kt`

### 옛 규칙이 남은 주석의 정리

개정된 결정을 반영하지 못한 주석만 고친다. 동작, 선언, 테스트 케이스, 기대값은 바꾸지 않는다. 이 문서의 결정을 `D36`처럼 적은 주석은 [research.md](research.md)의 번호(`R-036`)로 바꾸고, 다른 feature의 문서를 가리키는 번호는 건드리지 않는다.

- [x] T164 도메인 모델의 KDoc을 고친다. `Profile`은 닉네임 규칙을 옛 조건으로 풀어 적지 않고 판정은 `ValidateNicknameUseCase`, 정규화는 `toNormalizedNickname()`이 소유한다고 적는다([R-060](research.md)). `ProfileAvatar.Default`는 항목을 이름으로 적는 목록에 `:feature:mypage`의 그림 대응을 더해 네 곳으로 적는다 `core/domain/src/main/kotlin/team/mino/core/domain/model/Profile.kt` `core/domain/src/main/kotlin/team/mino/core/domain/model/ProfileAvatar.kt`
- [x] T165 [until:T166] 등록 여부를 먼저 조회하는지 보는 케이스의 주석에서 사라진 `needsRefresh`를 걷어내고 T166과 같은 근거로 바꾼다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCaseTest.kt`
- [x] T166 등록 여부를 먼저 조회하는 근거를 고친다. 등록과 수정은 이제 캐시가 아니라 화면을 연 경로로 갈리므로([R-057](research.md)) 프로필 저장은 근거가 아니다. 미등록 판정이 캐시를 비워야 `observeProfile()`을 구독하는 화면이 서버에 없는 프로필을 보여 주지 않는다는 것이 남은 근거다. 호출 순서는 그대로 둔다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ResolveSplashEntryUseCase.kt` `core/domain/src/main/kotlin/team/mino/core/domain/repository/ProfileRegistrationRepository.kt`
- [x] T167 [until:T168] 데이터 계층 테스트의 주석을 고친다. `ProfileRegistrationRepositoryImplTest`는 사라진 저장 분기 대신 T166과 같은 근거를 적고, 나머지 둘은 결정 번호를 바꾼다 `core/data/src/test/java/team/mino/core/data/repository/ProfileRegistrationRepositoryImplTest.kt` `core/data/src/test/java/team/mino/core/data/repository/mapper/ProfileMapperTest.kt` `core/data/src/test/java/team/mino/core/data/network/UserApiServiceTest.kt`
- [x] T168 데이터 계층의 주석을 고친다. `ProfileRequest`는 화면이 15자로 자른다는 설명을 걷어내고, 도메인이 받는 자모·숫자·공백을 서버가 아직 거절할 수 있다고 적는다([R-060](research.md), [API 계약](contracts/profile-api-contract.md)). 나머지 셋은 결정 번호를 바꾼다 `core/data/src/main/java/team/mino/core/data/network/dto/request/ProfileRequest.kt` `core/data/src/main/java/team/mino/core/data/repository/ProfileRepositoryImpl.kt` `core/data/src/main/java/team/mino/core/data/repository/mapper/ProfileMapper.kt` `core/data/src/main/java/team/mino/core/data/network/service/UserApiService.kt`
- [x] T169 `MinoTextButton`의 KDoc에서 로딩이 `MinoButton`에도 없다는 설명을 고친다. `MinoButton`에는 있고([디자인 시스템 계약](contracts/design-system-contract.md)) 이 버튼에만 없다 `core/design-system/src/main/java/team/mino/core/designsystem/component/button/MinoTextButton.kt`
- [x] T170 [until:T171] `FakeProfileRepository`의 `refreshCallCount` KDoc을 지금 계약에 맞춘다. 갱신은 진입할 때마다가 아니라 구독의 첫 값이 없을 때만 한 번 부른다([화면 계약](contracts/profile-screen-contract.md) §5). 파일이 테스트 클래스가 아니라서 모듈의 테스트를 모두 돌리도록 디렉터리로 적는다 `feature/profile/src/test/java/team/mino/feature/profile/fake/`
- [x] T171 `ProfileAvatarMapping` 두 벌의 결정 번호를 바꾼다 `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileAvatarMapping.kt` `feature/room/src/main/java/team/mino/feature/room/main/model/ProfileAvatarMapping.kt`
- [x] T172 `:feature:profile` 빌드 스크립트의 `isReturnDefaultValues` 주석에서 ViewModel이 `toRoute`로 진입점을 읽는다는 설명을 걷어낸다. 진입점은 `SavedStateHandle`에서 이름으로 읽는다. 설정값은 그대로 둔다 `feature/profile/build.gradle.kts`
- [x] T173 `ProfileRepository.refreshProfile()`의 KDoc에서 온보딩에 들어설 때 갱신한다는 전제를 걷어낸다. 온보딩은 갱신을 부르지 않는다([화면 계약](contracts/profile-screen-contract.md) §5). 미등록이 정상 종료라는 계약은 그대로 둔다 `core/domain/src/main/kotlin/team/mino/core/domain/repository/ProfileRepository.kt`
- [x] T174 [until:T175] `UserApiServiceTest`의 KDoc에서 등록 여부 계약이 `401`을 `Auth`로 던지게 한다는 설명을 지금 계약([profile-registration](../splash-screen/contracts/profile-registration.md))에 맞춘다 `core/data/src/test/java/team/mino/core/data/network/UserApiServiceTest.kt`
- [x] T175 `ProfileResponse`의 KDoc이 가리키는 "협의 항목 ⑥"을 [API 계약](contracts/profile-api-contract.md) §2의 지금 자리로 바꾼다 `core/data/src/main/java/team/mino/core/data/network/dto/response/ProfileResponse.kt`
- [x] T176 `TextButtonPreview`의 KDoc에서 로딩이 `MinoButton`에도 없다는 설명을 T169와 같이 고친다 `core/design-system/src/main/java/team/mino/core/designsystem/component/button/TextButtonPreview.kt`

---

## 폐기된 작업

### 뒤로가기·지우기·채우기·상한의 결정이 뒤집힌 것

- [x] T044 [US1] [dropped] 온보딩 진입의 뒤로가기 차단을 배선한다. `ProfileScreen`은 `onBackClick = null`로 버튼을 그리지 않고(비활성이 아니라 숨김, [R-029](research.md#r-029-온보딩-진입에서-뒤로가기를-노출하지-않는다)) `ProfileRoute`는 `BackHandler(enabled = !state.isBackEnabled) {}`를 건다. 판정 기준은 `entryPoint == Onboarding`이다(FR-010, EC-001) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileRoute.kt`
  - **폐기 사유**: [R-062](research.md#r-062-뒤로가기--viewmodel이-경로와-바꾼-내용으로-판정한다)가 온보딩의 시스템 뒤로가기를 "막는다"에서 "앱을 백그라운드로 보낸다"로 바꿨다(FR-020)
  - **조치**: 뒤로가기 버튼을 그리지 않는 부분은 그대로 쓴다. T140이 `ProfileRoute`의 빈 `BackHandler`를 `BackClicked`로 바꾼다
- [x] T047 [US2] [dropped] 마이페이지 진입의 뒤로가기 활성을 배선한다. `ProfileScreen`이 상단 바 `onBackClick`을 노출하고, 확인 모달 없이 `finish()`하며 수정 내용을 버린다(FR-010, FR-013, EC-005) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileRoute.kt` `feature/profile/src/main/java/team/mino/feature/profile/ProfileActivity.kt`
  - **폐기 사유**: 바꾼 내용이 있으면 취소 확인창을 띄운다(FR-013). 확인 없이 닫던 배선이 무효다([R-062](research.md#r-062-뒤로가기--viewmodel이-경로와-바꾼-내용으로-판정한다))
  - **조치**: 상단 바의 뒤로가기 버튼은 그대로 쓴다. T140이 콜백을 인텐트로 바꾸고 T146·T147이 확인창을 더한다
- [x] T051 [US3] [dropped] `ProfileScreen`에 `지우기` 활성 조건을 배선한다. 닉네임이 유효하고 아바타를 골랐을 때만 활성이다(FR-005, EC-012, TS-016) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt`
  - **폐기 사유**: `지우기`는 닉네임이나 아바타 가운데 하나라도 있으면 활성이다(FR-005)
  - **조치**: T152가 `ProfileUiState.isClearEnabled`의 식을 바꾼다
- [x] T079 [dropped] `ProfileViewModelTest`를 갱신하고 실패를 확인한다. 기존 케이스(T038·T045·T048이 만든 것)를 새 타입으로 옮기고 ① 마이페이지 진입 시 `refreshProfile()`이 한 번 불리는지 ② 갱신이 미등록(예외 없음)일 때 오류가 방출되지 않는지 ③ 갱신 실패 시 화면이 캐시 값으로 계속 서는지 ④ 갱신이 새 값을 캐시에 쓰면 화면이 그 값으로 다시 채워지되, 사용자가 이미 입력했거나(`isNicknameTouched`) 저장 중이면 덮어쓰지 않는지 4건을 더한다. ④가 [R-045](research.md#r-045-프리필과-갱신의-순서--캐시로-먼저-채우고-갱신이-성공하면-조건부로-한-번-더-재검토됨2026-12-30)의 가드다. 온보딩 진입이 갱신하지 않는다는 것은 진입점 단위로 고정한다([R-050](research.md#r-050-진입-시-갱신--마이페이지-진입에서만-건다-재검토됨2026-12-30)). T078에 의존 `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
  - **폐기 사유**: 진입할 때마다 갱신하고 조건부로 다시 채우는 동작을 검증했다. 구독과 비교 기준으로 바뀌었다([R-059](research.md#r-059-저장된-값-채우기--구독하고-고치지-않았을-때만-입력을-바꾼다))
  - **조치**: T143이 갱신과 다시 채우기 케이스를 새 규칙으로 바꾼다
- [x] T081 [dropped] `ProfileViewModel`에 마이페이지 진입 시 `refreshProfile()` 호출과 갱신 성공 시 조건부 재프리필을 배선한다(T079를 통과시킨다). `launchSafely` + `runCatchingDomain`으로 감싸고 별도 로딩 상태를 두지 않는다([data-model.md §5](data-model.md), [screen 계약 §Intent](contracts/profile-screen-contract.md)). 기존 `prefill()`이 `observeProfile().first()`라 갱신된 값이 저절로 들어오지 않으므로, 갱신이 성공하면 `isNicknameTouched == false && !isSaving`일 때만 한 번 더 채운다([R-045](research.md#r-045-프리필과-갱신의-순서--캐시로-먼저-채우고-갱신이-성공하면-조건부로-한-번-더-재검토됨2026-12-30)). 흐름을 계속 구독하지는 않는다. T080과 같은 파일이라 순차 처리한다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
  - **폐기 사유**: 진입 시 갱신과 `prefillIfAllowed()`를 두는 결정이 뒤집혔다([R-059](research.md#r-059-저장된-값-채우기--구독하고-고치지-않았을-때만-입력을-바꾼다))
  - **조치**: T144가 `prefill()`·`prefillIfAllowed()`·`needsRefresh`를 지우고 구독으로 바꾼다
- [x] T099 [US3] [dropped] `ProfileViewModelTest`에 상한 케이스 3건을 더하고 실패를 확인한다 — ① 한글 16글자를 넣으면 `nickname`이 15자에서 멈추고 `isNicknameValid`가 참 그대로다(TS-017) ② 한글 30글자를 한 번에 넣으면 앞 15자만 반영되고 통째로 무시되지 않는다(TS-020) ③ 자른 값으로 판정한다 — 16번째 글자가 무효 문자(`민호…민1`)여도 그 글자가 잘려 나가 오류 상태가 되지 않는다. ③이 가장 놓치기 쉬운 성질이다([R-051](research.md#r-051-닉네임-15자-상한의-강제-지점--viewmodel이-자른다-재검토됨2026-12-30)) `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
  - **폐기 사유**: 15자를 넘는 입력을 자르지 않고 오류로 보인다(FR-014, [R-060](research.md#r-060-닉네임-규칙--길이까지-도메인이-판정하고-nfc로-센다))
  - **조치**: T151이 케이스 3건을 지우고 TS-017·TS-020으로 바꾼다
- [x] T100 [US3] [dropped] `ProfileViewModel.changeNickname()`에 15자 절단을 구현한다(T099를 통과시킨다). `value.take(NICKNAME_MAX_LENGTH)`로 자른 뒤 자른 값으로 `nickname` 갱신과 `ValidateNicknameUseCase` 재실행을 한다([screen 계약 §Intent](contracts/profile-screen-contract.md)). 상수는 이 클래스의 `companion object`에 두고 `15`를 다른 곳에 복제하지 않는다(헌법 원칙 I). 오류 상태·안내 문구·카운터를 새로 만들지 않는다(UX-007). [`RoomFormViewModel.changeName()`](../../../feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt)이 방 이름 15자에 쓰는 것과 같은 형태다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
  - **폐기 사유**: T099와 같다([R-060](research.md#r-060-닉네임-규칙--길이까지-도메인이-판정하고-nfc로-센다))
  - **조치**: T152가 `take`와 `NICKNAME_MAX_LENGTH`를 지운다
- [x] T101 [P] [dropped] `ValidateNicknameUseCase`의 KDoc 문구 `길이 상한은 두지 않는다`를 바로잡는다 — 상한이 없는 것이 아니라 여기의 몫이 아니다(FR-014는 `ProfileViewModel`이 지킨다). 판정 로직·시그니처·정규식은 고치지 않는다. 같은 작업에서 테스트의 한글 30자 케이스에 "상한은 이 판정의 몫이 아님을 고정한다"는 의미를 적는다([repository 계약 §테스트 계약](contracts/profile-repository-contract.md)) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ValidateNicknameUseCase.kt` `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ValidateNicknameUseCaseTest.kt`
  - **폐기 사유**: 길이 상한이 도메인 판정에 들어왔다([R-060](research.md#r-060-닉네임-규칙--길이까지-도메인이-판정하고-nfc로-센다)). 고쳐 둔 KDoc이 사실과 다르다
  - **조치**: T122가 KDoc을, T120이 한글 30자 케이스를 바꾼다

### `user` 태그의 두 번째 소유자를 만든 것

폐기 사유는 넷 다 하나다. `POST /api/v1/users`·`GET /api/v1/users/me`·`PATCH /api/v1/users/me`는 전부 OpenAPI `user` 태그이고, 그 태그의 소유자로 splash-screen이 만든 `UserApiService`·`UserRemoteDataSource`가 이미 있었다. 아래 작업들은 같은 서버 리소스의 두 번째 소유자를 만들었다([R-049](research.md#r-049-develop-통합-재대조--user-태그-엔드포인트의-소유자는-userapiservice-하나다) · [ADR 2026-08-28](../../adr/2026-08-28-api-service-owned-per-server-tag.md)). 폐기된 것은 작업이지 그 안의 판단이 아니다 — 봉투 해제 방식·`401` 지역 처리·`ErrorResponse` 사용은 T089로 옮겨갔다.

- [x] T069 [dropped] `ProfileApiServiceTest`를 쓰고 실패를 확인한다 — `MockEngine`으로 ① `MinoResponse<T>` 봉투(`{data}`) 해제 ② `401` + `USER_NOT_REGISTERED` → `null` ③ `401` + `UNAUTHORIZED`의 전파 ④ `409`의 전파. 기존 [`DomainExceptionMappingTest`](../../../core/data/src/test/java/team/mino/core/data/network/DomainExceptionMappingTest.kt) 방식을 따른다 `core/data/src/test/java/team/mino/core/data/network/ProfileApiServiceTest.kt`
  - **폐기 사유**: `user` 태그의 두 번째 소유자를 검증하는 테스트였다. T088(`UserApiServiceTest`)이 케이스 넷을 흡수해 대체한다
  - **조치**: T095가 `ProfileApiServiceTest.kt`를 지운다
- [x] T070 [dropped] `ProfileApiService`를 구현한다 — 세 오퍼레이션과 `body<MinoResponse<T>>().data` 봉투 해제(반환 타입에 `MinoResponse`가 드러나서는 안 된다, [ADR 2026-08-27](../../adr/2026-08-27-response-envelope-unwrapped-in-apiservice.md)), 그리고 `getMe()`의 지역 catch 한 곳([API 계약 §3](contracts/profile-api-contract.md)). 엔드포인트를 붙이는 절차는 [`core/data/README.md`](../../../core/data/README.md) §8을 따르고, 그 밖의 예외는 잡지 않는다 — 매핑은 `convertDomainException`이 전역 수행한다(같은 문서 §4). `MinoIdentityProofPlugin`이 이미 Bearer를 붙이므로 헤더를 손으로 달지 않는다(T069를 통과시킨다) `core/data/src/main/java/team/mino/core/data/network/service/ProfileApiService.kt`
  - **폐기 사유**: `user` 태그의 두 번째 `ApiService`였다. T089(`UserApiService` 확장)가 대체하며, 이 작업이 정한 판단은 그대로 T089로 옮겨간다
  - **조치**: T095가 `ProfileApiService.kt`를 지운다
- [x] T071 [dropped] `ProfileRemoteDataSource` 인터페이스와 `Impl`을 만든다 — DTO만 반환하고 변환하지 않는다([`core/data/README.md`](../../../core/data/README.md) §5) `core/data/src/main/java/team/mino/core/data/datasource/ProfileRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/ProfileRemoteDataSourceImpl.kt`
  - **폐기 사유**: `user` 태그의 두 번째 원격 DataSource였다. T090(`UserRemoteDataSource` 확장)이 대체한다
  - **조치**: T095가 `ProfileRemoteDataSource.kt`·`ProfileRemoteDataSourceImpl.kt`를 지운다
- [x] T074 [dropped] `ProfileDataSourceModule`에 `ProfileRemoteDataSource` 바인딩을 더한다([DI 규칙](../../conventions/dependency-injection.md)). T071에 의존 `core/data/src/main/java/team/mino/core/data/datasource/di/ProfileDataSourceModule.kt`
  - **폐기 사유**: 바인딩할 대상(T071)이 폐기됐고, 원격 바인딩은 `UserDataSourceModule`이 이미 갖고 있다. T092(바인딩 제거)가 대체한다
  - **조치**: T092가 모듈에서 `bindProfileRemoteDataSource` 한 줄을 지운다

---

## 의존성과 실행 순서

- **셋업 → 기반 → 스토리 → 마무리**의 순서다. T001~T118은 끝난 작업이고, 남은 작업은 T119부터다. 완료된 작업의 산출물을 바꾸는 새 작업은 같은 묶음의 끝에 있다.
- **기반(T119~T136)**: 도메인 → 데이터 → 디자인 시스템 → feature 골격의 순서다. T160이 `ProfileRepository`와 `SaveProfileUseCase`를 바꾸면 `:core:data`는 T130까지, `:feature:profile`은 T135까지 컴파일되지 않는다. 그래서 스토리로 넘어가기 전에 기반을 한 번에 끝낸다. 디자인 시스템의 T131·T132는 다른 작업과 파일이 겹치지 않는다.
- **스토리**: 기반이 끝나면 US1부터 순서대로 한다. 네 스토리가 `ProfileViewModel.kt`, `ProfileUiState.kt`, `ProfileViewModelTest.kt`를 함께 고치므로 나눠서 동시에 하지 않는다. US2의 확인창(T146)은 US1의 `BackClicked`(T140) 위에 얹힌다. US3과 US4는 US2에 기대지 않는다.
- **마이페이지(T148·T161·T162)**는 profile 화면의 다른 작업에 기대지 않고 결과 계약만 읽는다.
- **주석 정리(T164~T176)**는 코드가 모두 끝난 뒤에 한다. 동작을 바꾸지 않아 다른 작업이 기대지 않는다.
- 기기 확인([quickstart.md](quickstart.md) §4)과 서버 계약 재확인(같은 문서 §2)은 실제 계정과 서버가 있어야 하므로 구현이 끝난 뒤 사람이 한다. 입력을 남기지 않는 FR-019와 화면을 여는 조건 FR-021은 기기에서만 드러난다. 서버가 닉네임 규칙을 넓히기 전이면 자모·숫자·공백이 든 닉네임의 저장은 실패하는 것이 맞고, SC-004는 만족하지 않은 채로 남는다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
