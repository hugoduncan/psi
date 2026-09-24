# Steps — 267 Add Claude Opus 5.5

## Slice 1 — Catalog + registry data

- [x] Add `:opus-5.5` entry to
      `components/ai/src/psi/ai/models/anthropic_catalog.clj` immediately
      after `:opus-5`, with the attribute table from design.md
      (`:id "claude-opus-5-5"`, `:name "Claude Opus 5.5"`,
      `:adaptive-thinking true`, `:supports-reasoning true`,
      `:supports-mid-conversation-system-messages true`,
      `:supports-images true`, `:supports-text true`,
      `:context-window 1000000`, `:max-tokens 128000`,
      `:input-cost 4.0`, `:output-cost 20.0`, `:cache-read-cost 0.2`,
      `:cache-write-cost 5.0`)
- [x] Add `:opus-5.5` to `anthropic-json-schema-native-model-keys` in
      `components/ai/src/psi/ai/models.clj`
- [x] Lint changed namespaces (`clj-kondo --lint` on both files; clean)

## Slice 2 — Tests

- [ ] Add `opus-5-5-catalog-entry-test` to
      `components/ai/test/psi/ai/model_registry_test.clj` pinning the
      full attribute table, mirroring the sibling `*-catalog-entry-test`s
- [ ] Assert `(find-model :anthropic "claude-opus-5-5")` is non-nil and
      that the model appears in `(models-for-provider :anthropic)`
- [ ] Assert the effective structured-output capability for
      `:opus-5.5` is the Anthropic native JSON-Schema capability
- [ ] Add `"claude-opus-5-5"` to `target-model-ids` in
      `components/ai/test/psi/ai/providers/anthropic_models_api_test.clj`
      (gated `^:integration`; skips without credentials)
- [ ] Run focused tests: `bb test --focus psi.ai.model-registry-test`.
      `bb test` skips `^:integration` namespaces, so also load the gated
      namespace once to prove it still compiles and skips cleanly.

## Slice 3 — User-visible surfaces

- [ ] CHANGELOG `[Unreleased] / Added` entry for Claude Opus 5.5, noting
      that long-running sessions may hit preserved-thinking behaviour
      (design caveat)
- [ ] Update the `doc/tui.md` model bullet to lead with
      `claude-opus-5-5`

## Slice 4 — Verification

- [ ] `bb test` green (or only pre-existing unrelated failures — note
      which in implementation.md)
- [ ] `git diff` on `anthropic_catalog.clj` is purely additive
      (`:opus-5`'s row unchanged)
- [ ] No provider, dispatch, or model-selection source changed
- [ ] Verify `/model anthropic claude-opus-5-5` selects the model in a
      live session
- [ ] Commit with `⚒` symbol
