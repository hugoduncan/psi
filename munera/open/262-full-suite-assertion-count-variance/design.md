# 262 — Explain the full-suite assertion-count variance

## Goal

Explain — and either eliminate or document — why `bb test` reports a
varying number of passing assertions across runs on an unchanged tree,
so that "the baseline is unchanged" is a verifiable claim rather than an
inference from the test count.

## Context

Task 259 recorded 23 full-suite runs against an unchanged tree. Across
them:

- test count was constant: 2,768
- failure count was constant: 38, in the same four tests
- passing assertion count varied: 20,166 / 20,874 / 20,875

The 709-assertion swing between the 20,166 and 20,87x clusters is the
material one; the 20,874-vs-20,875 difference is a single assertion.
Because the totals move while the test count does not, every "baseline
unchanged" claim in that task rests on the test/failure counts alone —
roughly 3.4% of the suite's assertions are unaccounted for.

Leading hypothesis (unverified): tests that gate on the environment
using the "skip early with `(is true)`" idiom keep the test count
constant while contributing a variable number of assertions. Candidate
sources include `^:integration` tests (`extensions/dev-http`, the tmux
TUI harness, `bases/main` bbin/release smoke tests) and credential-gated
provider tests (`openai_integration_test.clj`,
`anthropic_models_api_test.clj`,
`anthropic_live_structured_output_test.clj`). An alternative hypothesis
is a test that throws partway through a loop, skipping the remaining
assertions in that test without changing the test count.

Neither hypothesis has been tested; the 709 figure has not been
attributed to any specific namespace.

## Approach

Attribute the delta before deciding anything:

1. Run the suite twice on an unchanged tree, capturing per-test output
   (e.g. a kaocha reporter that emits per-var results, or Scry's
   structured result data), and diff the two runs to identify which
   vars differ in assertion count.
2. For each differing var, identify the gate (env var, credential,
   available port, tmux, CI detection) or the early-throw path.
3. Decide per source: make it deterministic, or document it as an
   expected environment-dependent contributor.

## Acceptance criteria

- The 709-assertion delta is attributed to named test vars with their
  gating conditions.
- Either the suite reports a stable assertion count on an unchanged tree
  in a fixed environment, or the environment-dependent contributors are
  documented so a future run can compute the expected total.
- The result is written where a future session validating a baseline
  will find it (test docs and/or a mementum knowledge page).

## Out of scope

- Fixing the four failing workflow prompt-contract tests (task 260).
- Removing or reclassifying integration/live tests.
- Speeding up the suite.
