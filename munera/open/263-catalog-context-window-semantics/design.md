# 263 — Make `:context-window` catalog semantics consistent

## Goal

Give `:context-window` one documented meaning across the whole model catalog,
and bring every entry into line with it, so that auto-compaction and the context
gauge are computed against a value that means the same thing for every model.

## Context

Raised by the pass-2 implementation review of
task 259 (add-gpt-6-astra-model), which found the catalog holds at least
two incompatible conventions for `:context-window`.

Six consumption shapes, which do **not** agree on the key's meaning. (Earlier
revisions of this section claimed first a single shape, then four, then five;
all were wrong, and the normalization chosen by this task must account for all
six.)

1. **Auto-compaction gate — total minus a fixed reserve. Operational.**
   `psi.agent-session.turn.handlers` (~246-247) records `{tokens, window}` from
   the resolved model's `:context-window`. The gate is a *fixed-reserve* rule:
   `cutoff = context-window - auto-compaction-reserve-tokens` (default `16384`,
   `components/session-state/src/psi/session_state/model.clj:243`), firing when
   `context-tokens > cutoff`.

   The rule is written at two sites, but only one is a gate.
   `psi.agent-session.statechart/threshold-reached?`
   (`components/agent-session/src/psi/agent_session/statechart.clj:60-68`, used
   at `:88`) is reached from the transition `:cond` and decides whether
   compaction happens.
   `psi.agent-session.dispatch-handlers.statechart-actions/threshold-auto-compact?`
   (`.../dispatch_handlers/statechart_actions.clj:37-45`, used at `:61`) is a
   **reason classifier**: its only caller is that namespace's
   `auto-compaction-reason`, run inside the `:on-auto-compact-triggered` handler
   (`statechart_actions.clj:207-215`) *after* the transition has fired, to label
   the run `:overflow` vs `:threshold` — and it falls back to `:threshold` when
   the predicate returns nil. Unlike the real gate it carries no agent-end
   guard. So this is a gate plus a classifier sharing one arithmetic rule, not
   two gates.

   **Evaluation point.** The gate is a transition guard (`{:event
   :session/agent-event :target :compacting :cond should-auto-compact?}`,
   `statechart.clj:126-131`), and `should-auto-compact?` →
   `auto-compaction-reason` requires `agent-end-event?` for both the `:overflow`
   and `:threshold` reasons (`statechart.clj:47-48,80,86`). The threshold is
   therefore tested only at agent-loop end, never between the provider calls
   inside a turn, while `:context-tokens` is re-recorded per response
   (`turn/handlers.clj:242-254`) and grows intra-turn. The fixed reserve
   therefore bounds overshoot at turn boundaries only; an intra-turn crossing is
   handled reactively by the `:overflow` reason (`context-overflow-error?`,
   `components/session-state/src/psi/session_state/model.clj:489-496`). This
   matters for the normalization: a max-input convention makes the reserve the
   *only* proactive margin, and it is not evaluated where the growth happens.

   ⚠ An earlier revision of this section named
   `psi.session-state.model/context-fraction-used` →
   `above-compaction-threshold?` (`model.clj:329-340`) as the gate. That is
   false: `above-compaction-threshold?` has **no production callers**
   (`rg above-compaction` finds only its definition and four test assertions),
   and `context-fraction-used` feeds the *displayed* fraction
   (`resolvers/session.clj:330` → `:psi.agent-session/context-fraction`,
   `introspection.clj:49`), i.e. it belongs with consumers 2/5. The distinction
   matters to this task's chosen convention: a fixed reserve is a **total-shaped**
   reading, and it is unforgiving — see Consequences.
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
   This consumer is the one most damaged by the drift: it compares the four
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
6. **Extension turn-augmentation projection — third-party contract.**
   `psi.agent-session.dispatch-effects` places the raw value in the projection
   passed to pre-turn extension turn augmenters:
   `:turn-augmentation/session {… :context-tokens … :context-window …}`
   (`components/agent-session/src/psi/agent_session/dispatch_effects.clj:414-421`),
   the documented input for augmenters registered under
   `:psi.capability/turn-augmentation` (`doc/extensions.md:255-290`;
   `extensions/context-manager/src/extensions/context_manager.clj:42,675`
   consumes other keys of the same map). Distinct from consumer 5 — a different
   key on a different contract, read by an audience that is untrusted by design.
   No extension reads it today (`rg context-window extensions/` is empty), so
   normalization would change an extension-facing contract's meaning with no
   in-repo caller to fail.

