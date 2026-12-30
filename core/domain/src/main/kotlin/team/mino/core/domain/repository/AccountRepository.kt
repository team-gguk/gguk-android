package team.mino.core.domain.repository

import team.mino.core.domain.model.LinkLoginMethodResult
import team.mino.core.domain.model.LoginMethod
import team.mino.core.domain.model.SocialCredential

/**
 * 현재 계정에 연결된 로그인 수단을 읽고 바꾼다.
 *
 * 함수별 동작, 실패, 호출자가 지킬 조건은
 * `docs/specs/account-management/contracts/account-repository.md`가 소유한다.
 */
interface AccountRepository {
    suspend fun getLoginMethods(): List<LoginMethod>

    suspend fun link(credential: SocialCredential): LinkLoginMethodResult

    suspend fun unlink(method: LoginMethod)
}
