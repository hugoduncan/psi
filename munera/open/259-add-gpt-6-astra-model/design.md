# 259 — Add GPT-6 Astra model support

## Goal

Make OpenAI's `gpt-6-astra` a selectable built-in model in psi, with correct
catalog metadata, structured-output capability, and user-facing selection
(`/model openai gpt-6-astra`).

## Context

- Source: https://developers.openai.com/api/docs/models/gpt-6-astra (markdown
  variant: same URL + `.md`, retrieved this session).
- Established procedure: mementum memory `add-built-in-model-procedure`
  (authoritative facts → catalog entry → native-capability key set → tests at
  multiple boundaries → gated live proof → CHANGELOG/docs).
- OpenAI catalog entries live in `components/ai/src/psi/ai/models.clj`; the
  newest sibling group is `:gpt-5.6-sol`/`:gpt-5.6-terra`/`:gpt-5.6-luna`, with
  `:gpt-5.6-luna` last in the map. The native chat-completions capability set
  `openai-chat-completions-native-model-keys` is also in `models.clj` (defined
  ~line 457, consumed by the structured-output dispatch ~line 509).
- Only the OAuth policy id sets (`openai-oauth-codex-model-ids`,
  `openai-oauth-unsupported-model-ids`) live in
  `components/ai/src/psi/ai/model_registry.clj` (~lines 177, 182).

## Authoritative facts (cited: model docs page)

- Model id / default snapshot: `gpt-6-astra` (only snapshot; no dated alias)
- Input modalities: text, image; output: text; reasoning token support: yes
- Context window: 1,050,000; max input tokens 922,000; max output 128,000
- Knowledge cutoff: Apr 30, 2026
- Endpoints: Chat Completions ✅, Responses ✅, Batch ✅ (others unsupported)
- Features: streaming, structured_outputs, function_calling, image_input,
  web_search, file_search, prompt_caching
- Pricing (USD / 1M tokens): input $10, cached input $1, cache writes $12.5,
  output $50
- Pricing caveat: requests over 272K input tokens are billed at 2x input/cache
  and 1.5x output for the whole request; psi's catalog models a single flat
  rate per metric.

## Resolved catalog entry

The `:gpt-6-astra` value in the `models.clj` OpenAI group is exactly:

| Key                   | Value                        | Source |
| --------------------- | ---------------------------- | ------ |
| `:id`                 | `"gpt-6-astra"`              | docs model id |
| `:name`               | `"GPT-6 Astra"`              | sibling naming convention (`"GPT-5.6 Luna"`) |
| `:provider`           | `:openai`                    | sibling shape |
| `:api`                | `:openai-completions`        | sibling shape; Chat Completions endpoint |
| `:base-url`           | `"https://api.openai.com/v1"`| sibling shape |
| `:supports-reasoning` | `true`                       | docs: reasoning token support |
| `:supports-images`    | `true`                       | docs: image input modality |
| `:supports-text`      | `true`                       | docs: text in/out |
| `:context-window`     | `1050000`                    | siblings put the *total* advertised window here (luna: 272000 window / 128000 max-tokens); 922000 + 128000 = 1050000 |
| `:max-tokens`         | `128000`                     | docs: max output tokens |
| `:input-cost`         | `10.0`                       | $10 / 1M input |
| `:output-cost`        | `50.0`                       | $50 / 1M output |
| `:cache-read-cost`    | `1.0`                        | $1 / 1M cached input |
| `:cache-write-cost`   | `12.5`                       | $12.5 / 1M cache writes |

No other keys are added. The doc `features` list is only partly modelled: the
catalog has no key for `web_search`, `file_search`, or `prompt_caching`, and
`streaming`/`structured_outputs`/`function_calling` are not per-model catalog
flags either — `structured_outputs` is expressed solely by membership in
`openai-chat-completions-native-model-keys`. Those features are intentionally
unmodelled beyond that, matching every sibling entry.

## Scope

- Add `:gpt-6-astra` catalog entry under the OpenAI group, placed after
  `:gpt-5.6-luna`, with exactly the field/value table above.
