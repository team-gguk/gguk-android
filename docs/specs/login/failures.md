# 실패 기록: login

구현 단계의 실패를 CLI가 덧붙인다. 지우거나 고치지 않는다.

## 2026-12-29 · T008 · 디자인 · 치유됨

- **증상**: TOP_GAP_WEIGHT 130에 상태바 높이가 들어가 워드마크가 약 27dp 아래로 내려간다
- **시도**:
    1. innerPadding이 이미 적용되므로 상태바를 뺀 76으로 바꾸고 주석을 맞춘다 → 실패
    2. headline1Medium.copy에 letterSpacing = 0.0057.em을 더한다 → 통과
- **파일**: `feature/login/src/main/java/team/mino/feature/login/LoginActivity.kt`, `feature/login/src/main/java/team/mino/feature/login/LoginDestinations.kt`, `feature/login/src/main/java/team/mino/feature/login/LoginNavHost.kt`, `feature/login/src/main/java/team/mino/feature/login/LoginShell.kt`, `feature/login/src/main/java/team/mino/feature/login/main/component/LoginDialog.kt`, `feature/login/src/main/java/team/mino/feature/login/main/model/LoginEntry.kt`, `feature/login/src/main/java/team/mino/feature/login/main/screen/LoginRoute.kt`, `feature/login/src/main/java/team/mino/feature/login/main/screen/LoginScreen.kt`, `feature/login/src/main/java/team/mino/feature/login/main/screen/LoginScreenPreview.kt`, `feature/login/src/main/java/team/mino/feature/login/main/vm/LoginIntent.kt`, `feature/login/src/main/java/team/mino/feature/login/main/vm/LoginSideEffect.kt`, `feature/login/src/main/java/team/mino/feature/login/main/vm/LoginUiState.kt`, `feature/login/src/main/java/team/mino/feature/login/main/vm/LoginViewModel.kt`, `feature/login/src/main/res/values/strings.xml`

## 2026-12-29 · T008 · 디자인 · 마지막 확인에서 남음

- **증상**: 로그인 화면의 워드마크와 일러스트 webp에 알파가 없어 흰 상자로 보인다
- **시도**:
    1. innerPadding이 이미 적용되므로 상태바를 뺀 76으로 바꾸고 주석을 맞춘다 → 실패
    2. headline1Medium.copy에 letterSpacing = 0.0057.em을 더한다 → 통과
- **파일**: `feature/login/src/main/java/team/mino/feature/login/main/screen/LoginScreen.kt`

## 2026-12-29 · T008 · 디자인 · 치유됨

- **증상**: TOP_GAP_WEIGHT 130에 상태바 높이가 들어가 워드마크가 약 27dp 아래로 내려간다
- **시도**:
    1. innerPadding이 이미 적용되므로 상태바를 뺀 76으로 바꾸고 주석을 맞춘다 → 실패
    2. headline1Medium.copy에 letterSpacing = 0.0057.em을 더한다 → 통과
    3. webp에 알파가 없음; Figma에서 투명 배경으로 다시 내보내 같은 파일명으로 교체 → 통과
- **파일**: `feature/login/src/main/java/team/mino/feature/login/LoginActivity.kt`, `feature/login/src/main/java/team/mino/feature/login/LoginDestinations.kt`, `feature/login/src/main/java/team/mino/feature/login/LoginNavHost.kt`, `feature/login/src/main/java/team/mino/feature/login/LoginShell.kt`, `feature/login/src/main/java/team/mino/feature/login/main/component/LoginDialog.kt`, `feature/login/src/main/java/team/mino/feature/login/main/model/LoginEntry.kt`, `feature/login/src/main/java/team/mino/feature/login/main/screen/LoginRoute.kt`, `feature/login/src/main/java/team/mino/feature/login/main/screen/LoginScreen.kt`, `feature/login/src/main/java/team/mino/feature/login/main/screen/LoginScreenPreview.kt`, `feature/login/src/main/java/team/mino/feature/login/main/vm/LoginIntent.kt`, `feature/login/src/main/java/team/mino/feature/login/main/vm/LoginSideEffect.kt`, `feature/login/src/main/java/team/mino/feature/login/main/vm/LoginUiState.kt`, `feature/login/src/main/java/team/mino/feature/login/main/vm/LoginViewModel.kt`, `feature/login/src/main/res/drawable-mdpi/login_mascot.webp`, `feature/login/src/main/res/drawable-mdpi/login_wordmark.webp`, `feature/login/src/main/res/drawable-xhdpi/login_mascot.webp`, `feature/login/src/main/res/drawable-xhdpi/login_wordmark.webp`, `feature/login/src/main/res/drawable-xxhdpi/login_mascot.webp`, `feature/login/src/main/res/drawable-xxhdpi/login_wordmark.webp`, `feature/login/src/main/res/values/strings.xml`
