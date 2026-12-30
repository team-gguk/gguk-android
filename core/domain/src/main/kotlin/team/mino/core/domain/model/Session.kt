package team.mino.core.domain.model

/** 앱의 세션 상태. 전이는 `docs/specs/anonymous-auth-session/data-model.md` §3이 소유한다. */
sealed interface SessionState {
    /** 세션이 없다. 로그인이나 둘러보기가 필요하다. */
    data object None : SessionState

    /** 이어받지 않은 예전 세션이 남아 있다. 이어받기 전에는 새 세션을 만들지 않는다. */
    data object LegacyPending : SessionState

    /**
     * 쓸 수 있는 세션이 있다.
     *
     * [id]는 세션이 발급되거나 교체될 때 앱이 만드는 값이다. 갱신으로는 바뀌지 않으며 서버의 사용자 식별자가 아니다.
     */
    data class Active(
        val type: SessionType,
        val id: String,
    ) : SessionState
}

enum class SessionType { GUEST, MEMBER }

/** 세션이 끝난 이유. 로그인 화면이 한 번 안내하고 비운다. */
enum class SessionEndReason { GUEST_EXPIRED, MEMBER_EXPIRED, LOGGED_OUT, WITHDRAWN }

/** 소셜 로그인 제공자가 발급한 신원 증명. */
data class SocialCredential(
    val provider: SocialLoginProvider,
    val idToken: String,
) {
    /** 로그나 오류 기록에 [idToken]이 남지 않게 가린다. */
    override fun toString(): String = "SocialCredential(provider=$provider, idToken=***)"
}

enum class SocialLoginProvider { GOOGLE, KAKAO }
