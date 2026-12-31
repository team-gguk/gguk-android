package team.mino.core.domain.model

/**
 * 프로필을 저장하는 방식.
 *
 * 캐시에 프로필이 있는지로 유추하지 않는다. 화면을 연 경로가 정한다 —
 * `docs/specs/profile/contracts/profile-repository-contract.md`.
 */
enum class ProfileSaveMode {
    /** 프로필을 처음 만든다. 온보딩에서 쓴다. */
    Register,

    /** 이미 있는 프로필을 고친다. 마이페이지에서 쓴다. */
    Update,
}
