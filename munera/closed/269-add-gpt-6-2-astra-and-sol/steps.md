# Implementation checklist

## Planning prerequisite

- [x] Confirm resolved design gates and inspect implementation/test boundaries.
- [x] Create plan and checklist; review acceptance coverage and scope in-process.
  No delegated plan-review approval is claimed.

## Catalog, routing and selection

- [x] Review connected AI/OpenAI Allium contracts; refine affected behavior only
  if existing contracts do not describe the addition.
- [x] Add full catalog-map and effective-capability tests for both exact ids;
  verify failure before adding catalog entries/native capability keys.
- [x] Add both entries and OAuth/Codex ids; test API-key and OAuth resolution,
  enumeration and unchanged unsupported/existing-model policy.
- [x] Cover both ids through explicit `/model`, RPC picker and profile resolution.
- [x] Synchronize definitive README/doc model lists and ramora policy statement;
  disclose pricing and Codex-window qualifications; add Unreleased changelog.
- [x] Run focused affected tests, changed-file lint/format; commit this slice.

## Request and dispatch proof

- [x] Cover both ids on Chat Completions and Codex request boundaries for
  text/tool/native structured mode and off/high effort using real logic.
- [x] Extend transport-keyed provider-seam dispatch proof for both ids; assert
  downstream assistant content and positive stop outcome, without logic mocks.
- [x] Run focused AI/provider/turn-runtime tests and changed-file lint/format;
  record results and commit this slice.

## Live acceptance and final verification

- [x] Run four real OAuth agent-session turns via user commands/dispatch (both
  ids × high/off), preserving local configuration; record sanitized runtime,
  date, auth, selected/returned ids, non-empty replies and absence of errors.
- [x] Recover sanitized returned-id/auth evidence after the live capture query
  raised StackOverflowError; four distinct console replies alone are insufficient.
- [x] Run relevant focused suites and `bb test`; inspect structured results.
  Focused: 20 tests/336 assertions pass. Full run exits 1 with workflow prompt
  matcher failures distinct from task 260; see design/plan verification note.
- [x] Establish pre-addition baseline attribution for the workflow failures;
  do not claim a green full suite or conflate these with task 260.
- [x] Review specification/test/code/doc coherence and unchanged defaults;
  record remaining limitations without claiming adjacent tasks are fixed.
- [x] Append final handoff facts, synchronize checklist and commit.

## Test review follow-up

- [x] Replace the test-local streaming stub used for the two new ids in
  `components/turn-runtime/test/psi/turn_runtime/response_mode_test.clj`
  (`execute-prepared-request-enumerated-openai-codex-models-pass-preflight-and-reach-provider-test`,
  `echo-provider` at lines 298–306) with real provider logic and nullable
  infrastructure configured with response data. The injected `:stream` function
  fabricates events and echoes model arguments, contrary to task-test-review's
  “inject state, not behaviour” and no-stub requirements. Preserve downstream
  assistant-content/positive-stop assertions and prove that a regression to
  Chat Completions fails; do not replace dispatch proof with prepared-model
  assertions alone. Reconcile this task's plan endorsement of the echo pattern
  with that requirement. Scope the repair to GPT-6.2 coverage, leaving task 266's
  unrelated logic-redefinition migration separate; prefer the existing nullable
  HTTP boundary over test-only production options or paths.

  Completed with dedicated real-provider/nullable-HTTP coverage for both new
  ids. Wrong-transport mutation fails both downstream content assertions;
  focused verification passes (21 tests/328 assertions).
