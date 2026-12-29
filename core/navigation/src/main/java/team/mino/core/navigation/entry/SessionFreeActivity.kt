package team.mino.core.navigation.entry

/**
 * 세션 없이 열어도 되는 Activity의 표시.
 *
 * 이 표시가 없는 앱의 Activity는 세션이 필요한 화면으로 본다. 세션 없이 보이면 `:app`의 `SessionGuard`가
 * 스플래시로 보낸다(docs/specs/anonymous-auth-session/research.md R-023).
 */
interface SessionFreeActivity
