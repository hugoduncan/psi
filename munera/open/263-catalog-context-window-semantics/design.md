# 263 — Make `:context-window` catalog semantics consistent

## Goal

Give `:context-window` one documented meaning across the whole model catalog,
and bring every entry into line with it, so that auto-compaction and the context
gauge are computed against a value that means the same thing for every model.

## Context

Raised by the pass-2 implementation review of
`munera/open/259-add-gpt-6-astra-model/`, which found the catalog holds at least
two incompatible conventions for `:context-window`.

Single consumption shape (there is no other):

- `psi.agent-session.turn.handlers` (~246-247) records `{tokens, window}` from
  the resolved model's `:context-window`.
- `psi.session-state.model/context-fraction-used`
  (`components/session-state/src/psi/session_state/model.clj:329-336`) divides
  the conversation/history token estimate
  (`psi.agent-session.compaction/estimate-context-tokens`) by it.
- `above-compaction-threshold?` (same file, 337-340) gates auto-compaction on
  that fraction; `psi.app-runtime.footer` renders it.

So the value is consumed as an **input budget**. Nothing reads it as a total
window or as a pricing boundary.

Conventions actually present in `components/ai/src/psi/ai/models.clj`:

| Entries | Value | Convention |
| --- | --- | --- |
| `:gpt-5`, `:gpt-5.1`, `:gpt-5.2` (and others at `400000`) | `400000` | total advertised window (272000 input + 128000 output) |
| `:gpt-5.6-sol`/`terra`/`luna` and the codex group | `272000` | flat-pricing tier boundary, chosen by `munera/closed/246-add-codex-gpt-5-6-variants-sol-terra-luna/design.md`; their real window is 1.05M |
| `:gpt-6-astra` | `922000` | max input tokens (set by task 259 to match the consumer semantics) |

Consequences of the drift: entries storing a total gate compaction *later* than
the model's real input limit (risking an API-side context error before psi
compacts); entries storing a pricing tier gate compaction far earlier than
necessary (wasting usable context).

## Scope (proposed)

- Document the semantic — input budget — at the schema/catalog level
  (`psi.ai.schemas`, and a comment at the `models.clj` catalog head).
- Audit every catalog entry (`models.clj`, `models/anthropic_catalog.clj`)
  against provider docs and correct entries that store a total or a pricing
  tier.
- Decide whether the flat-pricing concern that drove `272000` in task 246 needs
  its own field (e.g. an explicit pricing-tier threshold) rather than being
  encoded in `:context-window`. If yes, that is a separate task, not this one.
- Update the affected pinning tests in
  `components/ai/test/psi/ai/model_registry_test.clj` together with each entry.

## Out of scope

- Modelling tiered pricing itself.
- Changing compaction thresholds or the compaction algorithm.

## Acceptance criteria

- One written definition of `:context-window` exists in the source tree.
- Every catalog entry's `:context-window` matches that definition, with the
  provider-doc figure cited per corrected entry.
- Pinning tests updated; `bb test` and `clj-kondo` clean.