So, across all six: the operational consumer reads a **total minus a fixed
reserve**, one diagnostic consumer reads a **total**, the user-visible consumer
reads an **input budget**, one treats the value as a cross-model comparable, one
publishes it as an interface attribute that the agent itself is told to reason
with, and one hands it across the extension boundary as a third-party contract.
A pricing boundary is not a consumption shape at all — yet `272000` was chosen
as one (see below), which is why the drift exists.

Conventions actually present in the catalog — **four**, not three (an earlier
revision of this section counted three, omitting `1000000`):

| Entries | Value | Convention |
| --- | --- | --- |
| `:gpt-5`, `:gpt-5.1`, `:gpt-5.2` (and others at `400000`) | `400000` | total advertised window (272000 input + 128000 output) |
| `:gpt-5.6-sol`/`terra`/`luna` and the codex group | `272000` | flat-pricing tier boundary, chosen by `munera/closed/246-add-codex-gpt-5-6-variants-sol-terra-luna/design.md`; their real window is 1.05M |
| `:gpt-5.5`, `:gpt-5.6` (`models.clj:370,386`); `claude-opus-4-7`, `claude-opus-4-8`, `claude-opus-5`, `claude-fable-5`, `claude-sonnet-5` (`models/anthropic_catalog.clj:161,179,197,215,233`) | `1000000` | round-number advertised window; the largest value in the catalog |
| `:gpt-6-astra` | `922000` | max input tokens (set by task 259 to match the consumer semantics) |

The `1000000` row exposes an **intra-family** contradiction the three-convention
count hid: `gpt-5.5` (`1000000`) and `gpt-5.6-sol`/`terra`/`luna` (`272000`) are
all OpenAI codex-routed ids in the same `openai-oauth-codex-model-ids` set
(`model_registry.clj:180`), yet differ by 3.7x under one label.

Consequences of the drift, computed against the *real* fixed-reserve gate
(`cutoff = window - 16384`), which is far less forgiving than the fraction rule
this section previously assumed:

- Entries storing a **total** gate compaction past the model's real input limit,
  and with a fixed reserve they may never gate at all. This is a live defect, not
  a theoretical one: every `400000` entry cuts over at `383616`, i.e. 111,616
  tokens *beyond* those models' 272,000 max input — the API refuses the request
  before psi ever compacts. A 0.8-fraction rule would have gated them at
  `320000` and masked the problem. This task must therefore treat the gate
  correction as in-scope alongside the value normalization.
- Entries storing a **pricing tier** gate compaction far earlier than necessary,
  wasting usable context.
- The footer shows users four different kinds of number under one label.
- Declarative model queries (`{:criterion :context-window :at-least N}`) rank
  models against incommensurable figures — e.g. `:at-least 1000000` admits the
  seven `1000000` entries and eliminates `gpt-6-astra` (advertised at 1.05M) and
  the `sol`/`terra`/`luna` group (also 1.05M), so provider-equivalent models fall
  on opposite sides of the same threshold.

- And because the value is published as `:psi.agent-session/context-window` and
  advertised to the agent in the system prompt, the agent reasons about its own
  remaining context using a figure that means max-input for one model and a
  pricing tier for the next; any normalization changes that attribute for
  RPC/emacs clients too.
- The same figure crosses the extension boundary in
  `:turn-augmentation/session`, so normalization silently redefines a
  third-party contract. Nothing in this repo reads it, so no test can fail —
  the change must be announced rather than detected.

