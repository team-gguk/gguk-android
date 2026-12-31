package team.mino.core.data.network.dto.request

import kotlinx.serialization.Serializable

/**
 * 유저 등록(`POST /api/v1/users`)·프로필 수정(`PATCH /api/v1/users/me`) 요청.
 *
 * 두 엔드포인트가 같은 타입을 쓴다. `PATCH`는 서버 스키마상 모든 필드가 선택이지만 **이 앱은 언제나 두 값을
 * 함께 보낸다** — 화면이 닉네임과 아바타를 한 폼으로 다루고, 부분 전송은 "아바타를 안 골랐다"와
 * "아바타를 건드리지 않았다"를 구분하지 못한다. 두 요청이 갈라지면 그때 타입을 나눈다.
 *
 * [nickname]은 도메인이 정규화하고 문자와 길이(2~15자)까지 판정한 값이다(`docs/specs/profile/research.md` R-060).
 * 그래도 서버가 거절할 수 있다. 도메인은 한글 자모·숫자·내부 공백도 받는데(FR-002) 서버 스키마는 아직 완성형
 * 한글과 영문만 받기 때문이다. 그때는 `400`이 오고 저장 실패로 다룬다(`docs/specs/profile/spec.md` EC-014).
 *
 * 계약은 `docs/specs/profile/contracts/profile-api-contract.md` §1이, 서버와 닉네임 규칙이 어긋나는 지점은
 * 같은 문서 §2가 소유한다.
 */
@Serializable
internal data class ProfileRequest(
    val nickname: String,
    val avatar: AvatarRequest,
)

/**
 * 요청이 싣는 아바타 표현. 서버는 아바타를 색 하나로만 표현한다.
 *
 * [color]는 서버가 정한 색 식별자 문자열이다. 도메인 `ProfileAvatar`와의 대응은 `ProfileMapper`만 안다 —
 * DTO는 도메인 타입을 알지 못하며, 값 목록도 여기에 두지 않는다.
 */
@Serializable
internal data class AvatarRequest(
    val color: String,
)
