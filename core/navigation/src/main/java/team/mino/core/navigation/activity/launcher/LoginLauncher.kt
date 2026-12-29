package team.mino.core.navigation.activity.launcher

import team.mino.core.navigation.activity.ActivityLauncher

/**
 * 로그인 화면과 로그인 시트. 쓸 수 있는 세션이 있으면 `RESULT_OK`로, 로그인하지 않았으면 `RESULT_CANCELED`로 닫힌다.
 *
 * `resultLauncher`로 열고 `withFinish`를 쓰지 않는다. 회원일 때는 [LOGIN_ENTRY_ADD_METHOD]로만 연다.
 *
 * 다음 행선지(온보딩·메인)는 이 화면이 정하지 않는다 — 결과를 받은 호출자가 정한다. 로그인 화면은
 * 스플래시 말고도 세션 만료·마이페이지 권유 등에서 열리고, 그때마다 이어갈 곳이 다르기 때문이다.
 *
 * 인자와 결과의 계약은 docs/specs/login/contracts/login-launcher.md,
 * 로그인 수단 추가는 docs/specs/account-management/contracts/login-launcher-add-method.md.
 */
interface LoginLauncher : ActivityLauncher

// EXTRA_LOGIN_ENTRY에 실리는 값. START·LEGACY_ROOM은 화면으로, 나머지는 시트로 연다.
const val LOGIN_ENTRY_START = "start"
const val LOGIN_ENTRY_LEGACY_ROOM = "legacy_room"
const val LOGIN_ENTRY_CREATE_ROOM = "create_room"
const val LOGIN_ENTRY_MY_PAGE = "my_page"
const val LOGIN_ENTRY_ONBOARDING = "onboarding"
const val LOGIN_ENTRY_ADD_METHOD = "add_method"

// EXTRA_LOGIN_RESULT_PROVIDER와 EXTRA_LOGIN_PROVIDERS에 실리는 값
const val LOGIN_PROVIDER_KAKAO = "kakao"
const val LOGIN_PROVIDER_GOOGLE = "google"

// EXTRA_LOGIN_RESULT_ACCOUNT_KIND에 실리는 값
const val LOGIN_ACCOUNT_KIND_NEW = "new"
const val LOGIN_ACCOUNT_KIND_EXISTING = "existing"
const val LOGIN_ACCOUNT_KIND_UNKNOWN = "unknown"
