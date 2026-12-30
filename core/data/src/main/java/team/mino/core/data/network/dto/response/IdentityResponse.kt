package team.mino.core.data.network.dto.response

import kotlinx.serialization.Serializable

/**
 * 계정에 연결된 로그인 수단 하나. 계약은 `docs/specs/account-management/contracts/identities-api.md`가 소유한다.
 *
 * 서버가 종류를 늘려도 조회가 실패하지 않도록 [provider]를 문자열로 받는다. 모르는 값의 처리는 매퍼가 정한다.
 */
@Serializable
internal data class IdentityResponse(
    val provider: String,
    val linkedAt: String,
)

/** 로그인 수단 추가의 응답을 상태 코드와 `errorCode`로 가른 결과. 본문이 아니므로 직렬화하지 않는다. */
internal enum class LinkIdentityResult { LINKED, PROVIDER_ALREADY_LINKED, IDENTITY_ALREADY_LINKED }
