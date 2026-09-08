# 264 — Displayed cost does not correspond to what the provider bills

## Goal

Stop psi from presenting a running `$` figure that does not correspond to the
amount the provider actually bills. Two distinct defects share this surface:

1. **Tier understatement (API-key path).** For models whose published pricing is
   tiered by request size, the flat catalog rates understate spend by up to 2x.
2. **Notional figure (OAuth/Codex path).** For codex-routed models the session
   is billed against the ChatGPT account's plan, not per-token API pricing, so
   the figure is not an understated bill — it is a price for a transaction that
   was never billed that way.

Either model the real billing basis, or disclose the figure's status.

## Context

Raised by the pass-3 implementation review of
`munera/open/259-add-gpt-6-astra-model/`, and widened by its pass-5 review,
which found the original framing ("understates by up to 2x") both too narrow and
possibly mis-targeted — see "Billing basis" below.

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

## Billing basis (corrects this task's original premise)

The paragraph above says the flat rates are applied "per response by every
provider", listing `codex_responses.clj:253` as "the OAuth/Codex path Astra
uses", and concludes the displayed total can understate the bill by up to 2x on
that path. That conclusion does not follow, and the defect it names is the
smaller of two.

On the OAuth/Codex path psi authenticates with a ChatGPT OAuth token and sends a
`chatgpt-account-id` header to `https://chatgpt.com/backend-api/codex/responses`
(`munera/open/259-add-gpt-6-astra-model/design.md`, Live evidence). Requests on
that backend are consumed against the ChatGPT account's **plan entitlement**,
not billed per token at API list prices. If that is so, the `$` figure the
footer renders for a codex-routed session is not a 2x-understated bill at all —
it is a notional API-price valuation of usage that was never invoiced that way,
and it can be wrong in either direction (over-stating for plan-covered usage,
under-stating nothing).

Two consequences for this task:

- **Scope is wider than tiered models.** It affects *every* codex-routed entry —
  `gpt-5.5`, `gpt-5.6-sol`/`terra`/`luna`, `gpt-6-astra`
  (`openai-oauth-codex-model-ids`, `model_registry.clj:176-179`) — regardless of
  whether that model's published pricing is tiered.
- **The fix may be mis-targeted.** Modelling the >272K tier (option 1 below)
  makes the API-key path exact while leaving the OAuth/Codex path's figure just
  as notional, and more convincingly precise.

This premise is **not verified**: it rests on how ChatGPT/Codex access is
provisioned, not on anything readable in this repo, and no billing evidence was
gathered. Verifying it (or refuting it) is the first work item — see Open
questions. Until then, both readings are live and the disclosure option must
cover both.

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
2. **Disclose the figure's status.** Leave `calculate-cost` flat and mark what
   the displayed number actually is — minimally a footer marker plus a user-doc
   note — covering **both** cases: "base-tier estimate" for tiered models on the
   API-key path, and "notional, not billed per token" for any session resolved
   onto the OAuth/Codex transport. The transport is already known at render time
   (`:api` is `:openai-codex-responses` after
   `with-openai-codex-transport`), so this needs no new catalog field for the
   second case.

Precondition for either: settle the billing basis (Open questions), since option
1 alone leaves the OAuth/Codex path unaddressed and more falsely precise.

Whichever is chosen, the decision and its rejected alternative are recorded in
the task, and `:gpt-6-astra` is the first entry brought into line.

## Out of scope

- Changing `:context-window` semantics or any catalog entry's window value —
  that is `munera/open/263-catalog-context-window-semantics/`.
- Auditing provider pricing generally, or adding a pricing-refresh mechanism.
- Anthropic long-context pricing, unless the chosen mechanism happens to cover
  it for free.

## Open questions

- **First:** does per-token API billing actually apply to OAuth/Codex requests,
  or are they consumed against the ChatGPT plan? The answer decides whether this
  task is about a 2x tier multiplier or about a figure that is notional on the
  path psi's OpenAI sessions actually use. Record the evidence either way.
- If the figure is notional on OAuth/Codex, is suppressing it better than
  qualifying it? (A qualified estimate still anchors; a suppressed one loses the
  only usage-magnitude signal in the footer.)
- Is the request-size figure `calculate-cost` would need (input tokens for the
  *whole* request, including cache reads) actually available in the usage maps
  every provider produces, or only after shaping?
- Does any other current catalog entry have published tiered pricing that psi
  flattens? (Astra is the one the 259 review established; the rest are
  unchecked.)

## Acceptance criteria

- The OAuth/Codex billing basis is verified and recorded before an option is
  chosen.
- One of the two options above is chosen, implemented, and the rejection of the
  other is recorded.
- For `gpt-6-astra`, the user-visible cost is either correct for the transport it
  was produced on, or explicitly marked with what it is (base-tier estimate;
  notional on OAuth/Codex).
- The chosen treatment covers every codex-routed entry, not only tiered ones.
- Tests cover the chosen behaviour at the `calculate-cost` boundary and at the
  surface that renders the figure.
- `CHANGELOG.md` records the user-visible change.
