# 268 — Add Claude Sonnet 5.5

## Goal

Make Claude Sonnet 5.5 a selectable built-in Anthropic model, so
`/model anthropic claude-sonnet-5-5` resolves **and completes a real
generation turn** with correct metadata (limits, capabilities, structured
output, pricing).

## Context

Anthropic published Sonnet 5.5. psi's catalog stops at `:sonnet-5`
(`components/ai/src/psi/ai/models/anthropic_catalog.clj`, last entry).

Procedure authority: `mementum/memories/add-built-in-model-procedure.md`
(edit sites, ordering, close-blockers). Precedent: closed task
`munera/closed/267-add-claude-opus-5-5/design.md`, whose decisions this
task reuses except where Sonnet 5.5's facts differ. This design records
only Sonnet-5.5-specific facts and the decisions they force.

### Verified provider facts

Source: live `GET https://api.anthropic.com/v1/models?limit=40`, OAuth
bearer from `~/.psi/agent/auth.json` (`.anthropic.access`) +
`anthropic-beta: oauth-2025-04-20`, executed 2026-10-17. HTTP 200.

| Fact | Value |
|------|-------|
| `id` | `claude-sonnet-5-5` |
| `display_name` | `Claude Sonnet 5.5` |
| `created_at` | 2026-09-28T00:00:00Z |
| `max_input_tokens` | 1000000 |
| `max_tokens` | 128000 |
| `thinking.types` | `adaptive` ✓, `between_tools` ✓, `enabled` ✗, **`disabled` ✗** |
| `structured_outputs` | supported |
| `image_input` / `pdf_input` | supported |
| `effort` | low, medium, high, xhigh, max |

The id is verified, not inferred (memory step 1 close-blocker discharged).

Difference from `:sonnet-5`: Sonnet 5 reports `disabled` ✓ and
`between_tools` ✗; Sonnet 5.5 inverts both.

### Verified request behaviour (live probe, 2026-10-17)

