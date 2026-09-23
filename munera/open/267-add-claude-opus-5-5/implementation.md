# Implementation notes — 267

## Review log

- architectural review added 3 new design steps

Context loaded for the review (useful for later passes):

- `:opus-5.5` as a catalog key and "entry is pure keyed data" hold for the
  catalog/structured-output sites: `anthropic_catalog.clj` entries are uniform
  maps and `anthropic-json-schema-native-model-keys` in `models.clj` is a plain
  key set; nothing dispatches on model identity.
- The one place the "pure keyed data" premise leaks is thinking: adaptive
  thinking is selected by `:adaptive-thinking`, but *disabling* thinking is an
  absence (no `thinking` key) driven by `:thinking-level :off` in
  `providers/anthropic/request.clj`, with no metadata key to forbid it. That is
  why open question 2 was classified actionable rather than deferrable.
- The only doc mentioning a concrete Opus id is `doc/tui.md`; `ramora/` and
  `.project-model/` enumerate no model ids, so no spec/meta surface needs a new
  entry.
- ambiguity review added 2 new design steps

Checked and deliberately not filed as ambiguities:

- "the gated live provider API test's target-id set" resolves to a single site,
  `target-model-ids` in `components/ai/test/psi/ai/providers/anthropic_models_api_test.clj`;
  discoverable, so not ambiguous.
- The acceptance criterion's "including the placeholder pricing" contradicts the
  verified-pricing section rather than under-specifying it; left for the
  inconsistency pass.
