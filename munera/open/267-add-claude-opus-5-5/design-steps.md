# Design steps — 267

## Architecture review (pass 1)

- [x] Open question 2 ("thinking cannot be disabled") is already answerable
      from source and its answer contradicts the design's "pure keyed data"
      premise: `components/ai/src/psi/ai/providers/anthropic/request.clj`
      `thinking-param` returns `nil` for `:thinking-level :off`, so psi omits
      `thinking` entirely — a thinking-disabled request shape — and no catalog
      metadata key can express "thinking is mandatory for this model". Resolve
      in design.md: state that `/thinking off` on `:opus-5.5` sends an
      unsupported shape, decide whether that is accepted for this slice (as with
      the preserved-thinking caveat) and note that expressing the constraint
      would need a new metadata key (separate task), so the reader is not left
      believing the capability dispatches generically today.
- [x] Correct decision 9's premise: psi *does* have an effort dimension today
      (`:effort-override` and `thinking-level->effort` in
      `providers/anthropic/request.clj`, plus the TUI effort commands) — it lives
      in per-request options, not in model metadata, and psi's ceiling is
      `:xhigh → "highest"` with no `max`. Restate the out-of-scope rationale in
      those terms (options-level dimension, no per-model declaration) instead of
      "psi models no effort dimension today", so a follow-up task is scoped
      against the real architecture.
- [x] Name the concrete in-scope doc surface and add a matching acceptance
      criterion: `doc/tui.md` "Model, speed, and effort commands" currently
      calls `claude-opus-5` "the latest Anthropic adaptive-thinking model" and
      enumerates its capabilities. That is a definitive capability enumeration
      plus a latest-ness claim that this change falsifies; design.md's doc scope
      sentence is generic and its acceptance criteria omit docs entirely.

## Ambiguity review (pass 2)

- [x] The CHANGELOG acceptance criterion ("must note that long-running Opus 5.5
      sessions may hit preserved-thinking 400s") does not say what the user-facing
      entry has to claim, and the caveat it points at qualifies the 400 in ways the
      criterion drops: the error is default-enforced only for API accounts created
      on or after 2026-08-31, is a silent drop otherwise, and is not
      Opus-5.5-specific. Pin the required content (which condition, which failure
      mode, whether `:fable-5` is mentioned) so implementation and review agree on
      when the criterion is met.
- [x] Open question 1 (mid-conversation system messages) has no stated disposition:
      unlike questions 3 and 4 it names no owning task, and "confirm ... and correct
      if wrong" leaves open whether the confirming probe is work inside this task, a
      close-blocker, or deferred with no owner. State the disposition explicitly.
      (Open question 2's disposition is handled by the architecture-review step
      above; do not restate it there or here.)

## Inconsistency review (pass 3)

- [x] Acceptance criterion 2 requires pinning "the placeholder pricing"
      (design.md:108) while the Verified pricing section states "These are **not**
      placeholders" (design.md:56) and the CHANGELOG criterion says "No placeholder
      disclosure is needed (pricing and limits are verified)" (design.md:117). The
      pricing is verified; the only sanctioned placeholder in this design is
      decision 6's `:supports-mid-conversation-system-messages`. Reword the
      criterion to pin the full verified attribute table, and make the
      no-disclosure sentence say explicitly that it concerns pricing/limits and
      does not cover the decision 6 placeholder.
- [x] Decision 6 cross-references the wrong open question: it cites "open question
      2" (design.md:83) for mid-conversation system messages, but that is open
      question 1 — question 2 is "thinking cannot be disabled". The Facts-not-
      published section already points at question 1 correctly (design.md:68). Fix
      the reference.
- [x] The caveat asserts psi violates the prefix check "— measured, see below — on
      at least four counts" (design.md:157), naming mid-session system rebuilds,
      mutating `tools`, client-side compaction, and tool-result trimming. The probe
      table measures only the first two, and conclusion 1 says so ("psi's two
      structural patterns both break"). Separate measured from inferred so a later
      reader does not treat compaction and trimming as evidenced.
