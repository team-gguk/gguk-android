package team.mino.core.domain.model

/** 계정에 연결된 로그인 수단. [APPLE]처럼 이 앱에서 새로 연결할 수 없는 수단도 있어 [SocialLoginProvider]와 따로 둔다. */
enum class LoginMethod { KAKAO, GOOGLE, APPLE }

enum class LinkLoginMethodResult { LINKED, ALREADY_LINKED, USED_BY_OTHER_ACCOUNT }