`POST /v1/messages`, model `claude-sonnet-5-5`, OAuth bearer, betas
`oauth-2025-04-20,claude-code-20250219`, user-agent
`claude-cli/2.1.280` (psi's current `claude-code-version`), Claude Code
identity system block, `max_tokens 64`, prompt "Say ok".

| `thinking` field (no `output_config`) | Result |
|---|---|
| omitted (psi's `/thinking off` shape) | 200, `end_turn` |
| `{"type":"adaptive","display":"summarized"}` (the `thinking` field of psi's thinking-on shape) | 200, `end_turn` |
| `{"type":"disabled"}` | 400 — "send `{"type": "between_tools"}` instead" |
| `{"type":"between_tools"}` | 200, `end_turn` |

psi's full thinking-on shape also carries `output_config.effort`
(`request-body` in `providers/anthropic/request.clj`: `thinking-level->effort`
/ `effort-override->effort`). Second probe, same recipe plus psi's full
OAuth beta set (`claude-code-20250219,oauth-2025-04-20,context-management-2025-06-27,prompt-caching-scope-2026-01-05`)
and `x-app: cli`, sending `thinking: {"type":"adaptive","display":"summarized"}`
with `output_config: {"effort": E}`:

| `E` | Emitted by psi for | Result |
|---|---|---|
| `low` | `:minimal`, `:low`; `/effort low` | 200, `end_turn` |
| `medium` | `:medium`; `/effort medium` | 200, `end_turn` |
| `high` | `:high`; `/effort high` | 200, `end_turn` |
| `highest` | `:xhigh`; `/effort xhigh` | 400 `invalid_request_error` — "output_config.effort: Input should be 'low', 'medium', 'high', 'xhigh' or 'max'" |
| `xhigh`, `max` | never (reference only) | 200, `end_turn` |

The same `highest` request on `claude-sonnet-5` and `claude-opus-5-5`
returns the identical 400, so the `:xhigh` rejection is existing
cross-model behaviour, not specific to Sonnet 5.5.

Consequences:

- psi's `/thinking off` shape and its thinking-on shapes for `:minimal`
  through `:high` are accepted. psi never sends `disabled`
  (`thinking-param` returns `nil` for `:off`), so that unsupported shape
  is unreachable.
- `:xhigh` (thinking level or `/effort xhigh`) on `:sonnet-5.5` is
  rejected by the provider. psi surfaces that error without retrying,
  which is the existing behaviour `doc/configuration.md` documents for
  the `"highest"` value. Out of scope here (see Scope).
- **No request-layer change.**
- The advertised client version `2.1.280` is accepted for this model;
  **no `claude-code-version` bump.**

### Verified pricing

Source: `https://www.anthropic.com/claude-sonnet-5-5`, "Pricing — Price
per 1M tokens", fetched 2026-10-17. The same page confirms the API id.

| Per 1M tokens | Sonnet 5.5 |
|---|---|
| Input | $2 |
| Output | $10 |
| Cache read | $0.10 |
| Cache write | $2.50 |

Verified values, not placeholders.

## Decisions

1. Catalog key `:sonnet-5.5`, placed immediately after `:sonnet-5`, with
   `:id "claude-sonnet-5-5"`, `:name "Claude Sonnet 5.5"`,
   `:provider :anthropic`, `:api :anthropic-messages`,
   `:base-url "https://api.anthropic.com"`.
2. `:context-window 1000000` from `max_input_tokens` (chosen from
   evidence, per the memory's never-mirror rule).
3. `:max-tokens 128000` from `max_tokens`.
4. `:adaptive-thinking true`, `:supports-reasoning true`.
5. `:supports-images true`, `:supports-text true`.
6. `:supports-mid-conversation-system-messages true` — sanctioned
   placeholder mirroring `:sonnet-5` / `:opus-5.5`; unpublished. Same
   disposition as 267 open question 1: deferred, not a close-blocker.
7. Pricing: `:input-cost 2.0`, `:output-cost 10.0`,
   `:cache-read-cost 0.1`, `:cache-write-cost 2.5`.
8. Add `:sonnet-5.5` to `anthropic-json-schema-native-model-keys`
   (`components/ai/src/psi/ai/models.clj`), immediately after `:sonnet-5`.
9. No change to provider, request, dispatch, or model-selection code.
   Justified by the probe tables above: every request shape psi emits
   for `:off` through `:high` is accepted. The `:xhigh` → `"highest"`
   rejection already affects other models and is out of scope.

## Scope

In scope: catalog entry; native-structured-output key set; tests at the
catalog / registry / structured-output / model-selection / user-command
boundaries; the gated live provider-API target-id set
(`anthropic_models_api_test.clj` `target-model-ids`); CHANGELOG; the
`doc/tui.md` "latest" claim (see acceptance criteria).

Affected surface, no code change: `model_selection.clj` resolve-mode
pool. `:sonnet-5.5` at `:input-cost 2.0` is above the cheapest entries
(`gpt-5-nano` at `0.05`), so `:helper` / `:auto-session-name` outcomes are
unchanged — asserted by test.

`ramora/META.md`: no statement required (no id-specific policy; same
reasoning as 267).

Out of scope (record, do not fix):

- **`between_tools` thinking mode.** Anthropic's launch page tells users
  who run Sonnet with thinking off to switch to `between_tools`. psi's
  omit-on-`:off` is accepted today (probe); whether `/thinking off`
  should emit `between_tools` is a cross-model request-layer question —
  separate task if wanted.
- **`:sonnet-5` pricing discrepancy.** The Sonnet 5.5 launch page states
  Sonnet 5 is priced at $2 input / $10 output with $0.20 cache reads; the
  `:sonnet-5` catalog entry carries 3.0 / 15.0 / 0.3 / 3.75. Not
  corrected here (one intent per task); candidate follow-up.
- **Preserved thinking.** The launch page says Sonnet 5.5 "expands
  preserved thinking" (account binding). Same cross-model caveat as
  267's "Caveat: preserved thinking" — non-blocking, not re-litigated.
- **`:xhigh` → `"highest"` rejected.** The probe shows Anthropic now
  accepts `low`/`medium`/`high`/`xhigh`/`max` and rejects `highest` on
  `claude-sonnet-5-5`, `claude-sonnet-5` and `claude-opus-5-5`. Fixing
  psi's adaptive effort mapping is a cross-model request-layer change;
  candidate follow-up.
- Effort levels (`max`), context-management betas, PDF input, citations,
  batch, server tools.

## Acceptance criteria

- `registry/find-model :anthropic "claude-sonnet-5-5"` returns the entry,
  and `built-in/all-models` contains `:sonnet-5.5`.
- A dedicated `sonnet-5-5-catalog-entry-test` in
  `model_registry_test.clj` pins the **full** attribute table from
  decisions 1–7 (identity/transport keys, limits, thinking/reasoning
  flags, image/text, `:supports-mid-conversation-system-messages`, all
  four pricing values), mirroring `opus-5-5-catalog-entry-test`.
- Effective structured-output capability for the entry is Anthropic
  native JSON Schema, asserted by test.
- `/model anthropic claude-sonnet-5-5` selects the model through the user
  command path (`commands_test.clj`, mirroring
  `dispatch-model-set-claude-opus-5-5-test`).
- `claude-sonnet-5-5` is added to the gated live test's
  `target-model-ids`; the no-credential skip path stays green.
- A model-selection test asserts, with the built-in catalog and no user
  models, that `:resolve` mode for `:helper` and `:auto-session-name`
  yields `:outcome :ok`, candidate `{:provider :openai :id "gpt-5-nano"}`,
  `:ambiguous? false` (extend the existing 267 assertion if it already
  covers this; do not duplicate it).
- **Live generation proof (close-blocker, memory step 5):** two real
  agent-session turns on `claude-sonnet-5-5` succeed in one session of
  a running psi (TUI, Emacs, console session, or a runtime driven over nREPL), each
  entered through the user command path and dispatch:
  1. `/model anthropic claude-sonnet-5-5`, then `/thinking high`, then a
     prompt;
  2. `/thinking off`, then a prompt.

  Preconditions: `/effort` reports `none`. `:high` is the thinking-on
  level because the effort probe accepted the `high` it emits. `:xhigh`
  does not qualify, because its rejection is known and out of scope.
  A turn succeeds iff it completes with a non-empty assistant text reply
  and no error surfaced (no HTTP error, no error message in the
  transcript). Record the runtime surface used and each turn's result
  in `implementation.md`. These do not satisfy this criterion: a catalog
  or selection probe, or a direct provider-level call such as
  `stream-anthropic` / `build-request` from nREPL. The session path
  builds the request users actually send (system blocks, tools, cache
  control, betas), and `/thinking off` is a session command.
- `doc/tui.md` "Model, speed, and effort commands": the phrase "the
  latest Anthropic adaptive-thinking model" for `claude-opus-5-5`
  becomes "the latest Anthropic Opus model" (Sonnet 5.5 is newer, so the
  current wording becomes false). Sonnet ids are not enumerated there
  today. `doc/extension-api.md`'s definitive mid-conversation
  system-message support list gains "Claude Sonnet 5.5" (the catalog
  sets `:supports-mid-conversation-system-messages true`; 267 precedent
  `d334a8e6a`). No other doc change. `doc/configuration.md`'s `:xhigh`
  paragraph stays as is: its example models are illustrative, and its
  provider-rejection clause matches the effort probe.
- CHANGELOG `[Unreleased] → Added`: one entry naming
  `/model anthropic claude-sonnet-5-5`, in the shape of the Opus 5.5
  entry (capability facts: adaptive thinking, image + text input,
  1M-token context, native JSON-Schema structured output,
  mid-conversation system-message support). No placeholder disclosure.
- `bb test` green (modulo task 260's known baseline drift, if still
  open); `clj-kondo --lint` clean on changed files.

## Open questions

None blocking.
