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
| `:context-window`     | `922000`                     | docs: max input tokens — **not** the 1,050,000 advertised total. Chosen against the fixed-reserve auto-compaction gate (`window - 16384`); see the note below, and task 263 (catalog-context-window-semantics) for the consumer inventory. |
| `:max-tokens`         | `128000`                     | docs: max output tokens |
| `:input-cost`         | `10.0`                       | $10 / 1M input |
| `:output-cost`        | `50.0`                       | $50 / 1M output |
| `:cache-read-cost`    | `1.0`                        | $1 / 1M cached input |
| `:cache-write-cost`   | `12.5`                       | $12.5 / 1M cache writes |

### `:context-window` semantics (resolved)

**Decision: `922000` = the model's maximum input tokens** — not the 1,050,000
advertised total (922000 input + 128000 output).

Chosen against the only consumer that changes runtime behaviour: the
fixed-reserve auto-compaction gate, which fires when
`context-tokens > context-window - :auto-compaction-reserve-tokens` (default
`16384`). That arithmetic rule appears at two sites, but only one is a gate:
`psi.agent-session.statechart/threshold-reached?` (`statechart.clj:60-68`) is
read by the transition `:cond` and decides whether compaction happens, whereas
`…dispatch-handlers.statechart-actions/threshold-auto-compact?`
(`statechart_actions.clj:37-45`) is a **reason classifier** — it runs inside the
`:on-auto-compact-triggered` handler (`statechart_actions.clj:207-215`), after
the transition has already fired, solely to label the run `:overflow` or
`:threshold`, and its caller falls back to `:threshold` when it returns nil.
Unlike the real gate it carries no agent-end guard. Gate and classifier share
one arithmetic rule; they are not two gates.

`922000` gates at `905616` — inside the model's 922,000-token input limit — while
the rejected `1050000` gates at `1033616`, above the largest input the API
accepts, so auto-compaction would never fire before the request is refused. That
comparison settles the decision and is unaffected by the qualification below.

**The 16,384-token reserve is a margin at turn boundaries, not a sufficiency
guarantee.** The gate is a statechart transition guard (`{:event
:session/agent-event :target :compacting :cond should-auto-compact?}`,
`statechart.clj:126-131`), and `should-auto-compact?` → `auto-compaction-reason`
requires `agent-end-event?` for *both* its `:overflow` and `:threshold` reasons
(`statechart.clj:47-48,80,86`). The threshold is therefore tested only at the end
of the whole agent loop, never between the provider calls inside a turn — yet
`:context-tokens` is re-recorded per response (`turn/handlers.clj:242-254`) and
does grow intra-turn. Because `922000` is the exact API input ceiling, once the
gate arms at `905616` the next tool-loop iteration can cross 922,000 before any
agent-end occurs; that overrun is then handled reactively by the `:overflow`
reason (`context-overflow-error?`, `session_state/model.clj:489-496`) rather
than prevented. This does not reopen the decision — entries storing a *total*
fail in the opposite and worse direction, never gating at all — but the reserve
bounds the overshoot only at turn boundaries.

The key's other consumers read it under incompatible conventions, and the
catalog stores several such conventions. **That inventory and the convention
table are deliberately not restated here**: task 263
(catalog-context-window-semantics), `design.md` Context, is their sole
authority, and the catalog-wide normalization is its work, not this task's.
(Six consecutive reviews of this task reported a stale copy of that inventory;
the duplication was the defect, so this section now carries the decision and a
pointer only.) Two costs specific to this entry are recorded there rather than
resolved here: cross-model `{:criterion :context-window :at-least N}` queries
compare incommensurable figures, and the sibling `272000` entries encode a
pricing tier, so they are not precedent for this value.

One assumption inside the choice is **not** evidenced, and is recorded as such:
`922000` comes from the Chat Completions docs page, while under OAuth this entry
executes on the ChatGPT/Codex backend, whose accepted input window is unknown
(`with-openai-codex-transport` overrides `:api`, `:base-url` and the
structured-output capability only — never `:context-window`). The live evidence
below proved the id is accepted there, not its window. The gap is catalog-wide —
every codex-routed id inherits it — and is tracked by task 265
(transport-aware-context-window).

Astra's `>272K` input pricing multiplier stays unmodelled (see Out of scope):
the flat rates in the table are the base-tier rates, as with every sibling
entry.

