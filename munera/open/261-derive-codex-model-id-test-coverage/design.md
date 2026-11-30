# 261 — Derive OAuth/Codex model-id coverage from the production set

## Goal

Make the OAuth/Codex model-id test coverage derive from the production
set in `psi.ai.model-registry`, so adding an id to that set cannot
silently leave resolution, picker, and preflight coverage behind.

## Context

`openai-oauth-codex-model-ids` is a private def in
`components/ai/src/psi/ai/model_registry.clj:176-179`. Five test sites
hardcode the membership as literal `doseq` vectors:

- `components/ai/test/psi/ai/model_registry_test.clj:103` — no-OAuth
  resolution (superset: also includes the unsupported id)
- `components/ai/test/psi/ai/model_registry_test.clj:121` — OAuth/Codex
  resolution
- `components/rpc/test/psi/rpc/session/command_pickers_test.clj:28` —
  `/model` picker offers
- `components/rpc/test/psi/rpc/session/command_pickers_test.clj:40` —
  `/model` picker selection/accept
- `components/turn-runtime/test/psi/turn_runtime/response_mode_test.clj:271`
  — prepared-request preflight

Nothing proves the five lists agree with the production set. The
existing `codex-catalog-transport-matches-shared-constants-test` guards
catalog-authored transport values, not OAuth set membership.

Evidence of the cost: task 259 (add `gpt-6-astra`) had to hand-edit all
five literals, and a reviewer had to verify each by inspection. Every
future OAuth/Codex model pays the same tax, and an omission is silent —
the tests still pass with the new id missing.

The scope decision was made explicitly during task 259's follow-up
review: do not widen that task, file this instead.

## Approach constraints

- Prefer exposing a public read accessor for the OAuth/Codex id set over
  test-only var access (`#'`) or duplicating the set in a shared test
  namespace. Production remains the single source of truth.
- The no-OAuth site at `model_registry_test.clj:103` iterates a superset
  (Codex ids plus `openai-oauth-unsupported-model-ids`); derive it as a
  union rather than flattening the distinction.
- Keep the two id sets semantically distinct: supported-under-Codex vs
  explicitly-unsupported-under-OAuth. Do not merge them.
- Behaviour-preserving: no change to resolution, picker, or preflight
  behaviour for any existing id.

## Acceptance criteria

- The five test sites iterate a value derived from the production set;
  no hardcoded OAuth/Codex id list remains in tests.
- Adding an id to the production set without adding coverage is
  impossible by construction (the derived tests exercise it) — or, where
  a test genuinely cannot be parameterized, a test proves the literal
  list equals the production set.
- `bb test` passes (assumes task 260's baseline repair has landed).
- `clj-kondo` clean on all changed files.

## Out of scope

- Adding or removing any model id from either set.
- Changing catalog entries, transport routing, or picker behaviour.
- The `gpt-5.6` unsupported-model policy.
