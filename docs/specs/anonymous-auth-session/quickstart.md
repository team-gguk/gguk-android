# 검증 절차: 인증 세션

계약은 [contracts/](./contracts/), 저장 값은 [data-model.md](./data-model.md)를 본다.

## 1. 자동 검증

```bash
./gradlew :core:data:testQaDebugUnitTest :app:testQaDebugUnitTest \
  :feature:splash:testDebugUnitTest :feature:login:testDebugUnitTest \
  :feature:sharereceiver:testDebugUnitTest :feature:room:testDebugUnitTest
./gradlew :app:assembleQaDebug
```

| 대상 | 확인할 것 | 시나리오 |
|---|---|---|
| `SessionManager` 발급 | 동시 호출에도 발급 1회, 세션이 있으면 0회 | TS-001 · TS-003 · TS-004 |
| `SessionManager` 갱신 | 동시 401에도 갱신 1회, 연결 실패 때 1회만 더, 최종 거부만 세션 종료 | TS-024 · TS-025 · TS-027 |
| `SessionManager` 이어받기 | 연결 실패 때 예전 세션 유지와 새 발급 0회, 저장 뒤 `signOut`, 최종 거부 판정 | TS-030 ~ TS-032 |
| `SessionManager` 교체·종료 | 로그인 실패 때 세션 유지, 로그아웃 전달 실패 때 유지, 캐시를 먼저 지움, 기억한 초대는 로그아웃과 탈퇴에서만 먼저 지움, 취소돼도 저장 | TS-033 ~ TS-037 · [`onboarding-flow`](../onboarding-flow/spec.md) FR-030 |
| `SessionStore` | 다시 열어도 같은 세션, 일부 키만 있으면 세션 없음 | TS-008 · EC-019 |
| 첨부 플러그인 | A-1 ~ A-8. `USER_NOT_REGISTERED` 본문을 호출자가 다시 읽을 수 있음 | TS-013 · TS-014 · TS-016 · TS-017 · TS-038 |
| 인증 클라이언트 | 로그에 토큰이 남지 않음 | [R-021](./research.md) |
| `SessionGuard` | 필요한 화면에서만 이동, 한 번만, 백그라운드에서는 다음 표시 때 | EC-012 · EC-013 |
| 스플래시·로그인·공유 수신 | 호출자 조건 S-1 ~ S-6 | TS-002 · TS-005 · TS-018 · TS-020 · TS-023 · TS-026 · TS-039 |

## 2. 기기 검증

선행 조건: QA 빌드, QA 서버, 업데이트 검증용으로 로그인 도입 전 버전의 QA APK.

| # | 절차 | 기대 |
|---|---|---|
| V-1 | 새로 설치하고 실행한 뒤 로그인 화면에서 앱을 끈다 | `/auth/guest` 요청이 없다 (SC-013) |
| V-2 | 둘러보기를 연달아 누른다 | 발급 요청 1회, 다음 화면으로 간다 |
| V-3 | 기내 모드로 다시 실행한다 | 로그인 화면으로 가지 않는다 (SC-001 · SC-015) |
| V-4 | 예전 버전에서 장소를 저장하고 업데이트한다 | 로그인 화면 없이 예전 장소가 보인다 (SC-014) |
| V-5 | V-4를 기내 모드로 실행했다가 연결을 켠다 | 스플래시에서 알리고, 누르지 않아도 이어진다 |
| V-6 | 30분 넘게 둔 뒤 여러 탭을 오간다 | 실패 없이 보인다 (SC-007) |
| V-7 | 서버에서 세션을 폐기하고 방을 연다 | 로그인 화면으로 한 번 이동하고 이유를 안내한다. 뒤로가기로 돌아가지 않는다 |
| V-8 | V-7을 앱이 백그라운드일 때 한 뒤 최근 앱에서 연다 | V-7과 같다 |
| V-9 | 비회원으로 `adb shell bmgr backupnow com.mino.gguk.qa`, 재설치, 복원한다 | 이전 세션이 살아나지 않는다 (SC-008) |
| V-10 | `grep -rE "AnonymousAuth\|EnsureAnonymousSession\|signInAnonymously" --include="*.kt" .` | 결과가 없다 (FR-015) |

로그인·로그아웃·탈퇴의 화면 검증은 `login`과 `account-management`가 맡는다.

## 3. 앱에서 확인할 수 없는 것

- 서버의 토큰 검증(TS-015)과 유지 기간(TS-019).
- 갱신 응답을 잃고 60초가 지난 경우. 서버의 규칙상 세션이 폐기된다([R-024](./research.md)).
