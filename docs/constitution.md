---
version: 1.3.0
status: created
created: 2026-11-20
updated: 2026-12-23
revisions:
  - version: 1.0.0
    date: 2026-11-20
  - version: 1.1.0
    date: 2026-12-19
    items: { "*": minor }
  - version: 1.2.0
    date: 2026-12-20
    items: { P-004: minor }
  - version: 1.3.0
    date: 2026-12-23
    items: { "*": minor, P-001: minor, P-003: minor, P-005: minor }
---

# MinoAndroid 헌법

이 문서는 MinoAndroid의 모든 작업 — 사람의 작업과 에이전트의 작업 모두 — 이 따라야 하는 최상위 규범이다.
개별 규약 문서보다 상위이며, 세부 규칙의 본문은 담지 않고 그 출처를 지목한다.

## 핵심 원칙

### [P-001] 단일 출처 문서화(SSOT)

하나의 규칙은 정확히 하나의 문서에만 정의된다.

- 다른 문서·스킬·커맨드는 그 문서를 **링크로 참조**할 뿐, 내용을 요약하거나 다시 풀어쓰지 않는다. (MUST)
- 문서는 관심사로 나눈다. 원칙 문장은 이 헌법이, 특정 파일을 다룰 때 따를 지시(MUST·MUST NOT)의 본문은
  `../.claude/rules/`가, 결정의 이유는 ADR이, 사용법·절차·현황은 `docs/` 하위 문서와 모듈 README가 소유한다.
  rule은 원칙을 `헌법 P-002`처럼 지목하고 그 세칙만 담는다. (MUST)
- 걸 경로가 없는 지시 가운데 에이전트 행동 규칙은 `paths` 없는 상시 rule에, 브랜치·커밋·PR·워크트리
  규약은 `conventions/`에 둔다. (MUST)
- [`../CLAUDE.md`](../CLAUDE.md)는 프로젝트 개요, 규범 계층, 걸 경로가 없는 작업의 진입점만 담고 규칙 본문을
  담지 않는다. (MUST)
- 새 문서는 성격에 맞는 `docs/` 하위 디렉터리(`conventions/`·`architecture/`·`operations/`·`adr/`·`failures/`)에
  두고, 같은 변경 안에서 도달 경로를 만든다. 특정 파일 작업에 걸리는 문서는 그 경로의 rule이 링크하고, 걸 경로가
  없는 작업의 문서는 `../CLAUDE.md`의 진입점에 한 줄을 추가한다. (MUST)
- 어떤 규칙의 출처가 어디인지 불분명하면, 규칙을 새로 쓰기 전에 출처부터 정한다. (MUST)

같은 규칙이 두 곳에 존재하면 반드시 갈라지고, 이후의 사람과 에이전트는 어느 쪽이 최신인지 알 수 없는
사본을 근거로 판단하게 된다. 부연 설명을 덧붙이는 순간 그 부연이 두 번째 출처가 된다.

