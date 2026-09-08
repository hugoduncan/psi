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
| `:context-window`     | `922000`                     | docs: max input tokens. The key has six consumers that disagree on its meaning (auto-compaction gate, footer gauge, model-query criterion, telemetry headroom, the published `:psi.agent-session/context-window` EQL attribute the system prompt advertises to the agent, and the `:turn-augmentation/session` projection handed to untrusted extension turn augmenters); the value is chosen against the only *operational* one — the statechart auto-compaction gate fires when `context-tokens > context-window - auto-compaction-reserve-tokens` (default `16384`) — so it must be the largest input the model accepts, not the 1,050,000 total (= 922000 input + 128000 output), which would put the cutoff at `1033616` and stop the gate ever firing. See the context-window note below. |
| `:max-tokens`         | `128000`                     | docs: max output tokens |
| `:input-cost`         | `10.0`                       | $10 / 1M input |
| `:output-cost`        | `50.0`                       | $50 / 1M output |
| `:cache-read-cost`    | `1.0`                        | $1 / 1M cached input |
| `:cache-write-cost`   | `12.5`                       | $12.5 / 1M cache writes |

### `:context-window` semantics (resolved)

`:context-window` has **six** consumers in psi, and they do not agree on what
the key means. The value is chosen against the operational one.

1. **Auto-compaction gate (operational).** `psi.agent-session.turn.handlers`
   records `{tokens, window}` from the resolved model. The gate itself is a
   *fixed-reserve* rule, duplicated in two places:
   `psi.agent-session.statechart/threshold-reached?`
   (`components/agent-session/src/psi/agent_session/statechart.clj:60-68`, used
   at `:88`) and
   `psi.agent-session.dispatch-handlers.statechart-actions/threshold-auto-compact?`
   (`components/agent-session/src/psi/agent_session/dispatch_handlers/statechart_actions.clj:37-45`,
   used at `:61`). Both compute
   `cutoff = context-window - auto-compaction-reserve-tokens` (default `16384`,
   `components/session-state/src/psi/session_state/model.clj:243`) and fire when
   `context-tokens > cutoff`. Structurally this reads the key as a **total minus
   a fixed reserve**, i.e. consumer 4's shape — not as the denominator of a
   fraction.

   Two functions that *look* like this gate are not it, and earlier revisions of
   this section named them wrongly:
   `psi.session-state.model/above-compaction-threshold?` (`model.clj:336-340`)
   has **no production callers** (`rg above-compaction` finds only its own
   definition and four test assertions in `session_state/model_test.clj:155-165`
   and `agent_session/session_test.clj:100-110`), and `context-fraction-used`
   (`model.clj:329-336`) is live but feeds the *displayed* fraction
   (`resolvers/session.clj:330` → `:psi.agent-session/context-fraction`;
   `agent_session/introspection.clj:49`), so it belongs with consumers 2/5.
2. **Footer gauge (user-visible).** `psi.app-runtime.footer/footer-context-text`
   (`components/app-runtime/src/psi/app_runtime/footer.clj:81-87`) renders the
   raw value as the displayed window (`N%/922K`) — not only as a denominator.
3. **Model-query criterion (authored specs).** `psi.ai.model-selection`
   publishes it as a candidate *fact*
   (`components/ai/src/psi/ai/model_selection.clj:107`) and
   `candidate-attribute` (same file, 284-289) makes it directly selectable, so
   `{:criterion :context-window :at-least N}` is a valid authored workflow spec
   shape (exercised at
   `components/workflow-step-session-config/test/psi/workflow_step_session_config/core_test.clj:410-416`).
   Reads it as a comparable magnitude.
4. **Request-shape headroom (diagnostic).**
   `psi.agent-session.resolvers.telemetry/compute-request-shape`
   (`components/agent-session/src/psi/agent_session/resolvers/telemetry.clj:598`)
   computes `headroom = context-window - est-tokens - max-output-tokens`,
   reserving the output allowance *inside* the window. Reads it as a **total**.
5. **Published EQL/agent-visible attribute (interface).** The raw value is
   exposed as `:psi.agent-session/context-window` by
   `agent-session-context-usage`
   (`components/agent-session/src/psi/agent_session/resolvers/session.clj:325,329`)
   and by the canonical telemetry resolver
   (`resolvers/telemetry.clj:30`), and is queried by the session-status command
   (`components/agent-session/src/psi/agent_session/commands.clj:57`). The
   system prompt advertises the attribute to the agent itself
   (`components/prompt-assets/src/psi/prompt_assets/system_prompt.clj:51,312`).
   This makes the number a **published interface**, not an internal figure:
   consumer 2 (the footer) is only one client of it — RPC/emacs clients and the
   agent's own self-introspection read the same attribute — and the agent may
   reason about remaining context using a value that means max-input for Astra
   and a pricing tier for `luna`.
