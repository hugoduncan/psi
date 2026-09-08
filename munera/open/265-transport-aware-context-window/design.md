# 265 — `:context-window` is transport-blind for OAuth/Codex-routed models

## Goal

Make the `:context-window` a model carries at execution time correspond to the
transport it actually executes on, or record evidence that the API-documented
figure is valid for the ChatGPT/Codex backend too. Today the value is taken from
the Chat Completions API docs and is carried unchanged onto a different backend
whose accepted input window is unevidenced.

## Context

Raised by the pass-5 implementation review of
`munera/open/259-add-gpt-6-astra-model/`.

`structured-output/with-openai-codex-transport`
(`components/ai/src/psi/ai/structured_output.clj:83-95`) is the single owner of
the "how a model becomes codex" rule. It overrides exactly three things:

```clojure
(-> model
    (assoc :api openai-codex-api
           :base-url openai-codex-base-url)
    with-openai-codex-native-capability)
```

It deliberately does not touch `:context-window`, and nothing else on the codex
path does either (grep: the only writers of the key are the catalogs and
`user_models.clj`; `turn/handlers.clj:246-247` merely records the resolved
model's value).

Consequence for `gpt-6-astra`: the entry stores `922000`, the max-input figure
from the **Chat Completions** docs page
(`munera/open/259-add-gpt-6-astra-model/design.md`, Authoritative facts), while
under OpenAI OAuth it executes against
`https://chatgpt.com/backend-api/codex/responses`. Task 259's live evidence
proved only that the backend *accepts the id* — it recorded nothing about that
backend's accepted input window. Since psi's runtime OpenAI credential is an
OAuth token and no API key is present, the codex path is the path this entry
actually runs on, and it is exactly the consumer the `922000` choice was
justified against: the auto-compaction safety gate
(`psi.session-state.model/above-compaction-threshold?`). If the codex backend's
window is smaller than the API's, compaction gates *late* on the only path in
use — the failure mode the 259 pass-2 decision existed to prevent.

This is catalog-wide, not Astra-specific. Every id in
`openai-oauth-codex-model-ids` (`components/ai/src/psi/ai/model_registry.clj:176-179`)
inherits the same behaviour, and their stored windows disagree wildly with each
other already: `gpt-5.5` → `1000000`, `gpt-5.6-sol`/`terra`/`luna` → `272000`,
`gpt-6-astra` → `922000` (`components/ai/src/psi/ai/models.clj`).

`munera/open/263-catalog-context-window-semantics/` is the catalog-wide
normalization task, but it frames the problem as **one value per catalog entry**
and has no transport dimension at all. If 263 lands first and standardizes on
"max input per the provider API docs", it will make every codex-routed entry
*more* confidently wrong on the codex transport. 263 and this task must agree on
whether `:context-window` is a property of the model or of the (model,
transport) pair.

## Open questions

- What input window does `https://chatgpt.com/backend-api/codex/responses`
  actually accept for each codex-routed id? No documented figure is known, and
  the empirical probe is expensive (it requires sending near-window-sized
  requests). Is there a cheaper signal — e.g. a structured 4xx error naming the
  limit when a request exceeds it?
- Does the codex backend enforce a *plan*-level context limit that varies by
  ChatGPT subscription tier, in which case the correct value is not derivable
  from the catalog at all and must be treated as unknown/conservative?

## Scope (proposed)

Pick one; they are alternatives.

1. **Evidence and record.** Establish the codex backend's accepted input window
   (or that it matches the API's), and record it in the catalog head comment and
   in 263's definition, so the current transport-blind behaviour is a documented
   fact rather than an assumption. Cheapest if the evidence is obtainable.
2. **Transport-aware resolution.** Let a catalog entry carry a per-transport
   window override and have `with-openai-codex-transport` apply it, the same way
   it already overrides `:api`/`:base-url`/capability. Keeps the single-owner
   rule intact and localizes the change to one function plus the entries that
   need an override.
3. **Conservative floor.** If no evidence is obtainable, apply the smallest
   defensible window on the codex transport, accepting wasted context in
   exchange for never gating compaction past the real limit.

## Out of scope

- Normalizing the catalog's existing `:context-window` conventions — that is
  `munera/open/263-catalog-context-window-semantics/`. This task supplies the
  transport dimension that 263's definition must account for.
- Tiered pricing and cost display
  (`munera/open/264-tiered-pricing-cost-understatement/`).
- Adding or changing any model's catalog membership or OAuth policy.

## Acceptance criteria

- The repo states, in one place, whether `:context-window` is a property of the
  model or of the (model, transport) pair, with the codex backend's status
  evidenced or explicitly recorded as unknown.
- If option 2 or 3 is chosen: every codex-routed id resolves under OAuth to a
  window justified for that backend, with tests at the
  `resolve-runtime-model`/`with-openai-codex-transport` boundary.
- `munera/open/263-catalog-context-window-semantics/` is updated to reference
  the outcome, so its normalization cannot silently reintroduce the assumption.
- `bb test` and `clj-kondo` clean.
