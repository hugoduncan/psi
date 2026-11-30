# 267 — Add Claude Opus 5.5

## Goal

Make Claude Opus 5.5 a selectable built-in Anthropic model, so
`/model anthropic claude-opus-5-5` resolves and runs with correct
metadata (limits, capabilities, structured output, pricing).

## Context

Anthropic published Opus 5.5. psi's catalog currently stops at
`:opus-5` / `:fable-5` / `:sonnet-5`
(`components/ai/src/psi/ai/models/anthropic_catalog.clj`).

The established procedure for this change is recorded in
`mementum/memories/add-built-in-model-procedure.md` — that memory is the
sole authority for the edit sites and the ordering; do not restate it
here. This design records only the facts specific to Opus 5.5 and the
decisions that the memory leaves open.

### Verified provider facts

Source: live `GET https://api.anthropic.com/v1/models?limit=40`, OAuth
bearer from `~/.psi/agent/auth.json` (`.anthropic.access`) plus
`anthropic-beta: oauth-2025-04-20`, executed 2026-09-23. HTTP 200.

| Fact | Value |
|------|-------|
| `id` | `claude-opus-5-5` |
| `display_name` | `Claude Opus 5.5` |
| `created_at` | 2026-09-21T16:24:00Z |
| `max_input_tokens` | 1000000 |
| `max_tokens` | 128000 |
| `thinking` | `adaptive` supported; `enabled` (budget_tokens) **not** supported |
| `structured_outputs` | supported |
| `image_input` / `pdf_input` | supported |
| `effort` | supported: low, medium, high, xhigh, max |
| `context_management` | `clear_tool_uses_20250919`, `clear_thinking_20251015`, `compact_20260112` |

The model id is therefore **verified, not inferred** — the memory's hard
close-blocker on unverified ids is already discharged.

### Verified pricing

Source: `https://www.anthropic.com/claude-opus-5-5`, "Pricing — Prices per
1M tokens", fetched 2026-09-23. The same page confirms the API id
(`claude-opus-5-5`).

| Per 1M tokens | Opus 5.5 |
|---|---|
| Input | $4 |
| Output | $20 |
| Cache read | $0.20 |
| Cache write | $5 |

These are **not** placeholders. They are lower on every axis (cache reads
by 2.5x) than the values `:opus-5` currently carries — but that baseline
is itself unverified: `:opus-5`'s catalog pricing is byte-identical to
`:opus-4.8` and `:opus-4.7`, and CHANGELOG.md records it as a placeholder
mirroring Opus 4.8 pending official publication. So this is a comparison
against a placeholder, not against a published Opus 5 price, and no claim
about the real Opus 5 / Opus 5.5 cost relationship follows from it. What
does follow is the "never mirror" rule that the memory currently applies
only to `:context-window`: mirroring the sibling here would have carried
the 4.8 placeholder forward into a model whose real prices are published.
Correcting `:opus-5`'s placeholder pricing is out of scope for this task.

"Fast mode" ($8 input / $40 output, up to 2.5x speed) is a separate
serving mode, not this catalog entry; out of scope.

### Facts not published

- Mid-conversation system-message support. The launch page is an
  announcement, not an API reference, and does not mention it. Still
  open — see open question 1.

## Decisions

