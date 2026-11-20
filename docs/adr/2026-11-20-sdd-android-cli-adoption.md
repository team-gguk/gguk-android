# SDD 워크플로를 외부 CLI `sdd-android`로 교체하고, 기존 산출물은 새 형식의 1.0.0에서 다시 시작한다

- **상태**: Accepted
- **작성일**: 2026-11-20
- **작성자**: Jaesung Lee

## 컨텍스트

이 레포의 SDD 파이프라인은 레포 안에서 만든 스킬 7개(`mino-constitution`·`mino-prd`·`mino-spec`·`mino-plan`·`mino-task`·`mino-analyze`·`mino-implement`)와 Implement 단계의 전문가 서브에이전트 10개(`.claude/agents/`)로 돌아간다(#35·#124·#129). `docs/specs/` 아래 13개 feature가 이 파이프라인으로 문서화·구현됐고 1.0.1로 프로덕션에 배포됐다.

같은 흐름을 별도 저장소로 떼어 낸 [sdd-android](https://github.com/JaesungLeee/sdd-android)(v0.5.0)가 있다. constitution → prd → spec → blueprint → breakdown → impl-orchestrator를 버전 체인으로 잇고, 상위 문서가 개정되면 하위 문서를 뒤처진 것으로 판정해 다음 단계 착수를 막는다. 템플릿 복사·버전 대조·변경 감지·체크 집계는 CLI가 하고, LLM은 읽고 쓰고 판단하는 일만 한다.

두 체계의 산출물은 호환되지 않는다.

- 파일 구성이 다르다 — `plan.md`→`blueprint.md`, `tasks.md`→`breakdown.md`, `quality/spec-checklist.md`→`checklist.md`, `docs/prd/business-context.md`→`docs/prd.md`.
- 메타데이터의 주인이 다르다. 지금은 본문 머리말(`**버전**`·`**기준 PRD 버전**` 등)을 스킬과 사람이 적는다. sdd-android는 frontmatter와 `.sdd-android/hashes/`의 본문 해시를 CLI만 쓰고, 손으로 고친 메타데이터는 `check`가 미기록 변경으로 잡는다.
- 헌법 원칙이 로마 숫자 제목(`### I.`)이라 항목 ID(`[P-001]`)와 `**검사**:` 줄이 없다. breakdown의 작업 줄은 줄 끝 경로·`[until:]`·`FINAL` 줄을 요구한다.
- 기존 문서를 옛 버전 그대로 등록하는 명령이 없다. 문서는 `doc new` → `doc complete`로 등록되고, 등록된 문서는 1.0.0에서 시작한다.

## 결정

1. **SDD 워크플로를 sdd-android로 교체한다.** 접두사 없이 한국어(`--language ko`)로 설치하고 `.claude/skills/`의 단계 스킬과 `.sdd-android/`를 커밋한다. `mino-*` 스킬 7개와 `.claude/agents/` 서브에이전트 10개는 제거한다.
2. **기존 산출물을 전부 새 형식으로 이관한다.** 헌법, PRD, 13개 feature의 문서를 새 템플릿 구성으로 옮긴 뒤 CLI 등록 절차를 거친다.
3. **모든 문서는 1.0.0에서 시작한다.** 옛 버전 번호와 개정 이력은 frontmatter로 옮기지 않고 git 이력에만 남긴다.
4. **breakdown의 작업은 체크된 상태로 옮긴다.**

## 근거

- **한 산출물 경로에 규약이 둘일 수 없다.** 두 체계가 같은 `docs/specs/{feature}/`에 다른 구성을 쓰므로 공존은 선택지가 아니다. [SDD 파이프라인은 단계별 단일 스킬로 구성하고 spec-gen·plan-gen 서브에이전트 오케스트레이션을 폐기한다](2026-08-07-sdd-single-skill-per-stage.md)가 구 스킬을 걷어 낸 것과 같은 논리다.
- **버전 대조를 LLM과 사람이 하지 않게 된다.** 지금은 spec이 기준 PRD 버전을, plan이 기준 spec 버전을 손으로 적고, 뒤처짐을 스킬 실행 시 LLM이 읽어서 판단한다. sdd-android는 이것을 해시로 계산하고 게이트로 막는다.
- **1.0.0 재시작 — 옛 버전을 이어 갈 방법이 정합적이지 않다.**
  - frontmatter와 해시는 CLI 소유다. 옛 버전을 손으로 적으면 `check`의 미기록 변경·해시 버전 검사와 충돌한다.
  - 새 형식의 `revisions`는 개정마다 항목별 등급(`items: { SYS-003: patch }`)을 남기는데, 옛 문서에는 항목 단위 등급 기록이 없다. 이력을 충실히 옮기는 것 자체가 불가능하고, 옮긴다면 지어낸 기록이 된다.
- **체크 이관 — 구현은 이미 끝났다.** 13개 feature는 구현과 배포를 마쳤다. 체크를 비우면 `status`가 미구현으로 판정하고 `/impl-orchestrator`가 이미 있는 코드를 다시 구현 대상으로 잡는다.

## 결과

- 아래 ADR을 이 ADR로 대체한다. 본문은 당시 기록이므로 고치지 않고 상태만 바꾼다.
  - [SDD 파이프라인은 단계별 단일 스킬로 구성하고 spec-gen·plan-gen 서브에이전트 오케스트레이션을 폐기한다](2026-08-07-sdd-single-skill-per-stage.md)
  - [SDD Implement 단계는 오케스트레이터 + 전문가 서브에이전트로 실행하고 `.claude/agents/`를 다시 둔다](2026-08-09-implement-agent-orchestration.md)
  - [mino-implement는 배정을 잘게 쪼개 병렬로 돌리고, Figma 값은 착수 시점에 한 번만 추출해 공유한다](2026-08-16-implement-chunking-parallelism-figma-value-sheet.md)
  - [디자인 검수는 Phase 종료가 아니라 컴포넌트가 완성되는 즉시 붙인다](2026-08-18-design-audit-at-component-completion.md) — 구현 단계의 디자인 대조는 sdd-android의 `verify-ui`·`design-inspector`가 맡는다.
- **옛 버전 번호가 새 문서와 맞지 않게 된다.** 기존 ADR·실패 기록·`docs/measurements/`에 적힌 버전(예: profile spec 4.0.0, PRD 10.0.0)은 이관 후 문서의 버전과 다르다. 과거 기록이므로 고치지 않는다. 옛 버전의 본문은 이관 커밋의 부모 리비전에 있다.
- **이관한 체크는 CLI 검증을 거치지 않은 완료다.** `impl check`의 기록과 `.sdd-android/impl/{feature}/`의 체크포인트가 없다. 이관 이후의 변경부터 CLI 검증이 붙는다.
- 모든 개발 환경에 Node.js 22 이상이 필요해진다.
- 1.0 이전 버전의 외부 도구에 의존한다. 설치된 번들이 판정을 하므로 `upgrade`를 명시적으로 실행하기 전까지 동작이 바뀌지 않는다. 설치 언어(`language: ko`)는 설치 뒤 바꿀 수 없다.

## 고려한 대안

- **`mino-*`를 유지·개량한다**: sdd-android가 이 스킬들을 일반화한 후속이다. 같은 흐름을 레포 안과 밖 두 곳에서 유지하게 된다. 기각.
- **접두사(`--prefix sdd`)를 붙여 공존시킨다**: 같은 산출물 경로에 규약이 둘이 되고, 어느 스킬을 부를지 고를 근거가 없다. 기각.
- **새 feature만 sdd-android로 쓰고 기존 문서는 보관한다**: 앞으로의 작업 대부분은 기존 feature의 수정인데, `/fix`와 `status`는 새 형식의 문서가 있어야 동작한다. 기각.
- **옛 버전 번호를 frontmatter에 손으로 이어 적는다**: 위 근거대로 `check`와 충돌하고 항목별 등급을 지어내야 한다. 기각.
- **체크를 비우고 옮긴다**: 위 근거대로 이미 배포된 feature가 미구현으로 판정된다. 기각.
- **이관 후 feature마다 `impl check --final`로 기계 검증을 받고 체크한다**: 기존 코드에 대해 이 명령이 체크 기록을 남기는지 확인되지 않았고, 13개 feature의 빌드·테스트를 다시 돌려 얻는 것은 이미 통과해 배포된 코드의 재확인뿐이다. 비용 대비 이득이 작아 기각.
