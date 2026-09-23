# Design steps — 267

## Architecture review (pass 1)

- [ ] Open question 2 ("thinking cannot be disabled") is already answerable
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
- [ ] Correct decision 9's premise: psi *does* have an effort dimension today
      (`:effort-override` and `thinking-level->effort` in
      `providers/anthropic/request.clj`, plus the TUI effort commands) — it lives
      in per-request options, not in model metadata, and psi's ceiling is
      `:xhigh → "highest"` with no `max`. Restate the out-of-scope rationale in
      those terms (options-level dimension, no per-model declaration) instead of
      "psi models no effort dimension today", so a follow-up task is scoped
      against the real architecture.
- [ ] Name the concrete in-scope doc surface and add a matching acceptance
      criterion: `doc/tui.md` "Model, speed, and effort commands" currently
      calls `claude-opus-5` "the latest Anthropic adaptive-thinking model" and
      enumerates its capabilities. That is a definitive capability enumeration
      plus a latest-ness claim that this change falsifies; design.md's doc scope
      sentence is generic and its acceptance criteria omit docs entirely.
