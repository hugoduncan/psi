# 260 — Repair the workflow review prompt-contract baseline

## Goal

Restore a green `bb test` baseline by resolving the drift between the
review follow-up workflow prompts and the contract tests that pin their
wording.

## Context

`bb test` currently fails 38 assertions across four tests, reproducibly,
on an otherwise clean tree:

- `psi.workflow-loader.workflow-review-prompt-contract-test/review-follow-up-plan-prompt-contract-test`
- `psi.workflow-loader.workflow-review-prompt-contract-test/review-follow-up-design-prompt-contract-test`
- `psi.workflow-loader.workflow-definitions-test/review-task-prompt-artifact-targets-test`
- `psi.workflow-loader.workflow-definitions-test/review-task-plan-core-test`

Provenance (established while reviewing task 259):

- `7fa6522b0` ("Fix plan follow up", 2026-08-31) deleted 37 lines from
  `.psi/workflows/review-follow-up-design.md` and
  `.psi/workflows/review-follow-up-plan.md`, simplifying both prompts.
- The contract tests were last changed in `2e00fd5d2` (2026-08-21) and
  still assert the deleted wording: the batch-baseline `git diff`
  mechanics, the "immediately preceding whole `plan-review` batch"
  framing, the review-batch attribution rules, and (for the design
  follow-up) `design-steps.md` targeting.
- Both dates precede any GPT-6 Astra work (`ccf1bdb71`, 2026-09-05), so
  the failures are pre-existing and unrelated to task 259. Task 259 has
  re-run the full suite 23 times against this same failure without
  progress; this task is where it gets fixed.

The drift is one-directional: the *prompts* were deliberately simplified
by 刀 and the *tests* were not updated. The tests are therefore the stale
artifact unless the deleted prompt content is judged to have been load-
bearing.

## Decision required

Which side is authoritative:

1. **Prompts are authoritative** (expected): rewrite the four tests to
   pin the current, simplified prompt contracts — the properties that
   still matter (steps.md-vs-design-steps.md artifact ownership, the
   read-only design.md profile, block-rather-than-guess behaviour,
   terminal `PASS_STATUS` menu) — and drop assertions on the removed
   batch-attribution mechanics.
2. **Tests are authoritative**: restore the deleted prompt wording.

Resolve by reading `7fa6522b0` and deciding whether batch-scoped
follow-up attribution is still a required behaviour of the review
follow-up workflows. Do not split the difference silently.

## Constraints

- The prompts are authored workflow policy; the workflow runtime must
  stay generic (`AGENTS.md` workflow-runtime boundary). Any repair
  belongs in the prompt files and/or their contract tests, not in
  workflow runtime code.
- `review-follow-up-plan.md` must keep targeting `steps.md` and must not
  target `design-steps.md`; `review-follow-up-design.md` owns
  `design-steps.md`. Preserve that split whichever direction is chosen.
- No behavioural change to workflow loading, routing, or step execution.

## Acceptance criteria

- `bb test` passes with zero failures on a clean tree.
- The four named tests assert only contracts the current prompts are
  intended to satisfy, each traceable to a stated behaviour.
- The chosen direction (prompts vs tests authoritative) is recorded in
  `implementation.md` with the reasoning.
- No unrelated worktree changes are included in this task's commits.

## Out of scope

- Redesigning the review follow-up workflows.
- The full-suite assertion-count variance (task 262).
