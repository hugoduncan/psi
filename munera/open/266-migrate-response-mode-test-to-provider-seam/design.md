# Task 266 — Migrate `response_mode_test` off `execute-live-turn!` `with-redefs` onto the provider-registry seam

## Goal

Remove the standing `¬mock/¬stub` violations in
`components/turn-runtime/test/psi/turn_runtime/response_mode_test.clj`: the
namespace redefines the `psi.turn-runtime.core/execute-live-turn!` /
`do-stream!` / `psi.ai.core/execute-response-in` **logic boundaries** with
`with-redefs`, and in at least one case asserts on an *interaction* capture
atom rather than on state or outputs.

Migrate those sites onto the confirmed injectable per-ctx `:provider-registry`
seam — the same migration task 243 performed for the retry-footer tests and
task 244 tracks for `session/query-in`.

## Why

- `λtest.[∀d∈deps(test).(infrastructure(d) → nullable(d)) ∧ (logic(d) → real(d))]
  ∧ assert(state ∨ outputs) ∧ ¬assert(interactions)`.
  `execute-live-turn!`, `do-stream!` and `execute-response-in` are logic
  boundaries; redefining them is exactly the class task 243 eliminated.
- The violation was surfaced by task 259's test review (pass 16) against
  `execute-prepared-request-enumerated-openai-codex-models-pass-preflight-and-reach-provider-test`,
  which is 259's *only* proof that `gpt-6-astra` reaches provider dispatch. The
  pattern predates 259 (introduced with the sol/terra/luna coverage in
  `008b1e094`; `ccf1bdb71` only appended the astra id to the `doseq`), so it was
  out of that task's frozen additive scope. This task tracks it so the standing
  violation is not silently carried.

## Context

### Sites

`rg with-redefs` reports **16** redefinition sites in the namespace. Counted
from source (the 259 pass-16 item's breakdown of 12/2/2 was wrong; the total
of 16 was right):

- **11** × `psi.turn-runtime.core/execute-live-turn!` — lines 200, 283, 333,
  387, 412, 450, 487, 521, 565, 613, 733
- **3** × `psi.ai.core/execute-response-in` — lines 71, 162, 366
- **2** × `psi.turn-runtime.core/do-stream!` — lines 653, 695

### The seam is available, not hypothetical

- The same namespace already uses it for the non-streaming path at
  `:124-145` (`execute-prepared-request-non-streaming-recovers-textual-tool-call-test`),
  whose comment states the intent verbatim: "via a nullable provider seam
  rather than redefining the AI execution function". It injects
  `{:provider-registry (atom {:local {:execute (fn [_conv _model _opts] …)}})}`.
- The astra test **already threads the seam** — it passes
  `{:provider-registry (atom {})}` as `ai-ctx` — and then redefines around it.
  Populating that atom is the whole migration for the streaming sites.
- Resolution reaches the stub for the codex-routed models: `resolve-provider`
  (`components/ai/src/psi/ai/core.clj:166-181`) keys on `(:provider model)`
  first, then `(:api model)` — so a stub registered under `:openai` (or
  `:openai-codex-responses`) is selected for the codex-resolved model.
- The call chain is unbroken and needs no new seam:
  `execute-live-turn!` (`core.clj:195`) → `do-stream!` (`core.clj:29`) →
  `stream/do-stream!` (`stream.clj:15-20`) → `ai/stream-response-in`
  (`ai/core.clj:204-217`) → `stream-with` → `provider-stream` →
  `resolve-provider`.
- Provider contract for the streaming stub: `streaming/stream-response`
  (`components/ai/src/psi/ai/streaming.clj:94-100`) invokes
  `((:stream provider-impl) conversation model options consume-fn)` — the
  resolved **model is an argument**, which is the same fact the current
  `seen-model*` capture atom records, obtained by injection instead of
  redefinition.

### Interaction assertion (resolved upstream — do not regress it)

The `seen-model*` capture atom is **gone**. Task 259's pass-19 test review
found the interaction assertion `(is (= id (:id @seen-model*)))` also proved
nothing: `with-openai-codex-transport` rewrites `:api`/`:base-url` and leaves
`:id` byte-identical to the plain `:openai-completions` catalog entry, so a
regression to dispatching the *unresolved* model would still have passed. It
was replaced in place with three **state** assertions on the returned
execution result — `:id`, `:api` and `:base-url` of
`(:execution-result/model result)` — which carries the same `:ai-model`
`execute-live-turn!` receives (`core.clj` `attempt-data` → `execution-result`,
`:383`). No capture atom, no new seam.

Consequence for this migration: a stub that echoes only the **id** into a
`:text-delta` would reproduce the weakness that fix removed. The migrated stub
must expose the resolved model's **transport** (`:api`, `:base-url`) — e.g.
echo them alongside the id, or assert on `:execution-result/model`, which
survives the migration unchanged because it is populated by
`execute-prepared-request!` rather than by the redefined function.

## Constraints

- Behaviour-preserving: every migrated test keeps its current assertions
  (preflight resolution, no `:runtime/unsupported?` marker, non-error shape,
  `:stop` stop-reason, and — for the astra/variant test — that provider
  dispatch received the codex-resolved model: verbatim id **and** codex
  `:api`/`:base-url`).
- No shims/adapters: use the existing per-ctx `:provider-registry` injection
  point; do not introduce a compatibility layer.
- No catalog value, production code, or documentation change. This is a test
  migration only.
- The `gpt-6-astra` coverage added by task 259 must remain equivalent in
  strength — this task must not become the route by which that proof is
  weakened.

## Open questions

- Do all 16 sites migrate cleanly, or does a subset (e.g. the error-injection
  sites that redefine with `(fn [& _] (throw …))`) need a stub shape the
  provider contract does not currently express? If any site cannot migrate,
  record the reason rather than leaving it silently redefined.
- Should the migration be a single change or split per redefined var
  (`execute-live-turn!` / `do-stream!` / `execute-response-in`), given the three
  have different provider-impl keys (`:stream` vs `:execute`)?
- Is a shared test-support nullable provider helper warranted, given 16 sites
  plus the existing `:124-145` site plus task 243's migrated retry-footer
  sites? (Extract only if the shape actually repeats — `∃pattern(x,y) →
  extract(shape)`.)

## Acceptance criteria

- `rg with-redefs components/turn-runtime/test/psi/turn_runtime/response_mode_test.clj`
  shows no logic-boundary redefinition remaining, or each survivor carries a
  recorded reason it cannot migrate.
- `response_mode_test.clj` contains no interaction assertion on a capture atom
  standing in for provider dispatch; the equivalent claim is asserted on state
  or outputs. (Already true of the enumerated-codex-models test — the
  migration must not reintroduce one.)
- The enumerated-codex-models test still proves each id (including
  `gpt-6-astra`) is codex-resolved verbatim, passes preflight, and reaches
  provider dispatch **on the codex transport** (`:api
  :openai-codex-responses`, `:base-url https://chatgpt.com/backend-api`); an
  id-only dispatch assertion is a regression, not parity.
- `bb test --focus psi.turn-runtime.response-mode-test` green; `clj-kondo` and
  `bb fmt:check` clean.
