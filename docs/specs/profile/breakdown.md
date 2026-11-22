---
version: 1.0.1
status: created
based_on:
  blueprint: { version: 1.0.0 }
created: 2026-11-22
updated: 2026-11-22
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
- [x] T007 [P] [until:T008] `ValidateNicknameUseCaseTest`를 쓰고 실패를 확인한다. 케이스는 repository 계약 §테스트 계약이 지정한 `민`·`abc1`·`  민호  `·공백만·한글 30자·낱자 `ㄱㄱ`의 6건이다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ValidateNicknameUseCaseTest.kt`
- [x] T087 [until:T008] `ValidateNicknameUseCaseTest`에 중간 공백 케이스 1건을 더한다. 검증 대상은 [repository 계약 §테스트 계약](contracts/profile-repository-contract.md)이 소유하며, 회귀 방지용이다([R-048](research.md#r-048-분석이-드러낸-문서의-빈틈--계약이-요구한-검증이-작업이-되지-못했다)) `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ValidateNicknameUseCaseTest.kt`
- [x] T008 `ValidateNicknameUseCase`를 구현한다(T007을 통과시킨다) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ValidateNicknameUseCase.kt`
- [x] T009 [until:T011] 도메인 테스트용 `FakeProfileRepository`를 `SaveProfileUseCaseTest.kt` 안의 `private class`로 쓴다. 저장 값 보관과 예외 주입을 지원한다(T010이 쓴다). 별도 파일은 만들지 않는다([R-046](research.md#r-046-develop-대조로-드러난-사실--도메인-테스트-fake는-별도-파일이-아니다)). T064가 이어받는다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/SaveProfileUseCaseTest.kt`
- [x] T010 [until:T011] `SaveProfileUseCaseTest`를 쓰고 실패를 확인한다 — trim된 값 저장 · 무효 입력 차단 · Repository 예외 전파 3건. T064가 새 타입으로 갱신한다 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/SaveProfileUseCaseTest.kt`
- [x] T011 `SaveProfileUseCase`를 구현한다(T010을 통과시킨다). T065가 파라미터 타입을 바꾼다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/SaveProfileUseCase.kt`
- [x] T060 [P] `ProfileAvatar` enum 12항목을 만든다. 선언 순서는 `MinoProfileAvatar`와 같게 두고(T077의 전제), 그림·서버 문자열을 갖지 않는다([data-model.md §1](data-model.md), [R-037](research.md#r-037-아바타-식별자--도메인-profileavatar-enum-서버-표현은-avatarcolor-문자열)). T106이 13번째 항목을 더한다 `core/domain/src/main/kotlin/team/mino/core/domain/model/ProfileAvatar.kt`
- [x] T061 `Profile`의 필드를 `avatarId: Int`에서 `avatar: ProfileAvatar`로 바꾸고, KDoc의 `Avatar { id: integer }` 근거 서술을 걷어낸다(그 스키마는 배포 문서에 없다). T060에 의존 `core/domain/src/main/kotlin/team/mino/core/domain/model/Profile.kt`
- [x] T062 [P] `ProfileRepository`에 `suspend fun refreshProfile()`을 더한다. 미등록은 실패가 아니라는 계약과 `saveProfile`의 "원격 성공 → 캐시 갱신" 순서를 KDoc에 싣고, "지금은 발화 원천이 없다" 단서를 지운다([repository 계약](contracts/profile-repository-contract.md), [R-039](research.md#r-039-repository-표면--observeprofile--refreshprofile--saveprofile-세-멤버)) `core/domain/src/main/kotlin/team/mino/core/domain/repository/ProfileRepository.kt`
- [x] T064 [until:T065] `SaveProfileUseCaseTest`를 새 타입으로 갱신하고 실패를 확인한다. 검증 대상 3건(trim 저장·무효 입력 차단·예외 전파)은 그대로이고, 파일 안의 `private class FakeProfileRepository`에 `refreshProfile()`과 아바타 타입을 함께 반영한다([R-046](research.md#r-046-develop-대조로-드러난-사실--도메인-테스트-fake는-별도-파일이-아니다)). T061·T062에 의존 `core/domain/src/test/kotlin/team/mino/core/domain/usecase/SaveProfileUseCaseTest.kt`
- [x] T065 `SaveProfileUseCase`의 파라미터를 `avatarId: Int`에서 `avatar: ProfileAvatar`로 바꾼다(T064를 통과시킨다). `ValidateNicknameUseCase`는 건드리지 않는다 `core/domain/src/main/kotlin/team/mino/core/domain/usecase/SaveProfileUseCase.kt`
- [x] T106 [P] `ProfileAvatar`에 13번째 항목을 마지막에 선언하고 `Default`가 그것을 가리키게 한다. KDoc의 "고정 12종"을 "선택 12종 + 기본 1종"으로 고치고, "'값 없음'이 아니라 고르지 않은 프로필이 갖게 되는 값"이라는 성격을 [`RoomColor.GRAY`](../../../core/domain/src/main/kotlin/team/mino/core/domain/model/RoomColor.kt)와 같이 적는다([data-model.md §1](data-model.md), [R-053](research.md#r-053-기본-아바타의-자리--도메인은-13항목-디자인-시스템-팔레트는-12종-그대로)). `selectable` 목록은 두지 않는다. 마지막에 선언해야 기존 12항목의 `ordinal`이 보존된다. 이 작업으로 `ProfileAvatarMapping`의 전수 `when`이 깨져 T109가 강제된다 `core/domain/src/main/kotlin/team/mino/core/domain/model/ProfileAvatar.kt`
- [x] T101 [P] `ValidateNicknameUseCase`의 KDoc 문구 `길이 상한은 두지 않는다`를 바로잡는다 — 상한이 없는 것이 아니라 여기의 몫이 아니다(FR-014는 `ProfileViewModel`이 지킨다). 판정 로직·시그니처·정규식은 고치지 않는다. 같은 작업에서 테스트의 한글 30자 케이스에 "상한은 이 판정의 몫이 아님을 고정한다"는 의미를 적는다([repository 계약 §테스트 계약](contracts/profile-repository-contract.md)) `core/domain/src/main/kotlin/team/mino/core/domain/usecase/ValidateNicknameUseCase.kt` `core/domain/src/test/kotlin/team/mino/core/domain/usecase/ValidateNicknameUseCaseTest.kt`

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
- [x] T075 [until:T076] `ProfileRepositoryImplTest`를 다시 쓰고 실패를 확인한다 — Fake DataSource 둘로 ① 캐시 비었을 때 등록 호출 ② 캐시 있을 때 수정 호출 ③ 원격 실패 시 캐시 불변(FR-012·SC-006) ④ `refreshProfile()`이 미등록에서 캐시를 비우고 예외를 던지지 않는지 ⑤ `409`의 전파. T072에 의존한다(원격 Fake가 구현하던 인터페이스는 폐기된 T071의 것이고, T093이 바꾼다) `core/data/src/test/java/team/mino/core/data/repository/ProfileRepositoryImplTest.kt`
- [x] T076 `ProfileRepositoryImpl`을 다시 구현한다(T075를 통과시킨다). 원격을 앞에 두고 로컬을 캐시로 내린다. 분기는 여기 하나뿐이고([R-038](research.md#r-038-등록수정-분기--서버에-직접-묻고-캐시가-그-답을-들고-있는다)) 변환의 경계도 여기다 — DTO가 밖으로 나가지 않는다. 불변식 4건은 [repository 계약 §저장의 불변식](contracts/profile-repository-contract.md)을 따른다 `core/data/src/main/java/team/mino/core/data/repository/ProfileRepositoryImpl.kt`
- [x] T088 [P] [until:T089] `UserApiServiceTest`를 쓰고 실패를 확인한다 — `MockEngine`으로 ① `MinoResponse<T>` 봉투(`{data}`) 해제 ② `401` + `USER_NOT_REGISTERED` → `getMe()`가 `null` · `hasProfile()`이 `false` ③ `401` + `UNAUTHORIZED`의 전파 ④ `409`의 전파 ⑤ `hasProfile()`이 성공 본문 스키마에 의존하지 않는지(`{"data":{"id":1}}`처럼 `ProfileResponse`를 만족하지 않는 본문에도 `true`). ⑤는 T091이 넘겨주는 검증이며 가장 잃기 쉬운 성질이다([R-049](research.md#r-049-develop-통합-재대조--user-태그-엔드포인트의-소유자는-userapiservice-하나다)). 폐기된 T069의 케이스 넷을 이 파일이 흡수한다 `core/data/src/test/java/team/mino/core/data/network/UserApiServiceTest.kt`
- [x] T089 `UserApiService`를 넓힌다(T088을 통과시킨다). 기존 `getMe()`(Unit)를 `hasProfile(): Boolean`으로 바꾸고 본문 미역직렬화를 유지한 뒤, `getMe(): ProfileResponse?`·`register()`·`updateMe()` 셋을 더한다. `401` 판정은 `ErrorResponse` DTO를 쓰는 private 헬퍼 하나로 두고 `hasProfile()`·`getMe()`가 공유한다([API 계약 §3](contracts/profile-api-contract.md), [ADR 2026-08-28](../../adr/2026-08-28-error-body-type-and-no-error-code-leaf.md)). 봉투 해제는 `body<MinoResponse<T>>().data`이고 반환 타입에 `MinoResponse`가 드러나지 않는다 `core/data/src/main/java/team/mino/core/data/network/service/UserApiService.kt`
- [x] T091 [until:T090] `UserRemoteDataSourceImplTest`를 정리한다 — `401` 판정 케이스는 T088로 옮겼으므로 여기 남기지 않고, 네 함수가 서비스로 위임하는지만 남긴다. `{"data":{"id":1}}` 픽스처가 지키던 성질은 버리는 것이 아니라 T088로 옮기는 것이므로, 옮겨졌는지 확인하고 지운다. T088에 의존 `core/data/src/test/java/team/mino/core/data/datasource/UserRemoteDataSourceImplTest.kt`
- [x] T090 `UserRemoteDataSource`(+`Impl`)에 `getMe()`·`register()`·`updateMe()` 셋을 더한다. 기존 `isRegistered()`의 시그니처와 KDoc 계약은 그대로 둔다(splash-screen이 쓴다). `Impl`의 `Json.parseToJsonElement` 수동 파싱과 `USER_NOT_REGISTERED` 상수를 걷어내고 위임만 남긴다 — Ktor 타입이 `network/` 밖으로 나가지 않아야 [`core/data/README.md`](../../../core/data/README.md) §5를 지킨다. 함수 추가와 파싱 제거를 한 작업에서 한다. T089에 의존 `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSourceImpl.kt`
- [x] T092 `ProfileDataSourceModule`에서 원격 바인딩을 지우고 로컬 바인딩 하나만 남긴다. 원격은 `UserDataSourceModule`이 이미 갖고 있어 더할 것이 없다(폐기된 T074를 되돌린다). 중복 바인딩을 남기면 Hilt가 컴파일 단계에서 잡는다 `core/data/src/main/java/team/mino/core/data/datasource/di/ProfileDataSourceModule.kt`
- [x] T093 [until:T094] `ProfileRepositoryImplTest`의 원격 Fake를 `UserRemoteDataSource`로 바꾼다. 검증 대상 5건(T075가 정한 것)은 그대로이고, 쓰지 않는 `isRegistered()`는 기본 구현으로 채운다. T090에 의존 `core/data/src/test/java/team/mino/core/data/repository/ProfileRepositoryImplTest.kt`
- [x] T094 `ProfileRepositoryImpl`의 주입 대상을 `UserRemoteDataSource`로 바꾼다(T093을 통과시킨다). 생성자 파라미터 타입 한 줄이고 본문 로직은 손대지 않는다 — 등록/수정 분기와 "원격 성공 → 캐시 갱신" 순서는 T076이 이미 옳게 만들었다 `core/data/src/main/java/team/mino/core/data/repository/ProfileRepositoryImpl.kt`
- [x] T095 폐기된 T069·T070·T071의 산출물을 지운다. T089~T094가 모두 끝난 뒤에 지운다 — 먼저 지우면 컴파일이 서지 않아 중간 상태를 확인할 수 없다. 지운 뒤 `grep -rn "ProfileApiService\|ProfileRemoteDataSource" core/ feature/`가 비어야 한다 `core/data/src/main/java/team/mino/core/data/network/service/ProfileApiService.kt` `core/data/src/main/java/team/mino/core/data/datasource/ProfileRemoteDataSource.kt` `core/data/src/main/java/team/mino/core/data/datasource/ProfileRemoteDataSourceImpl.kt` `core/data/src/test/java/team/mino/core/data/network/ProfileApiServiceTest.kt`
- [x] T107 [until:T108] `ProfileMapperTest`를 13종 왕복으로 갱신하고 실패를 확인한다 — 기존 12종에 기본 아바타 ↔ `gray`를 양방향으로 더한다([API 계약 §2 아바타 값 표](contracts/profile-api-contract.md)). 모르는 문자열·`avatar == null` → 기본 아바타 케이스는 그대로 두되 기대값이 바뀐 것(`Person1` → 13번째 항목)을 반영한다. 13종을 하나씩 다 적는다([R-044](research.md#r-044-아바타-서버-문자열--12종이-방-팔레트-12색에-1대1로-대응한다)). T106에 의존 `core/data/src/test/java/team/mino/core/data/repository/mapper/ProfileMapperTest.kt`
- [x] T108 `ProfileMapper`의 색 표를 13행으로 넓힌다(T107을 통과시킨다). 기본 아바타 → `gray` 한 줄을 더하고, KDoc의 "서버 `enum`의 13번째 값 `gray`는 여기에 없다 … 내보낼 일이 없다"를 걷어낸다([R-053](research.md#r-053-기본-아바타의-자리--도메인은-13항목-디자인-시스템-팔레트는-12종-그대로)). [`RoomMapper`](../../../core/data/src/main/java/team/mino/core/data/repository/mapper/RoomMapper.kt)가 미선택 방을 `gray`로 보내는 것과 같은 규칙이다. 표를 `ordinal`로 파생하지 않는 것은 그대로다. `AVATAR_COLORS`는 `Map`이라 줄을 빠뜨려도 컴파일이 잡지 못하고 `getValue`가 저장 시점에 던지므로 T107이 그 자리를 지킨다 `core/data/src/main/java/team/mino/core/data/repository/mapper/ProfileMapper.kt`

### 디자인 시스템 (`:core:design-system`) — US1의 썸네일·그리드와 화면 상단 바가 쓴다

- [x] T018 아바타 12종 에셋을 밀도별 WebP로 배치한다 — 배경 원과 캐릭터가 래스터로 합성돼 있어 벡터 대상이 아니다([ADR](../../adr/2026-08-01-webp-for-raster-images.md)). 배치 근거는 [아바타 소유 ADR](../../adr/2026-08-25-profile-avatar-assets-in-design-system.md)이다. Figma 노드 2314-95672. T103이 기본 아바타 1종을 더한다 `core/design-system/src/main/res/drawable-mdpi/` `core/design-system/src/main/res/drawable-xhdpi/` `core/design-system/src/main/res/drawable-xxhdpi/`
- [x] T019 `MinoProfileAvatar` enum 12항목과 `token/ProfileAvatarTokens.kt`를 쓴다. enum은 그림과 크기만 안다([data-model.md §4](data-model.md)). Figma 노드 2314-95672 `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/`
- [x] T020 `MinoProfileAvatarImage`와 `MinoProfileAvatarDefaults`를 구현한다. 공개 API는 [design-system 계약 §1](contracts/design-system-contract.md)을 따른다. 선택 상태의 시각 표시는 그리지 않는다([R-028](research.md#r-028-아바타-선택-상태의-시각-표시를-만들지-않는다)) — `selected`는 접근성 시맨틱만 싣는다. 테두리는 에셋에 없어 컴포넌트가 그린다. Figma 노드 2314-95672. T104가 `avatar`를 nullable로 넓힌다 `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/`
- [x] T021 `ProfileAvatarPreview.kt`를 쓴다([design-system README §6.4](../../../core/design-system/README.md)). T105가 장면을 더한다 `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/ProfileAvatarPreview.kt`
- [x] T022 [P] `MinoTopNavigation`·`MinoTopNavigationDefaults`·`token/TopNavigationTokens.kt`를 구현한다. `Platform=iOS` variant를 구현한다([R-027](research.md#r-027-상단-바는-화면-목업이-쓰는-ios-variant를-따른다)) — 바 44dp·가운데 제목·`Headline2Bold`·`MinoIcons.ChevronLeft`. 상태 표시줄 인셋을 갖지 않고, `backEnabled` 파라미터를 두지 않는다([R-034](research.md#r-034-minotopnavigation에-backenabled-파라미터를-두지-않는다)). 대조 노드는 화면 인스턴스 2314-95704(= DS 16215-20433) `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/`
- [x] T023 `TopNavigationPreview.kt`를 쓴다 `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/TopNavigationPreview.kt`
- [x] T056 `MinoIcons.ChevronLeft`를 더하고 `MinoIconsPreview.kt` 카탈로그에 등록한다. 절차는 [design-system README §5.2](../../../core/design-system/README.md)를 따른다. T057이 쓴다. Figma 노드 2314-95704의 Back 서브트리 `core/design-system/src/main/java/team/mino/core/designsystem/foundation/icons/icons/ChevronLeft.kt` `core/design-system/src/main/java/team/mino/core/designsystem/foundation/icons/MinoIconsPreview.kt`
- [x] T057 `MinoTopNavigation`을 `Platform=iOS` variant로 전환한다 — 바 56→44dp, 제목 좌측→가운데, `Heading2Bold`→`Headline2Bold`, `ArrowLeft`→`ChevronLeft`, `ContentSpacing` 토큰 제거, `backEnabled`·`DisabledBackIconColor` 제거([R-027](research.md#r-027-상단-바는-화면-목업이-쓰는-ios-variant를-따른다)·[R-034](research.md#r-034-minotopnavigation에-backenabled-파라미터를-두지-않는다)). T056에 의존 `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/`
- [x] T103 [P] 기본 아바타 에셋을 밀도별 WebP로 배치한다 — 기존 12종과 같은 형식이다([ADR](../../adr/2026-08-01-webp-for-raster-images.md)). 원본은 010-1의 상단 썸네일 노드 2314-95665이다. 내려받을 때 목록 첫 항목(2314-95674)과 다른 그림인지 눈으로 확인하고, 배경 원의 hex를 디자인 시스템 회색 토큰과 대조해 기록해 둔다(T117이 그 기록으로 `gray` 대응 근거를 닫는다) `core/design-system/src/main/res/drawable-mdpi/` `core/design-system/src/main/res/drawable-xhdpi/` `core/design-system/src/main/res/drawable-xxhdpi/`
- [x] T104 `MinoProfileAvatarImage`의 `avatar` 파라미터를 `MinoProfileAvatar?`로 바꾸고 `null`이면 기본 아바타 그림을 그린다. 공개 표면은 [design-system 계약 §1](contracts/design-system-contract.md)을 따른다. `MinoProfileAvatar` 열거·`MinoProfileAvatarSize`·`MinoProfileAvatarDefaults`·`token/`은 고치지 않는다 — 기본 아바타를 열거 항목으로 만들지 않는 것이 이 설계의 핵심이다([R-053](research.md#r-053-기본-아바타의-자리--도메인은-13항목-디자인-시스템-팔레트는-12종-그대로)). 규칙은 [`RoomThumbnailFallback`](../../../core/common/ui/src/main/java/team/mino/core/common/ui/component/RoomThumbnailFallback.kt)의 `null -> room_thumbnail_gray`와 같다. 테두리·지름·선택 시맨틱은 그대로다. T103에 의존 `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/MinoProfileAvatarImage.kt`
- [x] T105 `ProfileAvatarPreview.kt`에 `avatar = null` 장면을 더한다 — 그리드 자리와 썸네일 자리 각각 한 장씩 두어 기본 그림이 12종과 다른지 카탈로그에서 바로 보이게 한다([design-system README §6.4](../../../core/design-system/README.md)). T104에 의존 `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/ProfileAvatarPreview.kt`

### 전환 계약 (`:core:navigation`) — US1의 결과 반환과 진입점 해석이 쓴다

- [x] T024 [P] `ProfileLauncher` 인터페이스와 진입점 값 상수 2개(`PROFILE_ENTRY_POINT_ONBOARDING`·`PROFILE_ENTRY_POINT_EDIT`)를 만든다. 값이 계약 파일에 오는 이유는 [R-033](research.md#r-033-진입점-값-상수는-extratagkt가-아니라-전환-계약-파일이-갖는다)에 있다 `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ProfileLauncher.kt`
- [x] T025 [P] `ExtraTag.kt`에 키 `EXTRA_PROFILE_ENTRY_POINT`만 더한다. 이 파일은 키 전용이라 값 상수는 T024가 갖는다 `core/navigation/src/main/java/team/mino/core/navigation/activity/launcher/ExtraTag.kt`

### feature 골격 (`:feature:profile`) — 세 스토리가 공유하는 화면 자체

- [x] T026 [P] `ProfileEntryPoint`를 쓴다. Intent extra 문자열 ↔ enum 해석을 갖고, 알 수 없는 값은 `MyPage`로 읽는다([data-model.md §5](data-model.md)) `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileEntryPoint.kt`
- [x] T027 [P] enum ↔ `avatarId` 매핑을 쓴다. 선언 순서를 1부터 매기는 임시 매핑이라는 사실을 이 파일에 주석으로 남긴다([R-018](research.md#r-018-아바타-식별자--서버-계약을-따라-int-재검토됨2026-08-28)). T077이 통째로 대체한다 `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileAvatarId.kt`
- [x] T077 `ProfileAvatarId.kt`를 `ProfileAvatarMapping.kt`로 다시 쓴다. `Int` 매핑을 걷어내고 `ProfileAvatar` ↔ `MinoProfileAvatar`를 전수 `when`으로 잇는다 — `ordinal`은 목록이 어긋나도 컴파일이 통과한다([data-model.md §4](data-model.md)). `DefaultProfileAvatar`는 유지하되 값은 `ProfileAvatar.Default`에서 가져온다. 임시 `Int` 매핑은 근거였던 서버 스키마가 실재하지 않아 폐기됐다([R-037](research.md#r-037-아바타-식별자--도메인-profileavatar-enum-서버-표현은-avatarcolor-문자열)). T060에 의존하고, T109가 `image`를 nullable로 바꾼다 `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileAvatarId.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileAvatarMapping.kt`
- [x] T028 [P] `ProfileDestinations.kt`를 쓴다. `internal data class ProfileMain(val entryPoint: String) : Route`이고 `typeMap`은 없다([screen 계약 §Route](contracts/profile-screen-contract.md)) `feature/profile/src/main/java/team/mino/feature/profile/ProfileDestinations.kt`
- [x] T029 `ProfileUiState`·`ProfileIntent`·`ProfileSideEffect`를 선언한다. 필드는 [data-model.md §5](data-model.md), 인텐트·사이드이펙트 축은 [screen 계약](contracts/profile-screen-contract.md)을 따른다. T110이 파생 `displayedAvatar`를 지운다(필드는 그대로) `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileUiState.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileIntent.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileSideEffect.kt`
- [x] T030 `ProfileViewModel` 골격을 쓴다. MVI 컨테이너 배선과 `savedStateHandle.toRoute<ProfileMain>()`로 진입점 복원까지만 하고, 인텐트 처리는 US1~US3이 얹는다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T031 `ProfileAvatarGrid`를 쓴다. 4열 × 3행 고정 `Column`+`Row`이고 `LazyVerticalGrid`를 쓰지 않는다([R-026](research.md#r-026-아바타-그리드의-배치--화면이-소유하고-lazyverticalgrid를-쓰지-않는다)). Figma 노드 2314-95672 `feature/profile/src/main/java/team/mino/feature/profile/main/component/ProfileAvatarGrid.kt`
- [x] T032 `ProfileScreen`을 쓴다. stateless이며 [screen 계약 §화면 구성](contracts/profile-screen-contract.md)의 6자리를 배치한다. 상단 바와 액션 영역은 고정이고 본문만 스크롤한다([R-032](research.md#r-032-화면은-상단-바와-액션-영역을-고정하고-본문만-스크롤한다)). 자체 `Scaffold`를 열지 않는다 [010-1 프로필 설정_기본](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95662&m=dev) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt`
- [x] T033 `ProfileRoute`를 쓴다. 상태 수집과 인텐트 전달까지만 하고, 실패 통로는 T042가 얹는다 `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileRoute.kt`
- [x] T034 `ProfileShell.kt`와 `ProfileNavHost.kt`를 쓴다. `MinoScaffold` + `rememberNavController` + `TrackScreenViews`, `screen<ProfileMain>` 등록([R-011](research.md#r-011-화면-그래프--화면이-하나여도-profilenavhost를-유지한다), UX-006) `feature/profile/src/main/java/team/mino/feature/profile/ProfileShell.kt` `feature/profile/src/main/java/team/mino/feature/profile/ProfileNavHost.kt`
- [x] T035 `ProfileActivity.kt`와 매니페스트를 쓴다. extra를 읽어 시작 라우트에 싣고 셸을 호스팅한다. Activity는 `exported="false"`이다. 결과 반환은 T043이 얹는다 `feature/profile/src/main/java/team/mino/feature/profile/ProfileActivity.kt` `feature/profile/src/main/AndroidManifest.xml`
- [x] T036 `ProfileLauncherImpl`과 `ProfileNavigationModule`을 쓴다([launcher 계약 §구현](contracts/profile-launcher-contract.md)) `feature/profile/src/main/java/team/mino/feature/profile/di/ProfileLauncherImpl.kt` `feature/profile/src/main/java/team/mino/feature/profile/di/ProfileNavigationModule.kt`

---

## 3단계: US1 - 온보딩에서 프로필을 처음 만든다

**목표**: 프로필이 없는 사용자가 온보딩 진입에서 닉네임과 아바타를 정해 저장하고, 호출자가 다음 온보딩 스텝으로 넘어갈 근거(`RESULT_OK`)를 받는다. 뒤로가기는 노출되지 않는다.

**독립 검증**: `adb ... --es profile_entry_point onboarding`으로 열어 [quickstart.md §4-1](quickstart.md)의 1~8번(등록 경로)을 통과한다. 저장 실패·중복 저장은 눈으로 보기 어려우므로 `ProfileViewModelTest`(T038)가 그 자리를 대신한다([R-025](research.md#r-025-저장-실패-경로--통로는-지금-배선하고-발화-원천은-후속-작업에-남긴다)).

- [x] T037 [US1] [until:T040] feature 테스트용 `FakeProfileRepository`를 쓴다. `observeProfile()`에 값을 미리 채우고 `saveProfile()`이 예외를 던지게 할 수 있어야 한다. T078이 `refreshProfile()`을 더한다 `feature/profile/src/test/java/team/mino/feature/profile/fake/FakeProfileRepository.kt`
- [x] T078 [US1] [until:T081] feature 테스트용 `FakeProfileRepository`에 `refreshProfile()`을 구현한다. 갱신 호출 횟수 관측과 예외 주입을 지원한다(T079가 쓴다). T062에 의존 `feature/profile/src/test/java/team/mino/feature/profile/fake/FakeProfileRepository.kt`
- [x] T038 [US1] [until:T040] `ProfileViewModelTest`를 쓰고 실패를 확인한다 — 닉네임 입력 → 저장 활성 · 아바타 단일 선택 · 저장 성공 시 `SaveCompleted` · 저장 중 두 번째 `SaveClicked` 무시(UX-003, EC-004) · 저장 실패 시 입력값 보존(FR-012, SC-006). T079가 새 타입으로 옮긴다 `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T039 [US1] `ProfileViewModel`에 `NicknameChanged`·`AvatarSelected` 처리를 구현한다. 판정은 `ValidateNicknameUseCase`가 하고(FR-002, UX-002) 아바타는 항상 단일 선택으로 교체한다(FR-003, TS-004) `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T040 [US1] `ProfileViewModel`에 `SaveClicked` 처리를 구현한다. `isSaving` 가드 → `launchSafely` + `runCatchingDomain`으로 `SaveProfileUseCase(nickname, selectedAvatar ?: 기본 아바타의 id)` 호출 → 성공 시 `SaveCompleted`, 실패 시 `emitDomainError`, 어느 쪽이든 `isSaving=false`([에러 처리 규약](../../conventions/error_handling.md) §4, EC-002). T080이 넘기는 아바타 타입을 바꾼다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T041 [US1] `ProfileScreen`에 썸네일·그리드 선택 반영과 `저장` 활성 조건을 배선한다. 파생 값 계산은 [data-model.md §5](data-model.md)를 따르고, 비활성 버튼은 인텐트를 만들지 않는다(UX-004, EC-011) [010-2 프로필 설정_입력 완료](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95709&m=dev) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt`
- [x] T042 [US1] `ProfileRoute`에 실패 통로를 배선한다. `CollectDomainError`로 받아 `LocalSnackbarHostState`에 띄우고, 리프 → 문구 매핑을 이 파일의 `messageResOf`에 둔다. 문구는 문자열 리소스다([feature-module.md](../../architecture/feature-module.md) 4장 스켈레톤, 에러 처리 규약 §8) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileRoute.kt` `feature/profile/src/main/res/values/strings.xml`
- [x] T043 [US1] `ProfileActivity`에 결과 반환을 배선한다. `SaveCompleted`를 받아 `setResult(RESULT_OK)` 후 `finish()`한다([launcher 계약 §결과](contracts/profile-launcher-contract.md), FR-008의 이동 부분) `feature/profile/src/main/java/team/mino/feature/profile/ProfileActivity.kt`
- [x] T044 [US1] 온보딩 진입의 뒤로가기 차단을 배선한다. `ProfileScreen`은 `onBackClick = null`로 버튼을 그리지 않고(비활성이 아니라 숨김, [R-029](research.md#r-029-온보딩-진입에서-뒤로가기를-노출하지-않는다)) `ProfileRoute`는 `BackHandler(enabled = !state.isBackEnabled) {}`를 건다. 판정 기준은 `entryPoint == Onboarding`이다(FR-010, EC-001) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileRoute.kt`

---

## 4단계: US2 - 마이페이지에서 프로필을 수정한다

**목표**: 이미 프로필이 있는 사용자가 마이페이지 진입에서 같은 화면을 열어, 저장된 값으로 채워진 닉네임·아바타를 고쳐 저장하거나 저장하지 않고 돌아간다.

**독립 검증**: `adb ... --es profile_entry_point edit`으로 열어 [quickstart.md §4-2](quickstart.md)의 9·10·12·15·16·17번을 통과한다. 프리필은 T045의 단위 테스트가 Fake Repository에 값을 미리 채워 독립 검증한다.

- [x] T045 [US2] [until:T046] `ProfileViewModelTest`에 프리필 케이스를 더한다. `observeProfile()`의 첫 값이 `nickname`·`selectedAvatar`를 채우고 `isNicknameValid=true`·`isNicknameTouched=false`가 되는지 본다(FR-006, TS-008) `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T046 [US2] `ProfileViewModel`에 `observeProfile()` 구독 프리필을 구현한다. 화면이 따로 조회를 걸지 않는다([screen 계약 §Intent](contracts/profile-screen-contract.md)). 목록 밖 `avatarId`는 기본 아바타로 대체한다([data-model.md §4](data-model.md)). T081이 진입 시 갱신을 더한다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T047 [US2] 마이페이지 진입의 뒤로가기 활성을 배선한다. `ProfileScreen`이 상단 바 `onBackClick`을 노출하고, 확인 모달 없이 `finish()`하며 수정 내용을 버린다(FR-010, FR-013, EC-005) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileRoute.kt` `feature/profile/src/main/java/team/mino/feature/profile/ProfileActivity.kt`

---

## 5단계: US3 - 닉네임 입력 오류를 고치고 입력을 초기화한다

**목표**: 규칙에 맞지 않는 닉네임을 화면이 필드 안에서 알려 주고, 15자를 넘는 입력은 오류 없이 받지 않으며, `지우기`로 입력을 한 번에 되돌린다.

**독립 검증**: 진입점과 무관하게 [quickstart.md §4-1](quickstart.md)의 4·5번, §4-2의 11번, §4-5의 23~25번을 통과한다. 15자 절단 규칙은 T099의 단위 테스트가 독립 검증한다.

- [x] T048 [US3] [until:T049] `ProfileViewModelTest`에 오류 표시·지우기 케이스를 더한다 — 진입 직후 오류 미표시(TS-001) · 무효 입력 후 오류(TS-012·TS-013) · 해소(TS-014) · `지우기` 후 초기 상태 복귀(TS-015) `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T099 [US3] [until:T100] `ProfileViewModelTest`에 상한 케이스 3건을 더하고 실패를 확인한다 — ① 한글 16글자를 넣으면 `nickname`이 15자에서 멈추고 `isNicknameValid`가 참 그대로다(TS-017) ② 한글 30글자를 한 번에 넣으면 앞 15자만 반영되고 통째로 무시되지 않는다(TS-020) ③ 자른 값으로 판정한다 — 16번째 글자가 무효 문자(`민호…민1`)여도 그 글자가 잘려 나가 오류 상태가 되지 않는다. ③이 가장 놓치기 쉬운 성질이다([R-051](research.md#r-051-닉네임-15자-상한의-강제-지점--viewmodel이-자른다)) `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T049 [US3] `ProfileViewModel`에 `ClearClicked` 처리와 `isNicknameTouched` 전이를 구현한다(FR-005, TS-015) `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T100 [US3] `ProfileViewModel.changeNickname()`에 15자 절단을 구현한다(T099를 통과시킨다). `value.take(NICKNAME_MAX_LENGTH)`로 자른 뒤 자른 값으로 `nickname` 갱신과 `ValidateNicknameUseCase` 재실행을 한다([screen 계약 §Intent](contracts/profile-screen-contract.md)). 상수는 이 클래스의 `companion object`에 두고 `15`를 다른 곳에 복제하지 않는다(헌법 원칙 I). 오류 상태·안내 문구·카운터를 새로 만들지 않는다(UX-007). [`RoomFormViewModel.changeName()`](../../../feature/roomform/src/main/java/team/mino/feature/roomform/form/vm/RoomFormViewModel.kt)이 방 이름 15자에 쓰는 것과 같은 형태다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T111 [P] [US3] 닉네임 오류 문구 `한글·영문 2글자 이상을 입력해주세요.` 한 줄을 문자열 리소스에 더한다. 기존 `profile_nickname_helper`(`최대 15자까지 입력할 수 있어요.`)는 그대로 둔다. 두 문구의 역할은 [data-model.md §7](data-model.md)이 소유한다 `feature/profile/src/main/res/values/strings.xml`
- [x] T050 [US3] `ProfileScreen`에 닉네임 오류 표시를 배선한다. `MinoTextField`의 `status`·`helperText`로만 표시하고 팝업·토스트를 쓰지 않는다(FR-011, UX-001). T112가 `helperText`를 오류 사유로 가른다 [010-3 프로필 설정_입력 오류](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95754&m=dev) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt`
- [x] T051 [US3] `ProfileScreen`에 `지우기` 활성 조건을 배선한다. 닉네임이 유효하고 아바타를 골랐을 때만 활성이다(FR-005, EC-012, TS-016) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt`

---

## 마무리

**목적**: 여러 스토리에 걸친 작업. 원격 연동과 기본 아바타의 feature 배선은 세 스토리가 만든 ViewModel·화면·테스트를 함께 고치므로 여기서 닫는다. 이어서 프리뷰, 디자인 대조, 문서, quickstart의 기기 확인, 품질 게이트를 둔다.

### 원격 연동의 feature 배선 — US1의 저장과 US2의 프리필

- [x] T079 [until:T081] `ProfileViewModelTest`를 갱신하고 실패를 확인한다. 기존 케이스(T038·T045·T048이 만든 것)를 새 타입으로 옮기고 ① 마이페이지 진입 시 `refreshProfile()`이 한 번 불리는지 ② 갱신이 미등록(예외 없음)일 때 오류가 방출되지 않는지 ③ 갱신 실패 시 화면이 캐시 값으로 계속 서는지 ④ 갱신이 새 값을 캐시에 쓰면 화면이 그 값으로 다시 채워지되, 사용자가 이미 입력했거나(`isNicknameTouched`) 저장 중이면 덮어쓰지 않는지 4건을 더한다. ④가 [R-045](research.md#r-045-프리필과-갱신의-순서--캐시로-먼저-채우고-갱신이-성공하면-조건부로-한-번-더)의 가드다. 온보딩 진입이 갱신하지 않는다는 것은 진입점 단위로 고정한다([R-050](research.md#r-050-진입-시-갱신--마이페이지-진입에서만-건다)). T078에 의존 `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T080 `ProfileViewModel`의 `SaveClicked` 처리에서 넘기는 아바타 타입을 바꾼다. `selectedAvatar ?: 기본 아바타`를 `ProfileAvatar`로 옮겨 넘기고, `isSaving` 가드·`launchSafely`·`runCatchingDomain` 배선은 그대로 둔다(미리 뚫어 둔 실패 통로가 이제 실제로 발화한다). T114가 기본값의 출처를 도메인으로 옮긴다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`
- [x] T081 `ProfileViewModel`에 마이페이지 진입 시 `refreshProfile()` 호출과 갱신 성공 시 조건부 재프리필을 배선한다(T079를 통과시킨다). `launchSafely` + `runCatchingDomain`으로 감싸고 별도 로딩 상태를 두지 않는다([data-model.md §5](data-model.md), [screen 계약 §Intent](contracts/profile-screen-contract.md)). 기존 `prefill()`이 `observeProfile().first()`라 갱신된 값이 저절로 들어오지 않으므로, 갱신이 성공하면 `isNicknameTouched == false && !isSaving`일 때만 한 번 더 채운다([R-045](research.md#r-045-프리필과-갱신의-순서--캐시로-먼저-채우고-갱신이-성공하면-조건부로-한-번-더)). 흐름을 계속 구독하지는 않는다. T080과 같은 파일이라 순차 처리한다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`

### 기본 아바타의 feature 배선 — US1의 썸네일·저장, US2의 프리필, US3의 안내 문구

T109 → T110 → T113 → {T112, T114}는 도중에 빌드가 서지 않으므로 한 사람이 이어서 처리한다.

- [x] T109 `ProfileAvatarMapping`의 `image` 반환 타입을 `MinoProfileAvatar?`로 바꾸고 기본 아바타만 `null`로 보낸다. 전수 `when`을 13항목으로 채우고 반대 방향(`profileAvatar`)은 12항목 그대로 둔다. `DefaultProfileAvatar` 상수를 지워 기본값의 단일 출처를 `ProfileAvatar.Default` 하나로 모은다(헌법 원칙 I, [data-model.md §4](data-model.md)). T104·T106에 의존 `feature/profile/src/main/java/team/mino/feature/profile/main/model/ProfileAvatarMapping.kt`
- [x] T110 `ProfileUiState`에서 파생 프로퍼티 `displayedAvatar`를 지운다. 썸네일 값을 화면이 계산하지 않고 컴포넌트가 `null`을 직접 다룬다([data-model.md §5](data-model.md)). 필드는 하나도 바꾸지 않는다 — `selectedAvatar`의 `null`이 "고르지 않음"이라는 뜻도 그대로다. T109에 의존 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileUiState.kt`
- [x] T113 [until:T114] `ProfileViewModelTest`에 기본 아바타 케이스 2건을 더하고 실패를 확인한다 — ① 아바타를 고르지 않고 저장하면 `ProfileAvatar.Default`가 넘어가고, 그 값이 선택 12종 어느 것도 아니다(TS-023) ② 기본 아바타로 저장된 프로필을 프리필하면 `selectedAvatar`가 `null`이 되고 `isClearEnabled`가 거짓이다([R-053](research.md#r-053-기본-아바타의-자리--도메인은-13항목-디자인-시스템-팔레트는-12종-그대로)). ①은 `ProfileAvatar.Default`와만 비교하면 red를 얻지 못하므로 "12종에 속하지 않는다"를 함께 단언한다. T109에 의존 `feature/profile/src/test/java/team/mino/feature/profile/main/vm/ProfileViewModelTest.kt`
- [x] T112 `ProfileScreen`에 썸네일 nullable 전달과 안내 문구 분기를 배선한다 — ① `MinoProfileAvatarImage(avatar = state.selectedAvatar, ...)`로 그대로 넘겨 화면이 기본값을 고르지 않는다(FR-015) ② `helperText`를 `state.isNicknameErrorVisible`로 갈아 끼운다 — 참이면 오류 문구, 거짓이면 기존 helper다(FR-011, [R-054](research.md#r-054-닉네임-안내-문구--평상시와-오류를-다른-문구로-가른다)). `status` 배선과 `required = true`는 손대지 않고 새 상태 필드를 만들지 않는다. T110·T111에 의존 [010-1 프로필 설정_기본](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95662&m=dev) [010-3 프로필 설정_입력 오류](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95754&m=dev) `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt`
- [x] T114 `ProfileViewModel.save()`가 넘기는 아바타를 `current.selectedAvatar?.profileAvatar ?: ProfileAvatar.Default`로 바꾼다(T113을 통과시킨다). 기본값을 이 파일에 복제하지 않는다(헌법 원칙 I). `isSaving` 가드·`launchSafely`·`runCatchingDomain` 배선과 `prefill()`은 손대지 않는다. T100과 같은 파일이라 순차 처리한다 `feature/profile/src/main/java/team/mino/feature/profile/main/vm/ProfileViewModel.kt`

### 프리뷰와 디자인 대조

- [x] T052 [P] `ProfileScreenPreview.kt`를 쓴다. [quickstart.md §3](quickstart.md)의 4가지 상태와 진입점별 뒤로가기 2장을 `@UiModePreviews`로 둔다. T115가 갱신한다 `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreenPreview.kt`
- [x] T115 `ProfileScreenPreview.kt`를 갱신한다. [quickstart.md §3](quickstart.md)의 두 확인이 프리뷰만으로 드러나야 한다 — 진입 직후 장면의 썸네일이 그리드 12칸과 다른 그림인지(TS-022), 평상시와 오류 장면의 안내 문구가 서로 다른지(TS-025). 기존 4장에서 확인되면 장면 수를 늘리지 않는다. T112에 의존 `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreenPreview.kt`
- [x] T053 Figma 대조를 수행한다. 대상은 신설한 `MinoProfileAvatarImage`·`MinoTopNavigation`과 화면 배치이고, 절차와 토큰/실측 판정 기준은 [figma-design-fidelity.md](../../conventions/figma-design-fidelity.md)를 따른다. T086이 아바타 색 대응 한 칸을, T117이 기본 아바타 에셋과 안내 문구 자리를 더한다 [010-1 프로필 설정_기본](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95662&m=dev) [010-2 프로필 설정_입력 완료](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95709&m=dev) [010-3 프로필 설정_입력 오류](https://www.figma.com/design/5P3HE7q8MGc6yAr4rTOSZn/MU_%EB%94%94%EC%9E%90%EC%9D%B8?node-id=2314-95754&m=dev) `core/design-system/src/main/java/team/mino/core/designsystem/component/profileavatar/` `core/design-system/src/main/java/team/mino/core/designsystem/component/topnavigation/` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/`
- [x] T086 [P] `Person10` ↔ `brown` 대응을 디자인에 확인한다. 확정되면 [API 계약 §2](contracts/profile-api-contract.md)의 디자인 확인 항목을 닫고, 다른 색이면 `ProfileMapper`(T068)의 표 한 줄만 고친다. 나머지 11종은 배경 원 색이 디자인 시스템 토큰과 hex 단위로 일치해 확인이 필요 없다 — `Person10`만 대응 토큰이 없어 남은 색으로 소거 배정했다([R-044](research.md#r-044-아바타-서버-문자열--12종이-방-팔레트-12색에-1대1로-대응한다)) `docs/specs/profile/contracts/profile-api-contract.md` `core/data/src/main/java/team/mino/core/data/repository/mapper/ProfileMapper.kt`
- [x] T117 [P] [quickstart.md §6](quickstart.md)의 디자인 대조 2건을 수행한다 — ① 기본 아바타 에셋: 목록 첫 항목과 다른 그림인지, T103이 기록한 배경 hex가 디자인 시스템 회색 토큰과 맞는지 본다. 맞으면 [quickstart.md §5](quickstart.md)의 "기본 아바타 ↔ `gray` 대응이 옳은지" 항목을 닫는다 ② 안내 문구 자리: 평상시·오류 두 상태에서 위치·크기·색이 원본(2314-95662 · 2314-95761)과 같은지 본다. 오류 문구의 글자가 원본과 다른 것은 위반이 아니라 spec이 확정한 의도다([R-054](research.md#r-054-닉네임-안내-문구--평상시와-오류를-다른-문구로-가른다)). 절차는 [figma-design-fidelity.md](../../conventions/figma-design-fidelity.md)를 따른다. T103·T112에 의존 `docs/specs/profile/quickstart.md` `core/design-system/src/main/res/` `feature/profile/src/main/java/team/mino/feature/profile/main/screen/ProfileScreen.kt`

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

---

## 폐기된 작업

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

- **셋업 → 기반 → 스토리 → 마무리**의 순서다. 기반은 레이어별 묶음이며, 도메인 → 데이터 → 디자인 시스템 → 전환 계약 → feature 골격 순으로 읽는다. 데이터 묶음은 도메인의 타입(`Profile`·`ProfileAvatar`·`ProfileRepository`)을, feature 골격은 도메인·디자인 시스템·전환 계약을 읽는다. `:feature:profile`은 `:core:data`를 읽지 않는다(헌법 원칙 II).
- 기반의 뒤쪽 작업 가운데 일부는 앞 작업의 산출물을 바꾼다(T061·T065의 아바타 타입, T062의 `refreshProfile()`, T106의 13번째 항목, T088~T095의 `user` 태그 통합). 그 변경을 받는 feature 쪽 배선은 마무리의 두 묶음(T079~T081, T109~T114)이 닫으므로, 그 사이에는 `:feature:profile`의 컴파일이 서지 않는 구간이 있다.
- **US1**은 기반만 있으면 시작할 수 있고, 그것만으로 배포 가능한 증분이다. **US2**는 기기에서 프리필할 값이 있어야 하므로 US1의 저장 경로(T040)를 전제로 검증되지만, 단위 테스트(T045)는 Fake로 독립 검증된다. **US3**는 US1의 `NicknameChanged` 처리(T039)에 오류 표시와 15자 절단을 얹는다. US2와 US3은 서로 독립이다.
- 세 스토리는 `ProfileViewModel.kt`·`ProfileScreen.kt`·`ProfileViewModelTest.kt`를 함께 고치므로 나누지 않고 한 사람이 순차로 처리한다. 같은 이유로 T072·T073, T090(함수 추가와 파싱 제거), T080·T081, T109~T114는 나누지 않는다.
- T095는 T089~T094가 모두 끝난 뒤에만 한다. T096·T097은 T088~T095 이후, T102는 T100 이후, T116은 T112·T114 이후이며, 기기 확인은 실서버와 익명 세션에 의존한다. T086·T098·T085와 T058·T059 같은 문서 작업은 코드 상태에 의존하지 않는다.

---

## 마지막 확인

- [ ] FINAL 마지막 확인
