# 프로필 등록의 `409`를 저장 실패로 다뤄, 응답을 받지 못한 사용자가 온보딩에서 나갈 수 없었다

- **상태**: Resolved
- **발생일자**: 2026-12-30
- **작성자**: Jaesung Lee
- **관련 ADR**: 없음 — ADR이 아니라 [프로필 research](../specs/profile/research.md)의 R-038에 기록된 결정이다
- **관련 커밋/PR**: 원본 구현 `361b3276`(프로필 서버 연동 데이터 레이어), 복구 경로를 없앤 변경 `08262330`(온보딩 진입의 중복 프로필 조회 제거). 이번 수정은 이슈 #343 브랜치(`feature/343-profile-spec/base`)의 커밋 예정 변경

## 무엇을 시도했는가

R-038은 저장할 때 부를 API를 기기의 캐시로 골랐다. 캐시에 프로필이 없으면 `POST /api/v1/users`(등록), 있으면 `PATCH /api/v1/users/me`(수정)다. 등록이 `409 USER_ALREADY_REGISTERED`를 받으면 저장 실패로 안내하고 `PATCH`로 갈아타지 않기로 했다. 사용자가 화면을 다시 열면 `refreshProfile()`이 캐시를 채워 다음 저장은 `PATCH`로 나간다는 것이 근거였다.

## 무엇이 잘못됐는가

온보딩에는 그 복구 경로가 없었다.

- 온보딩의 프로필 화면은 저장에 성공해야 넘어가므로 사용자가 화면을 닫고 다시 열 수 없다.
- 같은 날 들어간 `08262330`이 온보딩 진입의 갱신을 뺐다(`ProfileEntryPoint.needsRefresh`). 그 뒤로 이 화면에서는 캐시를 채울 계기가 없다.

그래서 서버가 등록을 마쳤는데 응답만 끊기면, 앱은 실패를 안내하고 사용자가 다시 저장할 때마다 `409`를 받는다. 앱을 다시 켜기 전에는 나갈 수 없고, 화면은 그 방법을 알려 주지 않는다. 실패한 뒤 다시 저장할 수 있어야 한다는 spec의 FR-012를 어긴다.

## 어떻게 발견했는가

spec 2.x와 서버 API 문서를 기준으로 프로필 설계를 다시 쓰면서 `POST`의 `409`가 언제 오는지 따지다가 발견했다. 실제 사용자에게서 보고된 사례는 아니다.

## 무엇으로 대체했는가

- 등록과 수정은 캐시가 아니라 화면을 연 경로로 정한다(R-057). `ProfileRepository.saveProfile()`을 `registerProfile()`과 `updateProfile()`로 나눴다.
- 등록이 `409`면 실패로 알리지 않고, 지금 입력한 값으로 `PATCH`를 이어 부른다(R-058). 기각한 대안과 안전한 이유는 R-058에 있다.

변경 파일: [`UserRemoteDataSourceImpl.kt`](../../core/data/src/main/java/team/mino/core/data/datasource/UserRemoteDataSourceImpl.kt), [`ProfileRepositoryImpl.kt`](../../core/data/src/main/java/team/mino/core/data/repository/ProfileRepositoryImpl.kt)

한 화면의 복구 경로가 다른 화면의 동작에 기대고 있으면, 그 동작을 바꾸는 최적화가 복구 경로를 소리 없이 없앤다. 재시도로 풀리는 실패인지는 사용자가 있는 그 화면 안에서 확인해야 한다.