1. Catalog key `:opus-5.5`, placed immediately after `:opus-5`, with the
   sibling's identity/transport keys: `:id "claude-opus-5-5"` and
   `:name "Claude Opus 5.5"` (both from the Verified provider facts
   table's `id` / `display_name` rows), `:provider :anthropic`,
   `:api :anthropic-messages`,
   `:base-url "https://api.anthropic.com"`.
2. `:context-window 1000000` — taken from `max_input_tokens`, i.e. the
   largest input the model accepts, per the memory's explicit
   "never mirror the sibling" rule. This happens to equal the `:opus-5`
   value; it is chosen from evidence, not mirrored.
3. `:max-tokens 128000` from `max_tokens`.
4. `:adaptive-thinking true`, `:supports-reasoning true` — the endpoint
   reports adaptive thinking supported and extended thinking *not*
   supported, matching the `:opus-4.7`+ shape.
5. `:supports-images true`, `:supports-text true`.
6. `:supports-mid-conversation-system-messages true` — mirrors `:opus-5`
   as a sanctioned placeholder; see open question 1.
7. Pricing from the verified table above: `:input-cost 4.0`,
   `:output-cost 20.0`, `:cache-read-cost 0.2`, `:cache-write-cost 5.0`.
8. Add `:opus-5.5` to `anthropic-json-schema-native-model-keys`
   (`structured_outputs: supported`).
9. The `effort` capability (low…max) is **out of scope**. psi does have
   an effort dimension today, but it lives in *per-request options*, not
   in model metadata: `providers/anthropic/request.clj` maps
   `:thinking-level` and `:effort-override` to the request's `effort`
   field (`thinking-level->effort`, `effort-override->effort`), and the
   TUI `/effort` command drives the override. Two gaps remain, both
   cross-cutting and neither specific to this entry: psi's ceiling is
   `:xhigh → "highest"` with no `max`, and no catalog entry *declares*
   which effort values its model accepts. Closing either means touching
   every Anthropic entry and the options→request mapping, so it becomes
   a separate task.
10. **Thinking-disabled requests are accepted as-is for this slice.**
    No provider source consulted here states whether thinking can be
    switched off on Opus 5.5 — the Verified provider facts table's
    `thinking` row is about the `enabled` (budget_tokens) shape only, and
    the launch page is silent. So this decision asserts no provider fact.
    What is **verified in psi's source** is that psi cannot express a
    mandatory-thinking constraint even if one exists: `thinking-param` in
    `providers/anthropic/request.clj` returns `nil` for
    `:thinking-level :off`, so `/thinking off` on `:opus-5.5` omits
    `thinking` entirely, and no catalog metadata key can say "thinking is
    mandatory for this model". Expressing such a constraint needs a new
    metadata key plus request-layer enforcement, which is a separate
    task. **Inferred** risk (not evidenced): if Opus 5.5 does require
    thinking, `/thinking off` sends an unsupported shape. Accepted here
    on the same basis as the preserved-thinking caveat: shipping the
    selectable entry is worth more than serialising it behind a
    capability-model change. Note this is the one place the "a new model
    is pure keyed data" premise does not hold.

    **Closure condition: none observable.** Closing the task requires no
    test, no doc sentence and no CHANGELOG mention for this decision —
    this design note is the whole record. A characterisation test would
    pin request-layer behaviour the decision itself calls wrong, and the
    behaviour is generic to `:thinking-level :off`, not specific to this
    entry. This matches the preserved-thinking caveat's disposition: both
    are recorded in this design and neither is disclosed in the CHANGELOG
    (see the CHANGELOG acceptance criterion).

## Scope

In scope: catalog entry, native-structured-output key set, tests at the
catalog/registry/structured-output/model-selection/user-command
boundaries, the gated live provider-API target-id set, CHANGELOG, and
the one doc that *definitively enumerates* model capabilities:
`doc/tui.md`, "Model, speed, and effort commands", which today calls
`claude-opus-5` "the latest Anthropic adaptive-thinking model" and
enumerates its capabilities. This change falsifies both the latest-ness
claim and the enumeration's completeness, so that passage is updated.

Affected surface, no code change intended:
`components/ai/src/psi/ai/model_selection.clj`. It is the second
consumer of built-in catalog membership — `catalog-view` builds the
resolver-facing candidate set from the registry, and `candidate-pool`
uses the *whole* catalog in `:resolve` mode, so a new entry enlarges
the pool that `rank-candidates` orders. The `:helper` and
`:auto-session-name` role policies rank by `:input-cost` then
`:output-cost` (both `:prefer :lower`), and report `:ambiguous?` when
the top two ranked candidates tie on all effective preferences.
`:opus-5.5` at `:input-cost 4.0` sits well above the catalog's cheapest
entries (across all built-in providers: `gpt-5-nano` at `0.05`, then
`gpt-5-mini` and `gpt-5.1-codex-mini` at `0.25`; the cheapest Anthropic
entries are `claude-3-5-haiku-20241022` and `claude-haiku-4-5` at
`1.0`), so it cannot enter the top two for those roles.
**Intended outcome: resolve-mode selections and `:ambiguous?` are
unchanged by this entry**, asserted by test (see acceptance criteria).

### Meta-model disposition (`ramora/META.md`)

`ramora/META.md` does carry one *per-model* policy statement (the OpenAI
catalog-exposure-vs-OAuth-runtime-support line naming `gpt-5.6`,
`gpt-5.5`, `gpt-6-astra` and the Codex path), so the precedent for
recording a model whose catalog exposure diverges from its runtime
support exists. **Decision: no META statement is required for
`:opus-5.5`.** Both divergences this design records are generic to the
Anthropic adaptive-thinking request path, not model-scoped policy:
`/thinking off` omitting `thinking` is driven by `:thinking-level :off`
for every Anthropic entry (decision 10), and preserved-thinking prefix
invalidation affects `:fable-5` and the other adaptive-thinking models
equally. The OpenAI precedent is different in kind — there a *specific*
id is unsupported on a *specific* transport, which is a per-model policy;
here no id-specific policy exists. If a follow-up ever makes a
constraint id-specific (e.g. a mandatory-thinking metadata key), that
task owns the META sentence.

Out of scope: effort levels, context-management betas, PDF input,
citations, batch; any change to provider, dispatch or model-selection
logic (capabilities dispatch generically on metadata — a new model is
pure keyed data, with the single exception recorded in decision 10).

## Acceptance criteria

- `registry/find-model :anthropic "claude-opus-5-5"` returns the entry.
- A dedicated `opus-5-5-catalog-entry-test` pins the **full** attribute
  table fixed by decisions 1–7 — identity/transport keys (`:id`,
  `:name`, `:provider`, `:api`, `:base-url`), limits,
  thinking/reasoning flags, image/text support,
  `:supports-mid-conversation-system-messages`, and all four pricing
  values — mirroring sibling `*-catalog-entry-test`s. Every attribute
  in that table is provider-verified except
  `:supports-mid-conversation-system-messages`, which is decision 6's
  sanctioned placeholder; it is pinned all the same, so the placeholder
  cannot drift unnoticed.
- Effective structured-output capability for the entry is the Anthropic
  native JSON-Schema capability, asserted by test.
- `/model anthropic claude-opus-5-5` selects the model through the user
  command path, asserted by test.
- The gated live provider API test's target-id set includes
  `claude-opus-5-5`; the no-credential skip path stays green.
- A model-selection test asserts, with the built-in catalog and no user
  models, that `:resolve`-mode selection for the `:helper` and
  `:auto-session-name` roles yields **`:outcome :ok`, candidate
  `{:provider :openai :id "gpt-5-nano"}`, and `:ambiguous? false`** for
  each role — the literal-expected-value idiom used by the existing
  `model_selection_test.clj` assertions, not a comparison against an
  unobtainable pre-change baseline. These are the pre-change values
  (measured 2026-09-23 against the current catalog), so the criterion is
  met exactly when `:opus-5.5` leaves them intact.
- `doc/tui.md`'s "Model, speed, and effort commands" bullet reaches this
  end-state: `/model anthropic claude-opus-5-5` is the lead id and is
  described as the latest Anthropic adaptive-thinking model with native
  JSON Schema structured output and mid-conversation system-message
  support; `claude-opus-5` is demoted into the trailing parenthetical
  alongside the retained `claude-opus-4-8` clause, both named as prior
  Opus models with the same capabilities. `claude-opus-5` is no longer
  called latest, and no id is dropped from the bullet.
- The doc's mid-conversation system-message claim for
  `claude-opus-5-5` is stated **flatly**, not hedged — identically to
  the sibling ids beside it. Decision 6's uncertainty is internal and is
  not surfaced to users, consistent with the CHANGELOG criterion below.
- `bb test` green; `clj-kondo` clean.
- CHANGELOG `[Unreleased] → Added` entry naming
  `/model anthropic claude-opus-5-5`. No *pricing or limits* placeholder
  disclosure is needed — those are verified; this sentence does not cover
  the decision 6 `:supports-mid-conversation-system-messages` placeholder,
  which is an internal uncertainty and is not disclosed in the CHANGELOG.
  The entry stays **scoped to the new model** — capability and pricing
  facts only, in the shape of the sibling Opus 5 / Sonnet 5 / gpt-6-astra
  entries.
- **The preserved-thinking disclosure is deferred, not written here.**
  It describes a pre-existing, cross-model defect (`:fable-5` is equally
  affected), not the user-visible δ of this change, so it fits no
  Added/Changed/Fixed/Removed category for this entry. It travels with
  the unfiled follow-up named in the caveat below; whoever files that
  work owns the `Fixed` entry. This task adds no CHANGELOG sentence
  about it.

## Caveat: preserved thinking (known, accepted, non-blocking)

**Decision: this task does not block on preserved thinking.** Shipping a
selectable Opus 5.5 promptly is worth more than serialising it behind a
conversation-construction change. Recorded here so the risk is explicit
rather than discovered live.

Source: `https://platform.claude.com/docs/en/build-with-claude/preserved-thinking`.

Opus 5.5 ships Fable 5.1's anti-distillation safeguard. Returned
`thinking`/`redacted_thinking` blocks are validated on `signature` two
ways:

- **Model binding** — Opus 5.5 reads blocks from Opus 5 and earlier
  Opus/Sonnet/Haiku, but not from Fable or Mythos. Failures are silent
  drops, never errors.
- **Prefix binding** — a block is valid only while the top-level
  `system` prompt, the `tools` set, and every preceding `message` are
  unchanged. Default on mismatch is a **400 `invalid_request_error`**.
  `thinking.block_binding.prefix_mismatch_behavior: "drop_block"`
  downgrades it to a drop but requires the
  `thinking-binding-controls-2026-08-01` beta header.

Outside the prefix: `effort`, `max_tokens`, `output_config`,
`tool_choice`, `metadata`, `cache_control`. Thinking blocks may be
dropped oldest-first or newest-first, but a *gap* invalidates everything
after it, and re-adding a removed block invalidates blocks produced
while it was absent.

Enforced by default only for API accounts created on or after
2026-08-31. **This is the dangerous part**: on an older account nothing
errors unless the request opts in, so a clean local run is not evidence
that psi is unaffected — the same shape as the task-247 id failure,
where local green preceded a live 4xx after close.

psi violates the prefix check on at least four counts, each named
explicitly by the doc as breaking. Two are **measured** (see the probe
table below): mid-session `system` prompt rebuilds (extension prompt
contributions arriving after connect) and mutating the `tools` set
(per-session capability gating). Two are **inferred** from the doc's
rules and psi's behaviour, with no probe run against them: client-side
compaction retaining recent turns with their thinking, and tool-result
trimming. Treat the latter two as unevidenced until probed.

Consequences accepted by shipping without a fix:

- Mid-session 400s on Opus 5.5 for users on post-2026-08-31 accounts.
- Silent loss of reasoning where blocks are dropped rather than rejected.
- Not Opus-5.5-specific: Fable 5.1 enforces the same check, so psi may
  already be losing reasoning on `:fable-5` today.

Not filed as a task by user direction. Whoever picks this up owns making
psi's requests append-only in `system`, `tools`, and `messages`, or
opting into `drop_block` and alerting on
`input_transformations[].reason = "prefix_binding_mismatch"` — and the
user-facing CHANGELOG disclosure, which this task deliberately does not
write (see the CHANGELOG acceptance criteria).

### Measured exposure (probe run 2026-09-23)

The speculation above is now measured. Method: live `claude-opus-5-5`
two-turn conversations against `POST /v1/messages`, OAuth bearer, headers
`oauth-2025-04-20,thinking-binding-controls-2026-08-01`, turn 2 replaying
turn 1's assistant `thinking` block with
`block_binding.prefix_mismatch_behavior: "drop_block"`.

| Scenario | HTTP | `input_transformations` |
|---|---|---|
| Control — prefix byte-identical | 200 | `[]` |
| Second `system` block appended (extension contribution shape) | 200 | `thinking_dropped … prefix_binding_mismatch` |
| One tool added to `tools` (capability-gating shape) | 200 | `thinking_dropped … prefix_binding_mismatch` |
| Tool added, no opt-in, no binding beta header | 200 | *(silent — no error, nothing reported)* |

Conclusions, scoped to what the table measures (the compaction and
tool-result-trimming counts above remain inferred):

1. **psi's two measured structural patterns both break the prefix check.**
   Appending a system block and adding a tool each invalidate the
   conversation's thinking. These are not edge cases in psi; they are how
   extension prompt contributions and per-session capability gating work.
2. **The control passes**, so the check is not vacuous and the failures
   above are attributable to those two edits specifically.
3. **The last row is the real finding.** On this (pre-2026-08-31)
   account the same broken request returns 200 with no error and no
   report. Reasoning is being discarded silently. No amount of local
   testing on this account will ever surface this; users on newer
   accounts get a 400 instead.
4. The beta header composes with `oauth-2025-04-20` and is observation-
   only — it changed no request behaviour, exactly as documented.

This does not change the decision to ship: on the current account psi
degrades silently rather than failing. It does raise the priority of the
follow-up work, and it means `:fable-5` is losing reasoning today.

Reproduction inputs are trivial to rebuild from the table above; no
artifacts are checked in.

## Open questions

None blocking. Remaining uncertainties, all safe to resolve after the
entry ships:

1. **Mid-conversation system messages.** Not reported by `/v1/models`
   and not mentioned on the launch page. Decision 6 mirrors `:opus-5`.
   **Disposition: deferred, no owner, not a close-blocker for this task.**
   The confirming probe is *not* work inside this task; whoever next
   touches the Anthropic catalog may confirm against the API reference or
   a live probe and correct the flag. Low risk: the sibling shares the
   adaptive-thinking generation.

   (Thinking-disabled requests were previously open question 2; they are
   now resolved in decision 10.)
2. **Tiered pricing.** Task 264 (tiered-pricing-cost-understatement):
   if Opus 5.5 tiers above some input threshold the flat catalog rate
   understates spend. Record any finding there, do not solve it here.
3. **Transport.** Task 265 (transport-aware-context-window): confirm the
   OAuth Anthropic path carries the same 1,000,000-token input limit
   before relying on the compaction gate.