- Add `:gpt-6-astra` to `openai-chat-completions-native-model-keys` so
  structured output resolves to the native chat-completions capability.
- OAuth policy id-set membership in
  `components/ai/src/psi/ai/model_registry.clj` (~lines 177, 182): add
  `"gpt-6-astra"` to exactly one of `openai-oauth-codex-model-ids` or
  `openai-oauth-unsupported-model-ids`, as fixed by open question 2's evidence;
  on inconclusive evidence this edit is empty (neither set is touched). No other
  change to that file.
- Tests: dedicated catalog-entry test pinning the full attribute table;
  registry lookup; structured-output effective capability; model-selection
  helper; `/model openai gpt-6-astra` command path.
- Gated live proof via the existing env-selected test
  `components/ai/test/psi/ai/providers/openai_integration_test.clj`: it selects
  one model from `OPENAI_INTEGRATION_MODEL_KEY` (no id set exists), so the proof
  is a run with `OPENAI_INTEGRATION_MODEL_KEY=gpt-6-astra` plus `OPENAI_API_KEY`,
  recorded in `implementation.md`. "Skip path stays green" means: with no
  `OPENAI_API_KEY`, the test's existing skip branch still asserts true and
  `bb test` passes unchanged. Neither gated test changes: `integration-model`
  and `integration-codex-model` (~lines 11-23) keep their `:gpt-4o`/`:gpt-5-nano`
  and `:gpt-5.3-codex`/`:gpt-5-codex` fallbacks, which the env-var path bypasses.
  (Those helpers fall back silently when the env-named key is absent from the
  catalog, so the proof run only counts as evidence once the `:gpt-6-astra`
  catalog entry exists.) The same file's second gated test
  `live-openai-codex-toolcall-flow-test` supplies open question 2's evidence
  (run with `OPENAI_CODEX_INTEGRATION_MODEL_KEY=gpt-6-astra`), or an out-of-band
  backend check recorded in `implementation.md` when Codex credentials are
  unavailable. Neither test gains a model-id set.
- CHANGELOG `[Unreleased] → Added`.
- User docs: update the built-in OpenAI model prose to include `gpt-6-astra`
  and its OAuth-policy status (per open question 2, whose three outcomes each
  fix the wording — see that question) and its `/model openai gpt-6-astra`
  selectability in `README.md` (~line 124),
  `doc/configuration.md` (~lines 161, 208), `doc/tui.md` (~line 74),
  `doc/cli.md` (~line 116), `doc/emacs-ui.md` (~line 99).

## Out of scope

- Modelling tiered/threshold pricing (>272K multiplier).
- Modelling `reasoning.effort` values `xhigh`/`max` if psi does not already
  expose them.
- Responses-API or Batch transport work.

## Open questions (must resolve before close)

1. **Live model-id verification.** Confirm `gpt-6-astra` via `GET /v1/models/gpt-6-astra`
   before closing (the procedure memory records a prior closure with a 404'ing
   inferred id). Hard close-blocker.
2. **OAuth policy.** Is `gpt-6-astra` reachable under OpenAI OAuth (ChatGPT/Codex
   backend)? Both branches are *set membership only* — no new catalog key and no
   authored per-model text:
   - yes → add `"gpt-6-astra"` to `openai-oauth-codex-model-ids`
     (`model_registry.clj` ~line 177);
   - no → add `"gpt-6-astra"` to `openai-oauth-unsupported-model-ids`
     (~line 182). The user-facing text is the existing shared message derived
     generically for every id in that set by `openai-oauth-runtime-model`
     (~lines 212-245); it applies unchanged and is not authored here.

   **Evidence source.** The answer is settled by the existing second gated test
   `live-openai-codex-toolcall-flow-test` in
   `components/ai/test/psi/ai/providers/openai_integration_test.clj` (~line 127),
   run with `OPENAI_CODEX_INTEGRATION_MODEL_KEY=gpt-6-astra` plus
   `OPENAI_CODEX_API_KEY` (or `OPENAI_API_KEY`) carrying a `chatgpt_account_id`
   claim: a pass is "yes", a backend rejection of the id is "no". If those
   credentials are unavailable, an out-of-band ChatGPT/Codex backend check may
   substitute, recorded verbatim in `implementation.md`. Must be evidenced, not
   assumed; default is neither set (API-key path only) only if evidence is
   inconclusive and that is recorded. A skipped codex gated run (missing
   `chatgpt_account_id` credentials) is inconclusive, not a "no".

   **Doc wording per outcome.** Each of the five doc sites currently
   enumerates an OAuth/Codex-reachable list and an unsupported-under-OAuth
   note. The outcome fixes the wording:
   - yes → add `gpt-6-astra` to the OAuth/Codex list alongside
     `gpt-5.6-sol`/`gpt-5.6-terra`/`gpt-5.6-luna`;
   - no → name it with the existing unsupported-under-OAuth models;
   - inconclusive (neither id set) → list it as an API-key-selectable built-in
     model and make no OAuth claim either way. This is new prose in the
     existing paragraph, not a new section or a new doc category.
