# Plan

## Approach

Implement `gpt-6-astra` as one vertical model-support slice, following the
existing `gpt-5.6-sol`/`terra`/`luna` catalog, OAuth/Codex routing, capability,
test, and documentation patterns.

1. **Catalog and capability.** Add the exact 14-field `:gpt-6-astra` entry from
   `design.md` immediately after `:gpt-5.6-luna` in
   `components/ai/src/psi/ai/models.clj`. Add its key to
   `openai-chat-completions-native-model-keys` so the catalog form exposes the
   native Chat Completions structured-output capability. Do not model features
   or tiered pricing for which the catalog has no representation.
2. **OAuth/Codex policy.** Add the verbatim model id only to
   `openai-oauth-codex-model-ids` in
   `components/ai/src/psi/ai/model_registry.clj`. Preserve the unsupported set
   and all other routing policy. This makes OAuth-backed runtime resolution use
   the established Codex transport while API-key/no-OAuth resolution retains
   the catalog's Chat Completions transport.
3. **Executable proof.** Extend the sibling-oriented tests at each required
   boundary: exact catalog metadata and lookup; native structured output;
   OAuth runtime shaping to Codex; positive turn preflight; and `/model` picker
   offer plus selection acceptance. Reuse the existing real seams and test
   support rather than introducing mocks or new production dispatch paths.
4. **User-facing coherence.** Add an `[Unreleased]` Added changelog entry and
   update all five enumerated user-doc OAuth/Codex model lists to include
   `gpt-6-astra`, preserving the distinction between catalog transport and
   OAuth runtime transport.
5. **Validation and review.** Repair/format changed Clojure files, run focused
   tests for every touched test namespace, lint touched Clojure paths, run the
   complete test suite, and review the final diff against the exact design
   table and documentation list.

## Key decisions

- The design's resolved metadata table is authoritative and is copied exactly;
  no dated alias or additional catalog keys are introduced.
- `gpt-6-astra` is sent verbatim. OAuth routing uses the existing
  `openai-oauth-codex-model-ids` join point; no surface-specific route literal
  or compatibility adapter is added.
- Structured output has two intentional proofs: native Chat Completions
  capability on the catalog model and Codex native capability after OAuth
  runtime resolution.
- Existing parameterized sibling tests may be extended when that keeps the
  assertion clear; the 14-field catalog test remains dedicated to Astra
  so metadata drift is immediately visible. That test asserts the 14 authored
  fields individually on the `find-model` result (the sibling precedent's
  shape, since `find-model` returns the annotated map with extra derived keys)
  and additionally asserts the key set of the authored `models.clj` entry, which
  is what proves the design's "No other keys are added".
- Live probing is not repeated during implementation: `design.md` records the
  successful direct OAuth backend proof and explicitly excludes gated live-test
  changes.

## Risks

- `:context-window` is set to psi's *input* budget: the entry carries the
  922,000 max-input figure, not the 1,050,000 advertised total. The risk is
  substituting that total. The live auto-compaction gate is a **fixed-reserve**
  rule — `psi.agent-session.statechart/threshold-reached?` (`statechart.clj:60-68`)
  and `…dispatch-handlers.statechart-actions/threshold-auto-compact?`
  (`statechart_actions.clj:37-45`) both fire when
  `context-tokens > context-window - auto-compaction-reserve-tokens` (default
  `16384`) — so `922000` gates at `905616`, just inside the API's input limit,
  while `1050000` gates at `1033616` and never fires before the request is
  refused. (`psi.session-state.model/above-compaction-threshold?` is *not* the
  gate: it has no production callers; `context-fraction-used` feeds the displayed
  fraction only.) The exact-map test must pin `:context-window 922000` and
  `:max-tokens 128000` separately. Note the key has six consumers that read it
  differently (auto-compaction gate: total minus a fixed reserve; footer: input
  budget; telemetry request-shape headroom: total; model-selection: a selectable
  comparable; the published `:psi.agent-session/context-window` EQL attribute,
  which the system prompt advertises to the agent: an interface figure read by
  RPC/emacs clients and by the agent's own self-introspection; and the
  `:turn-augmentation/session` projection passed to untrusted extension turn
  augmenters (`dispatch_effects.clj:414-421`): a third-party input contract) —
  the value is
  chosen against the auto-compaction gate because it is the only consumer that
  changes runtime behaviour; see design.md's
  "`:context-window` semantics (resolved)". Nearby entries are not precedent:
  the catalog holds three other conventions (totals at `400000`, a flat-pricing
  tier at `272000`, a `1000000` round window on `gpt-5.5`/`gpt-5.6` and five
  Anthropic entries), tracked by task 263 (catalog-context-window-semantics).
- OAuth routing and structured-output capability are independent mechanisms;
  testing only the resolved transport could miss capability drift. Assert both
  catalog and OAuth-resolved effective capabilities.
- Picker offer coverage alone does not prove selection acceptance, and isolated
  registry coverage does not prove turn-preflight composition. Preserve both
  positive boundary tests, mirroring the sibling regression coverage.
- Fixed documentation lists can drift. Update the five design-named files and
  perform a repository search for OAuth/Codex model-list prose before final
  review.
- Published long-context pricing is tiered while the catalog is flat. Encode
  only the base values fixed by the design and avoid implying that the catalog
  models the >272K multiplier.
- The worktree contains an unrelated modification to
  `.psi/skills/task-design/SKILL.md`; implementation and commits must not alter
  or include it.

## Slice order

1. Add the catalog entry and native Chat Completions capability membership.
2. Add OAuth/Codex runtime-policy membership.
3. Add catalog, lookup, structured-output, and OAuth-resolution tests.
4. Add turn-preflight and `/model` offer/accept path tests.
5. Update CHANGELOG and the five user-documentation sites.
6. Run focused validation, full tests, lint, and final coherence review.
