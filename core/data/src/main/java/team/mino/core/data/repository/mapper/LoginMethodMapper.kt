package team.mino.core.data.repository.mapper

import team.mino.core.data.network.dto.request.LinkIdentityRequest
import team.mino.core.data.network.dto.response.IdentityResponse
import team.mino.core.data.network.dto.response.LinkIdentityResult
import team.mino.core.domain.model.LinkLoginMethodResult
import team.mino.core.domain.model.LoginMethod
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.model.SocialLoginProvider
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** 연결한 순서로 옮긴다. 모르는 종류는 뺀다. */
@OptIn(ExperimentalTime::class)
internal fun List<IdentityResponse>.toDomain(): List<LoginMethod> =
    sortedBy { Instant.parse(it.linkedAt) }
        .mapNotNull { identity -> LoginMethod.entries.find { it.toServerName() == identity.provider } }

internal fun LinkIdentityResult.toDomain(): LinkLoginMethodResult =
    when (this) {
        LinkIdentityResult.LINKED -> LinkLoginMethodResult.LINKED
        LinkIdentityResult.PROVIDER_ALREADY_LINKED -> LinkLoginMethodResult.ALREADY_LINKED
        LinkIdentityResult.IDENTITY_ALREADY_LINKED -> LinkLoginMethodResult.USED_BY_OTHER_ACCOUNT
    }

internal fun SocialCredential.toLinkRequest(): LinkIdentityRequest =
    LinkIdentityRequest(
        provider =
            when (provider) {
                SocialLoginProvider.GOOGLE -> LoginMethod.GOOGLE
                SocialLoginProvider.KAKAO -> LoginMethod.KAKAO
            }.toServerName(),
        idToken = idToken,
    )

internal fun LoginMethod.toServerName(): String =
    when (this) {
        LoginMethod.KAKAO -> "kakao"
        LoginMethod.GOOGLE -> "google"
        LoginMethod.APPLE -> "apple"
    }