No other keys are added. The doc `features` list is only partly modelled: the
catalog has no key for `web_search`, `file_search`, or `prompt_caching`, and
`streaming`/`structured_outputs`/`function_calling` are not per-model catalog
flags either — `structured_outputs` is expressed solely by membership in
`openai-chat-completions-native-model-keys`. Those features are intentionally
unmodelled beyond that, matching every sibling entry.

## Live evidence (resolved 2026-09-05, this session)

Both previously-open evidence questions are answered by a direct call to the
ChatGPT/Codex backend using the OAuth token in `~/.psi/agent/auth.json`
(`POST https://chatgpt.com/backend-api/codex/responses`, headers
`authorization: Bearer <access>`, `chatgpt-account-id`, `originator: psi`):

- `{"model":"gpt-6-astra", ...}` → **HTTP 200**, `response.created` with
  `"model":"gpt-6-astra"` echoed back. The id exists and is accepted verbatim.
- Control run with `"gpt-5.6-sol"` → 200, `"model":"gpt-5.6-sol"`, confirming
  the request shape is the one psi uses.

Therefore:

1. **Model id verified.** `gpt-6-astra` is real and accepted (no `/v1/models`
   API-key call needed — the OAuth backend accepted it directly).
2. **OAuth policy: supported via Codex.** `"gpt-6-astra"` goes in
   `openai-oauth-codex-model-ids` (`model_registry.clj`), exactly as the
   `gpt-5.6-sol`/`terra`/`luna` group. It is *not* in the unsupported set.
3. **Costs** are as published on the docs page at retrieval time (see the
   resolved catalog entry table).

No open questions remain. Note psi's runtime OpenAI credential here is an OAuth
token, not an API key; the earlier assumption that closing required
`OPENAI_API_KEY` was wrong.

## Scope

- Add `:gpt-6-astra` catalog entry under the OpenAI group, placed after
  `:gpt-5.6-luna`, with exactly the field/value table above.
- Add `:gpt-6-astra` to `openai-chat-completions-native-model-keys`
  (`models.clj`) so structured output resolves to the native
  chat-completions capability.
- Add `"gpt-6-astra"` to `openai-oauth-codex-model-ids`
  (`components/ai/src/psi/ai/model_registry.clj`), per the live evidence above.
  No other change to that file.
- Tests, mirroring the sibling coverage added by
  `munera/closed/246-add-codex-gpt-5-6-variants-sol-terra-luna/`:
  - dedicated catalog-entry test pinning the full 14-key attribute table
    (`components/ai/test/psi/ai/model_registry_test.clj`);
  - registry lookup and OAuth codex-transport resolution for the id
    (same file, alongside the existing `gpt-5.6-*` cases);
  - structured-output effective capability;
  - response-mode coverage
    (`components/turn-runtime/test/psi/turn_runtime/response_mode_test.clj`);
  - `/model openai gpt-6-astra` command path
    (`components/rpc/test/psi/rpc/session/command_pickers_test.clj`).
- CHANGELOG `[Unreleased] → Added`.
- User docs: add `gpt-6-astra` to the OAuth/Codex-reachable model list
  alongside `gpt-5.6-sol`/`gpt-5.6-terra`/`gpt-5.6-luna` in `README.md`,
  `doc/configuration.md`, `doc/tui.md`, `doc/cli.md`, `doc/emacs-ui.md`.

## Out of scope

- Modelling tiered/threshold pricing (>272K input multiplier).
- Modelling `reasoning.effort` values `xhigh`/`max` (psi models no
  reasoning-level map today).
- Responses-API or Batch transport work.
- Changes to the gated live integration tests: they stay single-model
  env-selected with their existing fallbacks. The live evidence above already
  serves as the model proof.

## Acceptance criteria

- `psi.ai.model-registry/find-model :openai "gpt-6-astra"` returns the entry.
- Catalog-entry test pins every field/value in the resolved catalog entry table.
- Structured output for `:gpt-6-astra` resolves to the OpenAI native
  chat-completions capability.
- Under OAuth context, `resolve-runtime-model` shapes `gpt-6-astra` with the
  codex transport (same assertion shape as the `gpt-5.6-sol` case).
- `/model openai gpt-6-astra` selects the model through the user command path.
- CHANGELOG entry present; `bb test` and `clj-kondo` clean.
- The five doc sites name `gpt-6-astra` in the OAuth/Codex list, consistent
  with the code and with each other.
