package team.mino.core.navigation.activity.launcher

/*
 * feature 간 Activity 전환에 싣는 Intent extra 키 모음.
 *
 * 전환 계약(`XLauncher`)과 같은 자리에 모아두고 `EXTRA_<대상 feature>_<이름>` 형태로 짓는다.
 * 최상위 상수라 스코프가 없으므로, 접두어로 어느 feature에 전달되는 값인지 드러낸다.
 */

const val EXTRA_PROFILE_ENTRY_POINT = "profile_entry_point"

/** 온보딩의 프로필 화면에서 프로필이 있는 계정으로 로그인해 닫혔을 때 `true`. 값이 없으면 저장을 마친 것이다. */
const val EXTRA_PROFILE_RESULT_SIGNED_IN = "profile_result_signed_in"

/** 여는 맥락. `LOGIN_ENTRY_*` 중 하나이며, 없으면 [LOGIN_ENTRY_START]로 본다. */
const val EXTRA_LOGIN_ENTRY = "login_entry"

/** 초대로 들어왔는지(`Boolean`, 기본 `false`). [LOGIN_ENTRY_START]에서만 읽는다. */
const val EXTRA_LOGIN_HAS_INVITE = "login_has_invite"

/** 시트에 보일 수단. `LOGIN_PROVIDER_*`의 문자열 목록(`ArrayList<String>`)이며 [LOGIN_ENTRY_ADD_METHOD]에서만 읽는다. */
const val EXTRA_LOGIN_PROVIDERS = "login_providers"

// 로그인해서 닫힌 RESULT_OK에만 실린다. 둘러보기를 고르면 싣지 않는다.

/** `LOGIN_PROVIDER_*` 중 하나. 열렸을 때 이미 회원이면 비어 있을 수 있고, 그러면 완료 안내를 띄우지 않는다. */
const val EXTRA_LOGIN_RESULT_PROVIDER = "login_result_provider"

/** 로그인한 계정에 프로필이 있는지(`Boolean`). */
const val EXTRA_LOGIN_RESULT_HAS_PROFILE = "login_result_has_profile"

/** `LOGIN_ACCOUNT_KIND_*` 중 하나. */
const val EXTRA_LOGIN_RESULT_ACCOUNT_KIND = "login_result_account_kind"

const val EXTRA_ROOM_FORM_ROOM_ID = "room_form_room_id"
const val EXTRA_ROOM_FORM_ONBOARDING = "room_form_onboarding"
const val EXTRA_ROOM_FORM_RESULT_OUTCOME = "room_form_result_outcome"
const val EXTRA_ROOM_FORM_RESULT_ROOM_ID = "room_form_result_room_id"

/** 초대 딥링크(SYS-010)로 참여까지 끝난 방으로 바로 들어가야 할 때. */
const val EXTRA_MAIN_ROOM_ID = "main_room_id"

/** 앱을 끄기 전에 보던 탭(`String`). 없거나 모르는 값이면 홈에서 시작한다. */
const val EXTRA_MAIN_START_TAB = "main_start_tab"

/**
 * 참여할 수 없는 초대의 코드(`String`). 실려 있으면 홈 위에 참여할 수 없다는 안내를 띄우고 그 초대를 지운다.
 * 지울 코드가 없으면 빈 문자열을 싣고, 그때는 안내만 띄운다.
 */
const val EXTRA_MAIN_UNAVAILABLE_INVITE_CODE = "main_unavailable_invite_code"

/** 온보딩의 프로필 저장이 끝나는 시점에 이 코드로 자동 참여해야 할 때. */
const val EXTRA_ONBOARDING_INVITE_CODE = "onboarding_invite_code"

/** 온보딩을 멈춘 회원이 초대 링크로 들어왔는지(`Boolean`, 기본 `false`). */
const val EXTRA_ONBOARDING_FROM_INVITE_LINK = "onboarding_from_invite_link"

// EXTRA_ROOM_FORM_RESULT_OUTCOME에 실리는 값. 폼과 호출자가 같은 문자열을 보도록 계약 자리에서 공유한다.
const val ROOM_FORM_OUTCOME_CREATED = "created"
const val ROOM_FORM_OUTCOME_UPDATED = "updated"
const val ROOM_FORM_OUTCOME_SKIPPED = "skipped"

// 알림 탭 딥링크. 대상 feature 접두어를 붙이지 않는 이유는 docs/specs/push-notification/contracts/push-deeplink-contract.md §1.
const val EXTRA_PUSH_DESTINATION_TYPE = "push_destination_type"
const val EXTRA_PUSH_DESTINATION_ID = "push_destination_id"

// EXTRA_PUSH_DESTINATION_TYPE에 실리는 값
const val PUSH_DESTINATION_TYPE_PLACE = "place"
const val PUSH_DESTINATION_TYPE_ROOM = "room"
const val PUSH_DESTINATION_TYPE_NOTIFICATION_TAB = "notification_tab"
