# 263 — Make `:context-window` catalog semantics consistent

## Goal

Give `:context-window` one documented meaning across the whole model catalog,
and bring every entry into line with it, so that auto-compaction and the context
gauge are computed against a value that means the same thing for every model.

## Context

Raised by the pass-2 implementation review of
`munera/open/259-add-gpt-6-astra-model/`, which found the catalog holds at least
two incompatible conventions for `:context-window`.

Four consumption shapes, which do **not** agree on the key's meaning. (An
earlier revision of this section claimed a single shape; that was wrong, and the
normalization chosen by this task must account for all four.)

1. **Compaction gate — input budget. Operational.**
   `psi.agent-session.turn.handlers` (~246-247) records `{tokens, window}` from
   the resolved model's `:context-window`;
   `psi.session-state.model/context-fraction-used`
   (`components/session-state/src/psi/session_state/model.clj:329-336`) divides
   the conversation/history token estimate
   (`psi.agent-session.compaction/estimate-context-tokens`) by it; and
   `above-compaction-threshold?` (same file, 337-340) gates auto-compaction on
   that fraction.
2. **Footer gauge — input budget. User-visible.**
   `psi.app-runtime.footer/footer-context-text`
   (`components/app-runtime/src/psi/app_runtime/footer.clj:81-87`) renders the
   *raw value* as the displayed window (`N%/272K`), so any normalization
   silently changes a figure users read.
3. **Model-query criterion — comparable magnitude. Authored specs.**
   `psi.ai.model-selection` publishes it as a candidate fact
   (`components/ai/src/psi/ai/model_selection.clj:107`) and
   `candidate-attribute` (same file, 284-289) makes it selectable, so
   `{:criterion :context-window :at-least N}` is a valid authored workflow spec
   shape (exercised at
   `components/workflow-step-session-config/test/psi/workflow_step_session_config/core_test.clj:410-416`).
   This consumer is the one most damaged by the drift: it compares the three
   conventions below as if they were commensurable.
4. **Request-shape headroom — total window. Diagnostic.**
   `psi.agent-session.resolvers.telemetry/compute-request-shape`
   (`components/agent-session/src/psi/agent_session/resolvers/telemetry.clj:598`)
   computes `headroom = context-window - est-tokens - max-output-tokens`,
   reserving output *inside* the window. Nothing gates on `headroom-tokens`
   (only EQL/telemetry tests read it), but if the catalog standardizes on max
   input, this computation double-subtracts the output allowance and should be
   corrected as part of the normalization.

So the operational and user-visible consumers read an **input budget**, one
diagnostic consumer reads a **total**, and one treats the value as a
cross-model comparable. A pricing boundary is not a consumption shape at all —
yet `272000` was chosen as one (see below), which is why the drift exists.

Conventions actually present in `components/ai/src/psi/ai/models.clj`:

| Entries | Value | Convention |
| --- | --- | --- |
| `:gpt-5`, `:gpt-5.1`, `:gpt-5.2` (and others at `400000`) | `400000` | total advertised window (272000 input + 128000 output) |
| `:gpt-5.6-sol`/`terra`/`luna` and the codex group | `272000` | flat-pricing tier boundary, chosen by `munera/closed/246-add-codex-gpt-5-6-variants-sol-terra-luna/design.md`; their real window is 1.05M |
| `:gpt-6-astra` | `922000` | max input tokens (set by task 259 to match the consumer semantics) |

Consequences of the drift: entries storing a total gate compaction *later* than
the model's real input limit (risking an API-side context error before psi
compacts); entries storing a pricing tier gate compaction far earlier than
necessary (wasting usable context); the footer shows users three different kinds
of number under one label; and declarative model queries
(`{:criterion :context-window :at-least N}`) rank models against incommensurable
figures — e.g. `:at-least 1000000` eliminates `gpt-6-astra` and the
`sol`/`terra`/`luna` group, all of which OpenAI advertises at 1.05M.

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
- Correct the consumers that contradict the chosen definition. If the definition
  is max input, `compute-request-shape`'s
  `headroom = context-window - est-tokens - max-output-tokens`
  (`resolvers/telemetry.clj:598`) double-subtracts the output allowance and must
  drop the `max-output-tokens` term.
- Check the user-visible and query consumers for fallout: the footer figure
  (`footer.clj:81-87`) changes for every corrected entry, and any authored
  workflow spec using `{:criterion :context-window :at-least N}` must be
  re-checked against the normalized values.

## Out of scope

- Modelling tiered pricing itself.
- Changing compaction thresholds or the compaction algorithm.

## Acceptance criteria

- One written definition of `:context-window` exists in the source tree.
- Every catalog entry's `:context-window` matches that definition, with the
  provider-doc figure cited per corrected entry.
- Pinning tests updated; `bb test` and `clj-kondo` clean.