6. **Extension turn-augmentation projection (third-party contract).**
   `psi.agent-session.dispatch-effects` puts the raw value into the projection
   handed to pre-turn extension turn augmenters:
   `:turn-augmentation/session {… :context-tokens … :context-window
   (:context-window session-data)}`
   (`components/agent-session/src/psi/agent_session/dispatch_effects.clj:414-421`).
   That projection is the input contract for augmenters registered under
   `:psi.capability/turn-augmentation` (`doc/extensions.md:255-290`; consumed by
   `extensions/context-manager/src/extensions/context_manager.clj:42,675`, which
   reads other keys of the same map). This is **distinct from consumer 5**: a
   different key on a different contract, read by an audience that is untrusted
   by design, so "the footer is only one client of the EQL attribute" does not
   cover it. No extension reads the key today (`rg context-window extensions/`
   is empty), which is precisely why it is easy to miss — an extension contract
   would silently change meaning under 263's normalization, with no in-repo
   caller to fail.

Re-affirmed against this corrected premise: **`922000`** (maximum input) — and
the case is *stronger* under the real fixed-reserve rule than under the fraction
rule the decision was originally justified against. Consumer 1 is still the only
consumer that changes runtime behaviour, and it is still a safety gate: with
`922000` it fires at `922000 - 16384 = 905616`, inside the model's 922,000-token
input limit, but with only a 16,384-token margin — a fixed reserve absorbs no
overstatement at all. The rejected `1050000` puts the cutoff at `1033616`, above
the largest input the API accepts, so auto-compaction would **never** fire before
the request is refused. A 0.8-fraction rule would have masked exactly that
(`1050000 × 0.8 = 840000` is still inside the real limit), so correcting the
mechanism strengthens the value rather than unsettling it.

Consumer 4's reading disagrees in degree, not direction: it subtracts
`:max-tokens` as well as the estimate, so against a max-input window it
*under*-reports headroom by 128000 — conservative in the safe direction — and
`headroom-tokens` is introspection-only (nothing gates on it; grep confirms only
EQL/telemetry tests read it). Consumer 2 then
displays the same budget the gate uses, which is the coherent pairing, and
consumer 5 publishes that same budget to every EQL client and to the agent, so
the interface figure and the gate agree for this entry. What consumer 5 adds is
scope, not a different value: because the attribute is published, the
catalog-wide normalization in 263 changes a number that external clients and the
agent's own reasoning already read. Consumer 6 adds scope in the same direction
and one step further out — the projection republishes that budget across an
extension boundary, so 263 normalizes a figure third-party code may already be
interpreting under whichever convention it happened to observe.

Consumer 3 is a genuine, unresolved cost of this choice, recorded rather than
hidden: the catalog compares **four** incommensurable conventions as if they
were one magnitude — `400000` totals, the `272000` pricing tier, a `1000000`
round-number window, and Astra's `922000` max input.

The `1000000` group is the largest in the catalog, so Astra is *not* the
widest-context entry: `:gpt-5.5` and `:gpt-5.6` (`models.clj:370,386`) plus five
Anthropic entries — `claude-opus-4-7`, `claude-opus-4-8`, `claude-opus-5`,
`claude-fable-5`, `claude-sonnet-5`
(`models/anthropic_catalog.clj:161,179,197,215,233`). A query asking
`:at-least 1000000` therefore admits those seven and eliminates **only** Astra —
the one model here whose provider advertises 1.05M — and `:at-least 900000`
admits Astra *plus* those seven, not Astra alone. (An earlier revision of this
section asserted the opposite on both halves; it was wrong.)

Sharper still, the drift is *intra-family*: `gpt-5.5` (`1000000`) and
`gpt-5.6-sol`/`terra`/`luna` (`272000`) are all OpenAI codex-routed ids in the
same `openai-oauth-codex-model-ids` set (`model_registry.clj:180`), yet differ by
3.7x under one label. No authored workflow in this repo currently queries
`:context-window` by magnitude (the only exercise is a deliberately-unsatisfiable
`999999999` no-winner test), so nothing regresses today. The fix is catalog-wide
normalization of all four conventions, not a different value for one entry, and
belongs to task 263 (catalog-context-window-semantics).

One assumption inside the `922000` choice is *not* evidenced and is recorded as
such: the figure comes from the Chat Completions docs page, while under OAuth
this entry executes on the ChatGPT/Codex backend, whose accepted input window is
unknown (`with-openai-codex-transport` overrides `:api`, `:base-url` and the
structured-output capability only — never `:context-window`). The 259 live
evidence proved the id is accepted there, not its window. It is catalog-wide —
every codex-routed id inherits it — and is tracked by
`munera/open/265-transport-aware-context-window/`.

The catalog is not self-consistent on this today — `:gpt-5`/`:gpt-5.1`/`:gpt-5.2`
store `400000` (a total = 272000 input + 128000 output), while the
`:gpt-5.6-sol`/`terra`/`luna` codex group stores `272000`, chosen by
`munera/closed/246-…/design.md` as the flat-pricing tier boundary rather than as
a context semantic. Both readings coexist, so the sibling-precedent argument is
not decisive and the consumption semantics govern. The catalog-wide cleanup is
out of scope here and is tracked by
`munera/open/263-catalog-context-window-semantics/`. Astra's `>272K` input
pricing multiplier stays unmodelled (see Out of scope): the flat rates in the
table are the base-tier rates, as with every sibling entry.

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
