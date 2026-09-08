# 263 — Make `:context-window` catalog semantics consistent

## Goal

Give `:context-window` one documented meaning across the whole model catalog,
and bring every entry into line with it, so that auto-compaction and the context
gauge are computed against a value that means the same thing for every model.

## Context

Raised by the pass-2 implementation review of
`munera/open/259-add-gpt-6-astra-model/`, which found the catalog holds at least
two incompatible conventions for `:context-window`.

Five consumption shapes, which do **not** agree on the key's meaning. (Earlier
revisions of this section claimed first a single shape, then four; both were
wrong, and the normalization chosen by this task must account for all five.)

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
5. **Published EQL attribute — interface. Agent- and client-visible.**
   The raw value is exposed as `:psi.agent-session/context-window` by
   `agent-session-context-usage`
   (`components/agent-session/src/psi/agent_session/resolvers/session.clj:325,329`)
   and the canonical telemetry resolver (`resolvers/telemetry.clj:30`), queried
   by the session-status command (`commands.clj:57`), and advertised to the
   agent by the system prompt
   (`components/prompt-assets/src/psi/prompt_assets/system_prompt.clj:51,312`).
   Consumer 2 is only one client of this attribute: RPC/emacs clients and the
   agent's own self-introspection read it directly, so normalization is a
   change to a published interface, not to an internal number.

So the operational and user-visible consumers read an **input budget**, one
diagnostic consumer reads a **total**, one treats the value as a cross-model
comparable, and one publishes it as an interface attribute that the agent itself
is told to reason with. A pricing boundary is not a consumption shape at all —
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
`sol`/`terra`/`luna` group, all of which OpenAI advertises at 1.05M. And because
the value is published as `:psi.agent-session/context-window` and advertised to
the agent in the system prompt, the agent reasons about its own remaining
context using a figure that means max-input for one model and a pricing tier for
the next; any normalization changes that attribute for RPC/emacs clients too.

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
- Check the user-visible, query and interface consumers for fallout: the footer
  figure (`footer.clj:81-87`) changes for every corrected entry, any authored
  workflow spec using `{:criterion :context-window :at-least N}` must be
  re-checked against the normalized values, and the published
  `:psi.agent-session/context-window` attribute changes for every EQL client —
  so the chosen definition must be stated where the attribute is documented
  (system prompt token-usage attrs, `system_prompt.clj:51,312`) and not only in
  the catalog.

## Transport dimension (must be reconciled)

This task frames `:context-window` as **one value per catalog entry**. That
framing is itself in question: `with-openai-codex-transport`
(`components/ai/src/psi/ai/structured_output.clj:83-95`) re-shapes a model onto
the ChatGPT/Codex backend without touching `:context-window`, so every id in
`openai-oauth-codex-model-ids` executes against
`https://chatgpt.com/backend-api/codex/responses` while carrying a window taken
from the Chat Completions API docs. Standardizing on "max input per provider API
docs" here would make those entries *more* confidently wrong on the transport
they actually run on. Tracked by
`munera/open/265-transport-aware-context-window/`; the definition this task
writes must state whether the key belongs to the model or to the
(model, transport) pair.

## Out of scope

- Establishing the codex backend's accepted input window — that is
  `munera/open/265-transport-aware-context-window/`.
- Modelling tiered pricing itself.
- Changing compaction thresholds or the compaction algorithm.

## Acceptance criteria

- One written definition of `:context-window` exists in the source tree.
- Every catalog entry's `:context-window` matches that definition, with the
  provider-doc figure cited per corrected entry.
- Pinning tests updated; `bb test` and `clj-kondo` clean.