### User-authored writer surface (the definition cannot be catalog-only)

`:context-window` is not written solely by this repo's catalogs: users author it
for custom providers, and those models reach every consumer above.
`psi.ai.user-models` carries its own closed `ModelDef` schema with
`[:context-window {:optional true} [:maybe pos-int?]]`
(`components/ai/src/psi/ai/user_models.clj:48`) and its own `model-defaults`
`:context-window 128000` (`:79`), and `merge-custom-models`
(`components/ai/src/psi/ai/model_registry.clj:32-40`) merges those entries into
the same catalog that feeds the auto-compaction gate. The authoring
documentation states no definition at all, and its worked examples model the
**total** convention — `doc/custom-providers.md:327` pairs
`:context-window 1000000` with a 384000 `:max-tokens`, and the only accuracy
caveat present (`:379`) concerns pricing figures.

Consequence for this task: a normalization scoped to the built-in catalog
regenerates the drift through the next `models.edn`, so the acceptance criterion
"every catalog entry matches the definition" is satisfiable while the defect
persists.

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
- Correct the auto-compaction gate against the chosen definition. The arithmetic
  is written verbatim at two sites — the gate `statechart.clj:60-68` and the
  reason classifier `statechart_actions.clj:37-45` (see Context consumer 1: one
  gate, one classifier, not two gates) — which should be reconciled to a single
  shared predicate, keeping the classifier's distinct role. Its fixed `16384`
  reserve is only safe if the window is a max-input figure, so the cutoff must be
  re-checked against every corrected entry — today the `400000` entries gate at
  `383616`, past their 272,000 input limit.
- Decide whether the reserve remains adequate given *when* the gate runs. It is
  evaluated only at agent-end (Context consumer 1), so under a max-input
  convention a session can cross the true input ceiling mid-turn and reach the
  reactive `:overflow` path instead of compacting. Either accept that (and record
  it), or the definition work must be paired with an intra-turn evaluation point
  or a proportional reserve — decide explicitly rather than inheriting it.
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
- Extend the definition to the **user-authored writer surface**, or the drift
  returns through custom providers: state it on `psi.ai.user-models`'s
  `ModelDef` `:context-window` (`user_models.clj:48`), re-check its
  `model-defaults` `128000` (`:79`) against the chosen convention, and document
  it in `doc/custom-providers.md` — whose worked examples currently model the
  total convention (`:178,233,327`) with no definition given. Decide there
  whether custom models carrying an out-of-convention value are corrected,
  validated at load, or merely documented.
- Announce the extension-contract change: the value crosses to untrusted turn
  augmenters via `:turn-augmentation/session`
  (`dispatch_effects.clj:414-421`, documented at `doc/extensions.md:255-290`).
  No in-repo consumer reads it, so this fallout cannot be caught by tests and
  must be handled in `doc/extensions.md` and the changelog.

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
- Changing the compaction algorithm itself, or re-tuning the
  `:auto-compaction-reserve-tokens` default. (Reconciling the gate predicate with
  the classifier that duplicates its arithmetic, re-checking the cutoff against
  normalized windows, and *deciding* whether the agent-end evaluation point
  leaves the reserve adequate all *are* in scope — see above; choosing a
  different reserve value or compaction algorithm is not.)

## Acceptance criteria

- One written definition of `:context-window` exists in the source tree, and it
  is reachable from every place the key is *written*: the built-in catalogs,
  `psi.ai.user-models`'s `ModelDef`, and `doc/custom-providers.md`.
- Every catalog entry's `:context-window` matches that definition, with the
  provider-doc figure cited per corrected entry.
- The custom-model path is decided and recorded: `user-models`' `128000`
  default is confirmed or corrected against the definition, and out-of-convention
  user values are either corrected, validated at load, or explicitly documented
  as the author's responsibility.
- The extension-facing `:turn-augmentation/session` contract change is
  documented in `doc/extensions.md` and the changelog, since no test can detect
  it.
- Pinning tests updated; `bb test` and `clj-kondo` clean.
