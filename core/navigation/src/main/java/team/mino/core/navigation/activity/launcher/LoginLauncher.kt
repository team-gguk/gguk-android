package team.mino.core.navigation.activity.launcher

import team.mino.core.navigation.activity.ActivityLauncher

/**
 * 첫 로그인 화면. 세션을 확보하면 `RESULT_OK`로 닫힌다.
 *
 * 다음 행선지(온보딩·메인)는 이 화면이 정하지 않는다 — 결과를 받은 호출자가 정한다. 로그인 화면은
 * 스플래시 말고도 세션 만료·마이페이지 권유 등에서 열리고, 그때마다 이어갈 곳이 다르기 때문이다.
 */
interface LoginLauncher : ActivityLauncher
