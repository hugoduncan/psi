# Plan — 267 Add Claude Opus 5.5

## Approach

Pure catalog-data change following the established Opus 5 pattern
(task 247) and `mementum/memories/add-built-in-model-procedure.md`.
All provider facts are verified in design.md (live `/v1/models` probe
plus the pricing page, 2026-09-23).

1. Add an `:opus-5.5` entry to `anthropic_catalog.clj` immediately after
   `:opus-5`, using the attribute table in design.md verbatim (verified
   pricing 4.0/20.0/0.2/5.0; `:context-window 1000000` from
   `max_input_tokens`).
2. Add `:opus-5.5` to `anthropic-json-schema-native-model-keys` in
   `models.clj`.
3. Tests: extend `model_registry_test.clj` (registry resolution +
   capability flags + structured-output capability + full attribute
   table) and add an Opus 5.5 case to the gated live models-API test in
   `anthropic_models_api_test.clj` (graceful skip without credentials).
4. CHANGELOG `[Unreleased] / Added` entry and the `doc/tui.md` model
   bullet.

No provider-layer changes: adaptive thinking, mid-conversation system
messages, and structured-output shaping all dispatch on model metadata.

## Key decisions

- Model id `claude-opus-5-5`, verified live against `GET /v1/models`
  rather than inferred from the naming convention.
- Pricing, limits, and capability flags are verified, not placeholders —
  with the single exception of
  `:supports-mid-conversation-system-messages`, which mirrors `:opus-5`
  (design decision 6 / open question 1).
- Mirror the task-247 test structure rather than inventing new test
  files.
- The catalog diff is additive; `:opus-5`'s row is not edited.

## Risks

- `:supports-mid-conversation-system-messages` is unverified. Pinned by
  the catalog-entry test so it cannot drift unnoticed.
- Preserved-thinking prefix binding (design caveat): accepted and
  non-blocking by user direction; no work in this task.
- The gated live test skips without credentials, so local green does not
  prove the live id path (the task-247 failure shape). Mitigated here
  because the id is already live-verified.

## Slice order

1. Catalog entry + native JSON-Schema key membership.
2. Tests (catalog/registry, structured-output, gated live target id).
3. CHANGELOG + `doc/tui.md`.
4. Run `bb test`, lint the changed files, verify the catalog diff is
   additive, and resolve the entry through a reloaded managed worktree nREPL.
   Full-suite validation passed on 2026-09-24 after the unrelated task-260 and
   `psi.main-test` failures were resolved outside this task.