**근거**: [`../CLAUDE.md`](../CLAUDE.md) · [`../.claude/rules/`](../.claude/rules/) · [`conventions/compose-lint.md`](conventions/compose-lint.md) §적용 범위 · [`conventions/error_handling.md`](conventions/error_handling.md) §2 · 사람의 결정(#337)
**검사**: 감사

### [P-002] 레이어 경계와 의존 방향

모듈 경계는 협상 대상이 아니다.

- 의존 방향은 바깥 → 안쪽(`feature`·`data` → `domain`)이며 역방향 의존을 만들지 않는다. (MUST)
- feature 모듈은 다른 feature 모듈을 의존하지 않는다. 전환은 `:core:navigation`의 계약을 통한다.
  탭 셸(`:feature:main`) → 탭 feature만 예외다. (MUST)
- Android 모듈은 Kotlin 모듈을 의존할 수 있고 그 반대는 불가하다. `:core:domain`은 Android에 의존하지 않는다. (MUST)
- 인터페이스 구현을 가진 모듈이 자신의 `di/`에서 그 바인딩을 소유한다. `:app`은 그래프를 조립할 뿐 바인딩을 두지 않는다. (MUST)
- 의존은 `implementation`이 기본이고, 전이 노출이 필요한 경우에만 `api`를 쓴다. (SHOULD)

이 경계를 검사하는 자동 장치가 없다(→ [기술 표준과 제약](#기술-표준과-제약)). 순환 참조를 제외하면
빌드는 위반을 잡아 주지 않으므로, 규칙이 무너지는 것을 막는 것은 문서와 리뷰뿐이다.

**근거**: [`architecture/modularization.md`](architecture/modularization.md) §의존성 흐름·§금지 규칙 · [`../core/domain/README.md`](../core/domain/README.md) §7 · [`adr/2026-08-02-di-binding-ownership.md`](adr/2026-08-02-di-binding-ownership.md) · [`adr/2026-08-01-single-module-navigation-contract.md`](adr/2026-08-01-single-module-navigation-contract.md)
**검사**: 감사

### [P-003] 결정과 실패는 기록으로 남는다

"왜 그렇게 했는지"는 코드에 남지 않는다.

- 되돌리기 어려운 설계·아키텍처 결정(라이브러리 채택·교체, 모듈 경계 변경, 의도적으로 하지 않기로 한 것)은
  ADR로 남긴다. (MUST)
- 기록된 결정(ADR·research·컨벤션)이나 머지된 구현이 틀린 것으로 판명돼 되돌리거나 크게 고친 경우는 실패
  기록으로 남기고, 뒤집힌 ADR의 상태를 같은 변경에서 갱신한다. 기록된 적 없는 막다른 길은 실패 기록이 아니라
  research나 ADR의 기각한 대안에 남긴다. (MUST)
- 자명하거나 쉽게 되돌릴 수 있는 결정은 기록하지 않는다. 기록의 트리거·안티트리거 판단은 각 스킬의 입력
  섹션을 단일 출처로 따른다. (MUST)
- 이미 기록된 결정을 근거 없이 되돌리지 않는다. 되돌리려면 그 기록을 먼저 읽고, 무엇이 달라졌는지를
  새 기록에 쓴다. (MUST)

결정과 그 결정이 틀렸다는 판명은 대개 서로 다른 세션에서 일어난다. 기록이 없으면 같은 조사와 같은
논쟁을 반복하게 되고, 이미 폐기한 방식으로 되돌아가게 된다.

**근거**: [`adr/README.md`](adr/README.md) · [`failures/README.md`](failures/README.md) · [`adr/2026-07-27-record-filename-date-prefix.md`](adr/2026-07-27-record-filename-date-prefix.md)
**검사**: 감사

### [P-004] 명세가 구현에 선행한다(Spec-First)

기능 작업은 **헌법 → 기획서 → 명세(spec) → 설계(blueprint) → 작업 목록(breakdown) → 구현** 순서로 진행한다.
기획서는 위키에서 플랫폼 공용으로 만들고, 이 저장소는 그 기획서로 sdd-android 단계 문서를 만든다.

- 각 단계의 산출물은 사람의 컨펌을 받은 뒤에만 다음 단계의 입력이 된다. 컨펌 없이 다음 단계로 넘어가지
  않는다. (MUST)
- 상위 문서가 개정되어 뒤처진 문서로는 다음 단계를 시작하지 않는다. (MUST)
- [`project-proposal.md`](project-proposal.md)는 위키 기획서의 사본이다. 직접 고치지 않고 위키에서 개정한 뒤
  `/proposal import`로 가져온다. (MUST)
- 사용자 시나리오, 정책, 동작을 정하는 수치(기간·거리·글자 수·횟수·노출 시간)는 기획서를 따른다. 문구와 화면
  표현의 값(크기·간격·색·타이포)은 Figma를 따른다. Figma 화면이 없으면 기획서 문구를 쓰고 가정으로 기록한다. (MUST)
- Figma나 서버 API가 기획서와 다른 동작을 보이면 기획서를 따르고, 그 차이는 위키에 올린다. (MUST)
- 명세는 **무엇을·왜**만 다룬다. 기술 스택·API·코드 구조 같은 **어떻게**는 설계 단계의 몫이다. (MUST)
- 요구사항은 테스트 가능해야 한다 — 그 문장만 읽고 통과·실패를 판정할 수 있어야 한다. (MUST)
- 근거가 없는 빈틈은 지어내지 않는다. 기획서가 정하지 않은 정책(사용자 시나리오·화면 전환·권한·데이터 처리
  규칙)은 `TBD:`로 남겨 위키에서 결정을 받는다. 정책이 아닌 구체화(예외 처리·빈 상태·OS 관례)는 합리적 기본값을
  쓰고 가정으로 기록한다. (MUST)
- 단계 산출물은 `docs/specs/{feature-name}/` 아래에 모으고, feature 이름은 영문 kebab-case로 고정한다. (MUST)

에이전트가 만드는 산출물에서 가장 비싼 실패는 잘못된 코드가 아니라 잘못된 전제 위에 쌓인 코드다.
컨펌 게이트와 `TBD:`는 그 전제를 사람이 확인하는 유일한 지점이다.

**근거**: [`adr/2026-11-20-sdd-android-cli-adoption.md`](adr/2026-11-20-sdd-android-cli-adoption.md) · 단계별 산출물 구성과 착수 게이트는 sdd-android 단계 스킬(`../.claude/skills/`)과 [`../.sdd-android/`](../.sdd-android/) · 기획서 출처: [`../.sdd-android/config.yaml`](../.sdd-android/config.yaml)의 `proposal.source` · 사람의 결정(#327)
**검사**: 감사

### [P-005] 컨벤션은 권고가 아니라 게이트

브랜치·커밋·PR·Lint·에러 처리 규약은 준수 대상이며, 예외는 문서에 기록된 것만 인정한다.

- 브랜치의 분기점과 이름은 [`conventions/branch-naming.md`](conventions/branch-naming.md)를, 워크플로 하위 작업의
  base 브랜치와 PR의 대상 브랜치는 [`conventions/base-branch.md`](conventions/base-branch.md)를 따른다. (MUST)
- 커밋 메시지와 커밋 단위는 [`conventions/commit-message.md`](conventions/commit-message.md)를 따른다. (MUST)
- PR의 제목·본문·이슈 연결 키워드는 [`conventions/pull-request.md`](conventions/pull-request.md)와
  [PR 템플릿](../.github/PULL_REQUEST_TEMPLATE.md)을 따른다. (MUST)
- Compose Lint 위반은 코드 수정으로 해소하는 것이 원칙이다. severity 완화와 baseline 동결은 각각 합의와
  최후 수단이며, 사유를 PR 본문에 남긴다. (MUST)
- 예상 가능한 실패는 `MinoDomainException`으로 매핑해 소비하고, 프로그래머 버그는 잡지 않고 전파한다.
  정상 유저 시나리오에서 CEH에 도달해서는 안 된다. (MUST)

규약을 "가능하면 지키는 것"으로 두면 지키지 않은 것이 기본값이 된다. 이 저장소는 자동 검증이
얇으므로(→ [기술 표준과 제약](#기술-표준과-제약)) 규약의 강제력은 선언과 리뷰에서 나온다.

**근거**: [`conventions/branch-naming.md`](conventions/branch-naming.md) · [`conventions/base-branch.md`](conventions/base-branch.md) · [`conventions/commit-message.md`](conventions/commit-message.md) · [`conventions/pull-request.md`](conventions/pull-request.md) · [`conventions/compose-lint.md`](conventions/compose-lint.md) · [`conventions/error_handling.md`](conventions/error_handling.md)
**검사**: 감사

## 기술 표준과 제약

**스택과 구조**

Kotlin · Jetpack Compose · Hilt 기반의 다중 Gradle 모듈 프로젝트다. 세부 표준은 아래 문서가 소유한다.

| 영역 | 출처 |
|---|---|
| 모듈 목록·책임·의존 세칙 | [`architecture/modularization.md`](architecture/modularization.md) |
| feature 골격·공개 범위·Route↔Screen | [`architecture/feature-module.md`](architecture/feature-module.md) |
| 화면 전환 | [`architecture/feature-navigation.md`](architecture/feature-navigation.md) |
| 디자인 토큰 체계와 컴포넌트 API 패턴 | [`../core/design-system/README.md`](../core/design-system/README.md) · [`adr/2026-07-25-design-system-component-m3-pattern.md`](adr/2026-07-25-design-system-component-m3-pattern.md) |
| 토큰이냐 실측값이냐의 판정, Figma 대조 | [`conventions/figma-design-fidelity.md`](conventions/figma-design-fidelity.md) |
| 컴포넌트·이미지 에셋의 소속 모듈 | [`conventions/component-asset-placement.md`](conventions/component-asset-placement.md) |

**검증 장치의 한계 — 이 저장소가 스스로 잡아 주지 못하는 것**

이 목록은 현재 상태의 정직한 서술이며, 원칙 P-002·P-005의 강제력이 왜 리뷰에 의존하는지의 근거다.

- 모듈 의존 방향을 검사하는 Lint 룰이나 Gradle 의존 검증이 없다. 순환 참조 외의 경계 위반은 빌드가 잡지
  못한다.
- PR을 검증하는 CI가 없다. Lint·빌드가 자동으로 돌아가는 지점이 없으므로 "CI가 잡아 줄 것"이라는 전제로
  작업하지 않는다.
- SDD 구현 단계(`/impl-orchestrator`·`/fix`)에서는 sdd-android CLI가 작업마다 변경된 모듈의 빌드·Lint·유닛
  테스트를 돌려 종료 코드로 판정한다. 명령은 `../.sdd-android/config.yaml`의 `impl.checks`가 단일 출처다.
  이 판정은 SDD 단계 밖의 작업에는 걸리지 않는다.
- 따라서 빌드 확인의 최소선은 `./gradlew :app:assembleQaDebug`이고, 경계·규약 위반의 실질적 게이트는 리뷰다.

**검증 장치를 추가하는 변경은 이 섹션의 갱신을 동반한다.** (MUST)

## 개발 워크플로와 품질 게이트

**작업 흐름**

1. 이슈를 만들고 [`conventions/branch-naming.md`](conventions/branch-naming.md)에 따라 작업 브랜치를 분기한다.
   병렬 작업은 워크트리로 분리한다([`conventions/worktree.md`](conventions/worktree.md)).
2. 기능 작업이면 원칙 P-004의 단계 순서를 따른다. 각 단계는 사람의 컨펌으로 닫힌다.
3. 구현 후 `./gradlew :app:assembleQaDebug`로 빌드를 확인한다.
4. 논리 단위로 커밋하고 PR을 올린다. 리뷰에서 헌법 준수를 확인한다.
5. 되돌리기 어려운 결정이 확정되었으면 ADR을, 과거 결정이 뒤집혔으면 실패 기록을 같은 변경에 포함한다.

**에이전트 행동 규칙**

[`../.claude/rules/agent-conduct.md`](../.claude/rules/agent-conduct.md)가 소유한다(원칙 P-001).

**품질 게이트**

| 게이트 | 시점 | 판정 |
|---|---|---|
| 명세 컨펌 | spec 작성 후 | 사람이 컨펌하고 체크리스트가 `pass`여야 설계 단계로 넘어간다 |
| 설계 컨펌 | blueprint 작성 후 | 사람이 컨펌해야 작업 목록을 만든다 |
| 작업 목록 컨펌 | breakdown 작성 후 | 사람이 컨펌해야 구현을 시작한다 |
| 기계 검사 | SDD 구현 단계의 작업마다 | `impl.checks`의 빌드·Lint·테스트를 CLI가 판정 |
| 빌드 | 구현 후 | `./gradlew :app:assembleQaDebug` 성공 |
| Lint | 구현 후 | 위반 0건 또는 문서화된 예외 |
| 리뷰 | PR | 헌법 준수 확인 — 특히 원칙 P-002·P-003·P-005 |

## 거버넌스

**우선순위**

이 헌법은 저장소의 다른 모든 관행에 우선한다. 다만 헌법이 특정 문서를 단일 출처로 지목한 영역에서는 그
문서가 세부의 출처다(원칙 P-001). 헌법과 개별 문서가 충돌하면 헌법이 이기며, 충돌 자체가 개정 대상이다.

- **개정**: `/constitution`을 다시 실행해 이 파일을 고친다. 버전과 개정 기록은 문서 위의 메타데이터가 갖고,
  CLI가 바뀐 원칙을 계산해 원칙마다 개정 등급을 기록한다. 등급의 기준은 `/constitution` 스킬이 단일 출처다.
  이 파일 외의 산출물은 같은 작업에서 건드리지 않으며, 개정은 헌법 변경만 담은 커밋으로 분리해 PR로 리뷰를
  받는다. 원칙의 ID는 바꾸지 않고, 지운 원칙의 번호는 다시 쓰지 않는다.
- **준수 확인**: blueprint 단계가 설계마다 원칙 준수를 확인하고, SDD 구현 단계의 원칙 감사(`verify-principles`)가
  `**검사**: 감사`인 원칙을 본다. 모든 PR 리뷰는 헌법 준수 여부를 확인하며, 위반은 머지 차단 사유다. 기능
  작업의 명세 단계에서 이 문서를 다시 읽는다. 원칙과 실제 작업 방식이 어긋나 있으면 둘 중 하나가 틀린
  것이며, 어느 쪽인지 결정해 개정하거나 작업 방식을 고친다.
- **예외**: 위반이 불가피하면 되돌리거나, 예외를 ADR로 기록하고 그 링크를 PR 본문에 남긴다. 기록 없는 예외는
  없다. 복잡도는 정당화되어야 한다 — 규칙을 우회하는 구조가 필요하다면 그 이유가 먼저 문서로 남는다.
