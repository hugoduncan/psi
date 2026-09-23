# Steps — 267 Add Claude Opus 5.5

## Slice 1 — Catalog data

- [ ] Add `:opus-5.5` entry to `anthropic-models` in
      `components/ai/src/psi/ai/models/anthropic_catalog.clj`,
      immediately after `:opus-5`, with exactly:
      `:id "claude-opus-5-5"`, `:name "Claude Opus 5.5"`,
      `:provider :anthropic`, `:api :anthropic-messages`,
      `:base-url "https://api.anthropic.com"`,
      `:context-window 1000000`, `:max-tokens 128000`,
      `:adaptive-thinking true`, `:supports-reasoning true`,
      `:supports-images true`, `:supports-text true`,
      `:supports-mid-conversation-system-messages true`,
      `:input-cost 4.0`, `:output-cost 20.0`,
      `:cache-read-cost 0.2`, `:cache-write-cost 5.0`
- [ ] Add `:opus-5.5` to `anthropic-json-schema-native-model-keys` in
      `components/ai/src/psi/ai/models.clj`
- [ ] `clj-paren-repair` both edited files; reload in nREPL

## Slice 2 — Tests

- [ ] Add `opus-5-5-catalog-entry-test` (mirroring sibling
      `*-catalog-entry-test`s) pinning the full attribute table from
      slice 1, all sixteen keys, pricing and limits included
- [ ] Add/extend registry test asserting
      `registry/find-model :anthropic "claude-opus-5-5"` returns the
      entry
- [ ] Add structured-output test asserting the effective capability for
      `:opus-5.5` is the Anthropic native JSON-Schema capability
- [ ] Add user-command test asserting
      `/model anthropic claude-opus-5-5` selects the model through the
      user command path
- [ ] Add model-selection test: built-in catalog, no user models,
      `:resolve` mode — for each of `:helper` and `:auto-session-name`
      roles assert `:outcome :ok`, candidate
      `{:provider :openai :id "gpt-5-nano"}`, `:ambiguous? false`
      (literal-expected-value idiom of `model_selection_test.clj`)
- [ ] Add `"claude-opus-5-5"` to `target-model-ids` in
      `components/ai/test/psi/ai/providers/anthropic_models_api_test.clj`;
      verify the no-credential skip path stays green

## Slice 3 — User-visible surfaces

- [ ] Update `doc/tui.md` "Model, speed, and effort commands" bullet:
      `claude-opus-5-5` becomes the lead id, described as the latest
      Anthropic adaptive-thinking model with native JSON Schema
      structured output and mid-conversation system-message support
      (stated flatly, unhedged); `claude-opus-5` moves into the trailing
      parenthetical alongside the retained `claude-opus-4-8` clause as
      prior Opus models with the same capabilities; no id dropped
- [ ] Add CHANGELOG `[Unreleased] → Added` entry naming
      `/model anthropic claude-opus-5-5`, scoped to the new model
      (capabilities and pricing facts only, sibling-entry shape); no
      placeholder or preserved-thinking disclosure

## Slice 4 — Verification

- [ ] Run `bb test` — all green, including the model-selection
      invariance assertions and the gated live test skip path
- [ ] Run `clj-kondo --lint components/ai/src` — clean
- [ ] Verify no changes were made to provider, dispatch, or
      model-selection source (`git diff --stat` shows only catalog,
      models key set, tests, doc/tui.md, CHANGELOG)
- [ ] Update `implementation.md` with any decisions or discoveries made
      during execution
