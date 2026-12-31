package team.mino.core.domain.repository

/**
 * 마지막에 보던 메인 탭의 저장·조회 계약.
 *
 * 탭 이름의 뜻을 해석하지 않고 적힌 그대로 돌려준다. 값의 정의와 적는 시점은
 * `docs/specs/splash-screen/contracts/main-entry.md`의 「마지막 탭」이 소유한다.
 */
interface LastMainTabRepository {
    /** 마지막에 보던 탭. 저장한 적이 없으면 `null`이다. */
    suspend fun getLastTab(): String?

    /** 마지막에 보던 탭을 [tab]으로 덮어쓴다. */
    suspend fun setLastTab(tab: String)
}
