# 검증 가이드: 앱 온보딩 플로우

기대 결과의 원본은 spec의 테스트 시나리오다. 여기서는 무엇을 어떤 순서로 만들어 확인하는지만 적는다.

## 1. 선행 조건

- `splash-screen`의 구현이 들어와 있다. 기억한 초대, 참여, 메인의 안내를 거기서 만든다.
- `group-room-form`의 구현이 들어와 있다. 확인창과 스낵바, 온보딩의 뒤로가기, 만든 방을 고치는 폼을 거기서 만든다.
- 소셜 로그인이 되는 계정 둘. 하나는 프로필이 있고 하나는 없다.
- 쓸 수 있는 초대 링크와 방을 삭제해 쓸 수 없게 된 초대 링크.

## 2. 자동 검증

```bash
./gradlew :core:domain:test :core:data:testQaDebugUnitTest \
  :feature:onboarding:testDebugUnitTest :feature:login:testDebugUnitTest
./gradlew :app:assembleQaDebug
```

| 대상 | 덮을 것 |
|---|---|
| `ResolveOnboardingStepUseCase` | [onboarding-progress.md](./contracts/onboarding-progress.md) §2의 표 전체 |
| `ConfirmLoginProfileUseCase` | 프로필 있음, 없음(지운 뒤 다시 적음), 확인 실패(아무것도 적지 않음) |
| `OnboardingFlowViewModel` | [onboarding-flow-ui.md](./contracts/onboarding-flow-ui.md) §2의 시작, 전이, 참여, 마치기 표 전체. 기록이 화면보다 먼저인 것, 연달아 누른 것, 되살아났을 때 위임 화면을 다시 열지 않는 것 |
| `SessionManager` | 로그아웃과 탈퇴는 초대를 지운다. 만료와 로그인에 따른 교체는 남긴다 |

## 3. 준비

```bash
adb shell pm clear com.mino.gguk.qa                     # 처음 설치한 상태
adb shell am kill com.mino.gguk.qa                      # 백그라운드에 있는 앱을 시스템이 종료한 상태
adb shell am force-stop com.mino.gguk.qa                # 앱을 끈 상태
adb shell am start -a android.intent.action.VIEW -d "https://gguk.org/r/<코드>" com.mino.gguk.qa
```

## 4. 직접 확인

| # | 하는 일 | 확인할 시나리오 |
|---|---|---|
| 1 | 프로필이 없는 계정으로 로그인해 방을 만들고 끝까지 간다 | TS-001~TS-007, TS-015~TS-023, TS-024~TS-033 |
| 2 | 둘러보기로 시작해 끝까지 간다 | TS-047 |
| 3 | 첫 공동방 생성과 튜토리얼을 건너뛴다 | TS-011~TS-014 |
| 4 | 친구 초대에서 뒤로 가 방을 고친다. 다시 뒤로 가 건너뛴다 | TS-040, TS-041, TS-065, EC-023 |
| 5 | 튜토리얼에서 시스템 뒤로가기를 누른다. 1~4단계에서 5초 넘게 머문다 | TS-034, TS-035, TS-042 |
| 6 | 각 단계에서 앱을 끄고 다시 켠다. 이어서 `am kill`로도 해 본다 | TS-037~TS-039, TS-043, TS-044, EC-019 |
| 7 | 둘러보기의 프로필 설정에서 두 계정으로 각각 로그인한다 | TS-046, TS-048 |
| 8 | 초대로 처음 가입한다. 참여한 뒤 앱을 껐다 켠다 | TS-050~TS-055 |
| 9 | 쓸 수 없는 초대로 처음 가입한다 | TS-060, TS-061 |
| 10 | 프로필을 저장하기 직전에 네트워크를 느리게 하거나, 저장된 뒤 끊는다. [다시 시도]와 [나중에 하기]를 각각 누른다 | TS-062, TS-064, TS-066, TS-067 |
| 11 | 첫 공동방 생성에서 멈춘 채 초대를 남기고 앱 아이콘으로 켠다 | TS-071~TS-073 |
| 12 | 첫 공동방 생성에서 멈춘 채 초대 링크를 누른다. 쓸 수 있는 초대, 방이 삭제된 초대, 서버가 참여에 5xx로 답하는 경우를 앱이 꺼진 상태와 온보딩 화면이 떠 있는 상태에서 각각 해 본다. 방이 삭제된 초대로 튜토리얼에 들어간 뒤에는 앱을 껐다 켠다. 메인 탭이 아니라 튜토리얼 1단계가 열려야 한다 | EC-028, TS-044, TS-074, TS-075 |
| 13 | 초대를 미룬 뒤 로그아웃하거나 탈퇴하고 다시 로그인한다 | TS-068, TS-069 |
| 14 | 참여한 뒤 튜토리얼을 보는 사이 다른 기기에서 그 방을 지운다 | EC-025 |

프로필 저장과 다음 단계 기록 사이에 꺼진 경우(EC-034)는 손으로 때를 맞추기 어렵다. 유닛 테스트로 확인한다.
