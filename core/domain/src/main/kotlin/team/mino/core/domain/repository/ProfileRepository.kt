package team.mino.core.domain.repository

import kotlinx.coroutines.flow.Flow
import team.mino.core.domain.model.Profile

/**
 * 프로필을 읽고 쓰는 계약. 원천은 서버이고 로컬 저장소는 캐시다.
 *
 * [refreshProfile]·[registerProfile]·[updateProfile] 모두 값을 돌려주지 않는다 — 결과를 읽는 원천은 [observeProfile] 하나다.
 *
 * 등록과 수정 가운데 무엇을 부를지는 호출하는 쪽이 정한다. 캐시에 프로필이 있는지로 고르지 않는다.
 */
interface ProfileRepository {
    /**
     * 캐시된 프로필을 흘린다. 캐시가 비어 있으면 `null`을 흘리며, 값이 바뀔 때마다 새 값을 흘린다.
     *
     * 도메인 실패를 정의하지 않는다 — 이 흐름은 오류로 끝나지 않는다.
     */
    fun observeProfile(): Flow<Profile?>

    /**
     * 서버에서 프로필을 받아 캐시를 맞춘다.
     *
     * **미등록은 실패가 아니다.** 서버에 아직 사용자가 없으면 캐시를 비우고 정상 종료한다 — 프로필이 없다는 것도 서버가
     * 확인해 준 답이므로, 확인하지 못한 실패와 섞지 않는다.
     *
     * 네트워크 단절과 미등록이 아닌 HTTP 실패는 `MinoDomainException`으로 던지고, 취소는 그대로 전파한다.
     */
    suspend fun refreshProfile()

    /**
     * 프로필을 처음 만든다. 닉네임과 아바타는 항상 함께 나가며, 둘 중 하나만 반영된 중간 상태는 관측되지 않는다.
     *
     * **이미 있음은 실패가 아니다.** 등록이 서버에 반영됐는데 응답을 받지 못하면 다시 시도할 때 만나는 정상 경로이므로,
     * 같은 값으로 수정해 저장을 마친다.
     *
     * **원격 성공 → 캐시 갱신 순서다.** 캐시에는 보낸 값이 아니라 응답의 값을 쓴다. 원격이 실패하면 캐시를 건드리지
     * 않는다 — 저장이 실패했는데 캐시가 바뀌면 화면을 다시 열었을 때 저장되지 않은 값이 프리필된다.
     *
     * 저장에 실패하면 `MinoDomainException`으로 던지고 취소는 그대로 전파한다.
     */
    suspend fun registerProfile(profile: Profile)

    /**
     * 이미 있는 프로필을 수정한다. 함께 나가는 값, 캐시 갱신의 순서, 실패의 처리는 [registerProfile]과 같다.
     */
    suspend fun updateProfile(profile: Profile)

    /**
     * 서버가 발급한 내 user id. [Profile]은 이 값을 담지 않는다(어느 요구사항도 쓰지 않아 도메인에 올리지
     * 않기로 한 결정) — 방장 판정처럼 서버 리소스의 소유자 id와 직접 비교해야 하는 소비처만 이 함수를 쓴다.
     *
     * Firebase 익명 로그인 uid와는 다른 식별자 체계다 — 서버 리소스(`Room.ownerId` 등)는 이 값으로만
     * 비교해야 한다.
     *
     * 미등록이면 `null`이다. 그 밖의 실패는 `MinoDomainException`으로 던지고 취소는 그대로 전파한다.
     */
    suspend fun currentUserId(): String?
}
