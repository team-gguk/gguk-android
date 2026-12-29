# 검증 절차: 로그인

## 1. 선행 조건 (콘솔)

QA(`com.mino.gguk.qa`)와 운영(`com.mino.gguk`)에 모두 한다. 팀원의 debug, QA 배포, Play 앱 서명은 서명이 각각 다르다.

- **카카오 디벨로퍼스**: 네이티브 앱 키, 카카오 로그인 활성화, OpenID Connect 활성화, 패키지명과 서명별 키 해시 등록
- **Google Cloud**: 웹 클라이언트 ID, 패키지명과 SHA-1별 Android 클라이언트, 동의 화면
- **서버**: 위 카카오 앱 키와 구글 웹 클라이언트 ID로 발급된 ID 토큰을 받아들이는지 확인
- **로컬과 CI**: `KAKAO_NATIVE_APP_KEY_QA`, `KAKAO_NATIVE_APP_KEY_PROD`, `GOOGLE_WEB_CLIENT_ID`를 `local.properties`와 GitHub Secret에 넣는다

## 2. 자동 검증

```bash
./gradlew :feature:login:testDebugUnitTest :feature:splash:testDebugUnitTest \
  :feature:onboarding:testDebugUnitTest :feature:profile:testDebugUnitTest \
  :feature:roomform:testDebugUnitTest :feature:room:testDebugUnitTest \
  :feature:home:testDebugUnitTest :feature:mypage:testDebugUnitTest \
  :feature:notifications:testDebugUnitTest
./gradlew :app:assembleQaDebug :app:assembleQaRelease
```

## 3. 기기 검증

| # | 절차 | 기대 |
|---|---|---|
| V-1 | 카카오와 구글로 각각 처음 로그인한다 | 프로필 설정으로 간다 (TS-002) |
| V-2 | V-1을 마치고 재설치한 뒤 같은 계정으로 로그인한다 | 온보딩 없이 홈으로 간다 (TS-003) |
| V-3 | 카카오톡이 없는 기기에서 카카오 로그인을 누른다 | 웹 인증이 열린다 (EC-001) |
| V-4 | 인증 화면에서 뒤로 간다 | 안내 없이 돌아온다 (EC-007) |
| V-5 | 인증 화면이 떠 있을 때 프로세스를 죽이고 인증을 마친다 | 앱이 죽지 않는다 |
| V-6 | 비회원으로 장소를 저장하고 기존 회원으로 로그인한다 | 양쪽 장소가 모두 보인다 (TS-025) |
| V-7 | 비회원으로 온보딩을 끝까지 진행한다 | 공동방 폼과 로그인 시트가 뜨지 않는다 |
| V-8 | 비회원으로 공동방 만들기 진입점을 모두 누른다 | 폼보다 시트가 먼저 뜨고, 로그인하면 폼이 열린다 (TS-015, TS-016) |
| V-9 | 초대 링크로 들어와 둘러보기, 로그인을 각각 고른다 | 둘러보기는 방에 참여하지 않는다. 로그인은 그 방으로 이어진다 (TS-004, TS-005, TS-010 ~ TS-012) |
| V-10 | release 빌드로 V-1을 한다 | R8 뒤에도 로그인된다 |
