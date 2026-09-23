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

These are **not** placeholders. Note they are *cheaper* than Opus 5 on
every axis (cache reads by 2.5x), so mirroring the sibling would have
overstated cost — a further instance of the "never mirror" rule that
the memory currently applies only to `:context-window`.

"Fast mode" ($8 input / $40 output, up to 2.5x speed) is a separate
serving mode, not this catalog entry; out of scope.

### Facts not published

- Mid-conversation system-message support. The launch page is an
  announcement, not an API reference, and does not mention it. Still
  open — see open question 1.

## Decisions

1. Catalog key `:opus-5.5`, placed immediately after `:opus-5`.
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
   as a sanctioned placeholder; see open question 2.
7. Pricing from the verified table above: `:input-cost 4.0`,
   `:output-cost 20.0`, `:cache-read-cost 0.2`, `:cache-write-cost 5.0`.
8. Add `:opus-5.5` to `anthropic-json-schema-native-model-keys`
   (`structured_outputs: supported`).
9. The `effort` capability (low…max) is **out of scope**: psi models no
   effort dimension today, and adding one is a cross-cutting change
   affecting every Anthropic entry. If wanted, it becomes a separate
   task.

## Scope

In scope: catalog entry, native-structured-output key set, tests at the
catalog/registry/structured-output/model-selection/user-command
boundaries, the gated live provider-API target-id set, CHANGELOG, and
any docs that *definitively enumerate* model capabilities.

Out of scope: effort levels, context-management betas, PDF input,
citations, batch; any change to provider or dispatch logic (capabilities
dispatch generically on metadata — a new model is pure keyed data).

## Acceptance criteria

- `registry/find-model :anthropic "claude-opus-5-5"` returns the entry.
- A dedicated `opus-5-5-catalog-entry-test` pins the **full** attribute
  table, including the placeholder pricing, mirroring sibling
  `*-catalog-entry-test`s.
- Effective structured-output capability for the entry is the Anthropic
  native JSON-Schema capability, asserted by test.
- `/model anthropic claude-opus-5-5` selects the model through the user
  command path, asserted by test.
- The gated live provider API test's target-id set includes
  `claude-opus-5-5`; the no-credential skip path stays green.
- `bb test` green; `clj-kondo` clean.
- CHANGELOG `[Unreleased] → Added` entry. No placeholder disclosure is
  needed (pricing and limits are verified), but it must note that
  long-running Opus 5.5 sessions may hit preserved-thinking 400s — see
  the caveat above.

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

psi violates the prefix check — measured, see below — on at least four counts, each
named explicitly by the doc as breaking: mid-session `system` prompt
rebuilds (extension prompt contributions arriving after connect),
mutating the `tools` set (per-session capability gating), client-side
compaction retaining recent turns with their thinking, and tool-result
trimming.

Consequences accepted by shipping without a fix:

- Mid-session 400s on Opus 5.5 for users on post-2026-08-31 accounts.
- Silent loss of reasoning where blocks are dropped rather than rejected.
- Not Opus-5.5-specific: Fable 5.1 enforces the same check, so psi may
  already be losing reasoning on `:fable-5` today.

Not filed as a task by user direction. Whoever picks this up owns making
psi's requests append-only in `system`, `tools`, and `messages`, or
opting into `drop_block` and alerting on
`input_transformations[].reason = "prefix_binding_mismatch"`.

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

Conclusions, all now evidence rather than inference:

1. **psi's two structural patterns both break the prefix check.**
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
   and not mentioned on the launch page. Decision 6 mirrors `:opus-5`;
   confirm against the API reference or a live probe and correct if
   wrong. Low risk: the sibling shares the adaptive-thinking generation.
2. **Thinking cannot be disabled.** The what's-new page has a
   `#thinking-cant-be-disabled` section — Opus 5.5 is "no longer
   available with 'thinking' mode switched off". Verify no psi path
   sends a thinking-disabled request for this model.
3. **Tiered pricing.** Task 264 (tiered-pricing-cost-understatement):
   if Opus 5.5 tiers above some input threshold the flat catalog rate
   understates spend. Record any finding there, do not solve it here.
4. **Transport.** Task 265 (transport-aware-context-window): confirm the
   OAuth Anthropic path carries the same 1,000,000-token input limit
   before relying on the compaction gate.
