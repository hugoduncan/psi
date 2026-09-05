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
- OpenAI entries live in `components/ai/src/psi/ai/models.clj`; newest sibling
  is `:gpt-5.6-luna`/`:gpt-5.6-sol` group. Registry policy sets live in
  `components/ai/src/psi/ai/model_registry.clj`.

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

## Scope

- Add `:gpt-6-astra` catalog entry under the OpenAI group, placed after its
  newest sibling and mirroring sibling field shape.
- Add `:gpt-6-astra` to `openai-chat-completions-native-model-keys` so
  structured output resolves to the native chat-completions capability.
- Tests: dedicated catalog-entry test pinning the full attribute table;
  registry lookup; structured-output effective capability; model-selection
  helper; `/model openai gpt-6-astra` command path.
- Extend gated live provider test target-id set; skip path stays green.
- CHANGELOG `[Unreleased] → Added`.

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
   backend)? If yes → add to `openai-oauth-codex-model-ids`; if no → add to
   `openai-oauth-unsupported-model-ids` with a message. Must be evidenced, not
   assumed; default is neither set (API-key path only) only if evidence is
   inconclusive and that is recorded.
3. **Cost fields.** Confirm mapping: `:input-cost 10.0 :output-cost 50.0
   :cache-read-cost 1.0 :cache-write-cost 12.5`, and that the >272K multiplier
   is acceptably unmodelled.
4. **Context window.** Catalog `:context-window` — use 1050000 (advertised
   window) vs 922000 (max input tokens)? Check how siblings treat the
   distinction and what consumers (context management) assume.

## Acceptance criteria

- `psi.ai.model-registry/find-model :openai "gpt-6-astra"` returns the entry.
- Catalog-entry test pins id, name, provider, api, base-url, capability flags,
  context window, max tokens, and all four cost fields.
- Structured output for `:gpt-6-astra` resolves to the OpenAI native
  chat-completions capability.
- `/model openai gpt-6-astra` selects the model through the user command path.
- Gated live provider test includes the id and skips cleanly without creds.
- CHANGELOG entry present; `bb test` and `clj-kondo` clean.
- All four open questions resolved and recorded in `implementation.md`.