3. **Cost fields.** Confirm the four values `:input-cost 10.0 :output-cost 50.0
   :cache-read-cost 1.0 :cache-write-cost 12.5` still match the published
   pricing at implementation time. (The >272K multiplier is not open: Out of
   scope already excludes tiered pricing.)

   **If published pricing has moved**, the divergence is not a close-blocker:
   update the resolved catalog entry table in this design, the catalog entry,
   and the pinning test together to the newly published values, and record the
   citation (URL + retrieval date) in `implementation.md`. The table and the
   test must always agree; only a value that cannot be established from the
   published pricing page blocks close.
4. ~~**Context window.**~~ Resolved: `:context-window 1050000`, per the sibling
   convention of storing the total advertised window (see the resolved catalog
   entry table).

## Acceptance criteria

- `psi.ai.model-registry/find-model :openai "gpt-6-astra"` returns the entry.
- Catalog-entry test pins every field/value in the resolved catalog entry table
  (id, name, provider, api, base-url, capability flags, context window, max
  tokens, and all four cost fields).
- Structured output for `:gpt-6-astra` resolves to the OpenAI native
  chat-completions capability.
- `/model openai gpt-6-astra` selects the model through the user command path.
- Live proof, in either of two branches:
  - With `OPENAI_API_KEY` available: the gated run with
    `OPENAI_INTEGRATION_MODEL_KEY=gpt-6-astra` passes and is recorded in
    `implementation.md`. "Passes" means the run demonstrably exercised
    `:gpt-6-astra` — `integration-model`
    (`components/ai/test/psi/ai/providers/openai_integration_test.clj` ~lines
    11-16) falls back silently to `:gpt-4o`/`:gpt-5-nano` when the env-named key
    is absent from the catalog, so a green `bb test` alone is not the evidence.
  - Without the gated run: a clean skip suffices to close. The test's skip
    branch still asserts true and `bb test` is green, and `implementation.md`
    records why the gated run was not exercised and that open question 1's
    `GET /v1/models/gpt-6-astra` check carried the live evidence instead.

    This branch presumes an `OPENAI_API_KEY` sufficient for that authenticated
    `GET` — "without credentials" here means the gated integration test was not
    exercised (not run, or run in an environment where it skips), not that no
    key exists at all. In a genuinely key-less environment open question 1
    cannot be answered and the task does not close; it waits for a key. No
    non-authenticated substitute for the `GET` is accepted.

  Only open question 1 is a hard close-blocker; a skipped gated run is not.
- CHANGELOG entry present; `bb test` and `clj-kondo` clean.
- Open question 2's OAuth-policy answer is backed by its named evidence source
  (codex gated run or recorded out-of-band check) before any id-set membership
  or OAuth-status doc prose asserts it; on inconclusive evidence neither id set
  is touched and no OAuth claim is made.
- `README.md`, `doc/configuration.md`, `doc/tui.md`, `doc/cli.md`, and
  `doc/emacs-ui.md` name `gpt-6-astra` with the wording fixed by open question
  2's outcome, consistent with the code and with each other.
- All open questions resolved and recorded in `implementation.md`.
