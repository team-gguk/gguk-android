package team.mino.core.domain.model

data class LoginResult(
    val accountKind: LoginAccountKind,
)

/** 로그인한 계정의 구분. 판정 기준은 `docs/specs/login/research.md` R-006이 소유한다. */
enum class LoginAccountKind { NEW, EXISTING, UNKNOWN }
