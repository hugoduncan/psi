# 264 — Displayed cost can silently understate spend for tiered-priced models

## Goal

Stop psi from presenting a running cost figure that can be materially lower than
the amount the provider actually bills, for models whose published pricing is
tiered by request size. Either model the tier, or disclose that the figure is a
base-tier estimate.

## Context

Raised by the pass-3 implementation review of
`munera/open/259-add-gpt-6-astra-model/`.

psi's catalog stores exactly one flat rate per metric per model, and the cost
computation applies those rates unconditionally:

- `psi.ai.models/calculate-cost` (`components/ai/src/psi/ai/models.clj:583-600`)
  multiplies token counts by `:input-cost` / `:output-cost` /
  `:cache-read-cost` / `:cache-write-cost` with no request-size condition.
- It is called per response by every provider:
  `providers/openai/chat_completions.clj`, `providers/openai/codex_responses.clj:253`
  (the OAuth/Codex path Astra uses), `providers/anthropic/usage.clj`,
  `providers/anthropic.clj`.
- The result is accumulated into `:psi.agent-session/usage-cost-total` and
  rendered to the user as `$%.3f`
  (`components/app-runtime/src/psi/app_runtime/footer.clj:110`), with no
  qualifier marking it an estimate.

OpenAI bills `gpt-6-astra` at **2x input, 2x cached input, and 1.5x output for
the whole request** once the request exceeds 272K input tokens
(`munera/open/259-add-gpt-6-astra-model/design.md`, Authoritative facts).

Why Astra is the first entry where this bites in ordinary use: its
`:context-window` is `922000` (the model's max input, resolved by task 259 to
match psi's input-budget consumption semantics), so auto-compaction lets a
conversation grow well past 272K input tokens by design. The sibling
`gpt-5.6-sol`/`terra`/`luna` entries store `272000` — a value task 246 chose *as*
the flat-pricing tier boundary — so they stay inside the base tier by
construction and the flat rate is correct for them.

Consequence: for Astra the displayed total can understate actual spend by up to
2x, and the understatement grows precisely in the long sessions where users are
most likely to be watching the figure.

Nothing currently tracks this. Task 259 lists tiered pricing as *out of scope*
(i.e. unmodelled), which is not the same as *undisclosed*, and
`munera/open/263-catalog-context-window-semantics/` explicitly excludes
"Modelling tiered pricing itself".

## Scope (proposed)

Pick one of the following; they are alternatives, not a sequence.

1. **Model the tier.** Add an optional pricing-tier representation to the
   catalog schema (e.g. a threshold plus per-metric multipliers), have
   `calculate-cost` apply it from the request's input tokens, and populate it for
   `:gpt-6-astra`. Highest fidelity; touches the catalog schema, every catalog
   consumer that assumes flat fields, and the cost tests.
2. **Disclose the estimate.** Leave `calculate-cost` flat and mark the displayed
   figure as a base-tier estimate for models that carry tiered pricing —
   minimally a catalog flag plus a footer marker, and a user-doc note.

Whichever is chosen, the decision and its rejected alternative are recorded in
the task, and `:gpt-6-astra` is the first entry brought into line.

## Out of scope

- Changing `:context-window` semantics or any catalog entry's window value —
  that is `munera/open/263-catalog-context-window-semantics/`.
- Auditing provider pricing generally, or adding a pricing-refresh mechanism.
- Anthropic long-context pricing, unless the chosen mechanism happens to cover
  it for free.

## Open questions

- Is the request-size figure `calculate-cost` would need (input tokens for the
  *whole* request, including cache reads) actually available in the usage maps
  every provider produces, or only after shaping?
- Does any other current catalog entry have published tiered pricing that psi
  flattens? (Astra is the one the 259 review established; the rest are
  unchecked.)

## Acceptance criteria

- One of the two options above is chosen, implemented, and the rejection of the
  other is recorded.
- For `gpt-6-astra`, the user-visible cost is either tier-correct or explicitly
  marked as a base-tier estimate.
- Tests cover the chosen behaviour at the `calculate-cost` boundary and at the
  surface that renders the figure.
- `CHANGELOG.md` records the user-visible change.
