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

### Facts not published by the endpoint

- Pricing (input / output / cache-read / cache-write).
- Mid-conversation system-message support.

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
7. Pricing mirrors `:opus-5` (5.0 / 25.0 / 0.5 / 6.25) as an explicit
   sanctioned placeholder; see open question 1.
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
- CHANGELOG `[Unreleased] → Added` entry, naming the placeholder values
  as placeholders.

## Open questions

1. **Pricing.** Unpublished at `/v1/models`. Must be confirmed against
   Anthropic's published pricing page before close, or the CHANGELOG and
   the catalog-entry test must both carry the placeholder disclosure.
   Note task 264 (tiered-pricing-cost-understatement): if Opus 5.5 has
   tiered pricing above some input threshold, the flat catalog rate
   understates spend — record the finding there rather than solving it
   here.
2. **Mid-conversation system messages.** Not reported by the endpoint.
   Confirm from provider docs or a live probe, or keep the mirrored
   value and record it as unverified.
3. **Transport.** Task 265 (transport-aware-context-window) notes that
   codex/OAuth transports may not honour the documented window. Opus 5.5
   is Anthropic-native so this is likely inert, but confirm the OAuth
   Anthropic path carries the same 1,000,000-token input limit before
   relying on the compaction gate.
