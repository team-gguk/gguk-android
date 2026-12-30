# 검증 가이드: 프로필 설정 및 수정

시나리오의 기대 결과는 [spec](./spec.md)의 테스트 시나리오가 정한다. 여기에는 실행 방법과 확인 순서만 적는다.

## 선행 조건

- JDK 21과 Android SDK, 네트워크가 되는 기기나 에뮬레이터.
- 소셜 로그인을 확인하려면 [login 검증 가이드](../login/quickstart.md)의 키 설정.
- 계정 두 개. 꾹 프로필이 있는 소셜 계정 하나와 처음 쓰는 소셜 계정 하나.

## 1. 단위 테스트와 빌드

```bash
./gradlew :core:domain:test :core:data:testQaDebugUnitTest
./gradlew :feature:profile:testDebugUnitTest :feature:mypage:testDebugUnitTest
./gradlew :feature:onboarding:testDebugUnitTest :feature:login:testQaDebugUnitTest :feature:room:testDebugUnitTest
./gradlew :app:assembleQaDebug
```

셋째 줄은 `ProfileRepository`의 표면이 바뀐 영향을 확인한다. 모두 통과해야 한다.

## 2. 서버 계약 재확인

```bash
sh "$(git rev-parse --show-toplevel)/.sdd-android/bin/sdd-android" openapi show J4_register J4_getMe J4_updateMe
```

오퍼레이션 ID는 서버가 배포되면 바뀔 수 있다. 없다고 나오면 `"POST /api/v1/users"`처럼 경로로 부른다. [API 계약](./contracts/profile-api-contract.md) §2의 닉네임 `pattern`이 넓어졌는지 본다. 넓어지기 전에는 `ㄱㄱ`, `abc1`, `12`, `민 호`의 **저장**이 실패하는 것이 맞고, 화면의 판정만 확인한다.

## 3. 화면 (프리뷰)

온보딩 비회원, 온보딩 회원, 마이페이지, 닉네임 오류, 저장 진행 중, 취소 확인창을 [화면 계약](./contracts/profile-screen-contract.md) §6과 spec의 Figma 링크에 대조한다. 선택한 아바타의 테두리는 온보딩과 마이페이지에서 같아야 한다.

## 4. 기기

| 순서 | 할 일 | 확인할 시나리오 |
|---|---|---|
| 1 | 앱 데이터를 지우고 둘러보기로 시작한다 | TS-001, TS-022, TS-032 |
| 2 | 입력한 뒤 시스템 뒤로가기를 누르고 앱으로 돌아온다 | TS-028, EC-001 |
| 3 | 입력한 뒤 앱을 종료하고 다시 켠다 | TS-029 |
| 4 | 로그인 시트를 네 가지 방법으로 닫는다 | TS-034 |
| 5 | 비행기 모드에서 저장하고, 연결한 뒤 다시 저장한다 | TS-006, TS-026 |
| 6 | 데이터를 지우고 처음 쓰는 소셜 계정으로 로그인해 저장한다 | TS-005, TS-036 |
| 7 | 데이터를 지우고 프로필 설정에서 프로필이 있는 계정으로 로그인한다 | TS-037 |
| 8 | 초대 링크로 들어와 6과 7을 되풀이한다 | TS-027, TS-038 |
| 9 | 마이페이지에서 고치고, 되돌리고, 뒤로 나간다 | TS-008, TS-009, TS-030, TS-031 |
| 10 | 마이페이지에서 고쳐 저장하고, 내 코멘트가 있는 장소 상세를 연다 | TS-010, TS-011 |
| 11 | TalkBack을 켜고 아바타 목록을 훑는다 | TS-019 |
| 12 | 느린 네트워크로 저장하면서 `저장`, `지우기`, 로그인, 뒤로가기를 누른다 | UX-003, EC-004, EC-020 |

**등록 응답을 받지 못한 경우**(R-058)는 프록시로 `POST /api/v1/users`의 응답만 끊어 확인한다. 첫 저장은 실패로 안내되고, 닉네임을 바꿔 다시 저장하면 바꾼 값으로 저장되어 다음 단계로 가야 한다. 단위 테스트가 같은 경로를 확인하므로 기기 확인은 선택이다.
