package team.mino.core.data.network.dto.request

import kotlinx.serialization.Serializable

/**
 * `PUT /api/v1/users/me/push-token`의 본문 — `docs/specs/push-notification/contracts/push-token-api.md` §1.
 *
 * `encodeDefaults = false`라 기본값과 같은 필드는 본문에서 빠진다. [appVersion]은 값이 없을 때 빠져야 해서
 * 기본값을 두고, [platform]은 언제나 실려야 해서 두지 않는다.
 */
@Serializable
internal data class PushTokenRequest(
    val token: String,
    val platform: String,
    val appVersion: String? = null,
)
