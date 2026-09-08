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

`rg with-redefs` reports **15** redefinition sites in the namespace:

- **10** × `psi.turn-runtime.core/execute-live-turn!`
- **3** × `psi.ai.core/execute-response-in`
- **2** × `psi.turn-runtime.core/do-stream!`

Was 16 when this task was filed (11/3/2 — the 259 pass-16 item's breakdown of
12/2/2 was wrong, though its total of 16 was right). One `execute-live-turn!`
site is already gone: task 259's pass-20 follow-up migrated the astra/variant
test onto this seam. Line numbers are deliberately not recorded — they moved
once already and will move again as sites migrate.

### The seam is available, not hypothetical

- The same namespace already uses it for the non-streaming path at
  `:124-145` (`execute-prepared-request-non-streaming-recovers-textual-tool-call-test`),
  whose comment states the intent verbatim: "via a nullable provider seam
  rather than redefining the AI execution function". It injects
  `{:provider-registry (atom {:local {:execute (fn [_conv _model _opts] …)}})}`.
- The astra test is **already migrated** (259 pass-20): it threaded the seam as
  `{:provider-registry (atom {})}` and redefined around it; populating that atom
  with a stub keyed by transport was the whole migration. The same move applies
  to the remaining streaming sites.
- Resolution reaches the stub for the codex-routed models: `resolve-provider`
  (`components/ai/src/psi/ai/core.clj:166-181`) keys on `(:provider model)`
  first, then `(:api model)`. Register under the **`:api`** keys, not
  `:provider`: a stub registered under `:openai` is selected whatever the
  resolved transport is, which discards the discrimination the astra assertion
  depends on.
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

The astra/variant test
(`execute-prepared-request-enumerated-openai-codex-models-pass-preflight-and-reach-provider-test`)
is **already migrated**, by task 259's pass-20 follow-up: it has no
`with-redefs` and no capture atom, and its `ai-ctx` is
`(ai/create-context {:providers {:openai-codex-responses echo :openai-completions echo}})`.
It is the worked example for the remaining 15 sites.

Two superseded framings, both recorded because this design previously carried
them:

1. `(is (= id (:id @seen-model*)))` — the original interaction assertion —
   proved nothing: `with-openai-codex-transport` rewrites `:api`/`:base-url`
   and leaves `:id` byte-identical to the plain `:openai-completions` catalog
   entry, so a regression to dispatching the *unresolved* model passed.
2. **`:execution-result/model` is not a dispatch observation, and this design's
   earlier claim that it is — "carries the same `:ai-model`
   `execute-live-turn!` receives" — was false.**
   `execute-prepared-request!` binds `ai-model` from
   `(:prepared-request/model prepared-request)` (`core.clj:499-501`) into
   `attempt-data`, and `execution-result` sets `:execution-result/model` from
   that same outer binding (`core.clj:383`) — never from anything
   `execute-provider-attempt!` (`:333-372`) did with the model on the way to
   the provider. Asserting on it only restates the `:prepared-request/model`
   assertions made earlier in the same deftest. Disproved by probe, not by
   argument: rebinding `ai-model` to the unresolved
   `:openai-completions`/`https://api.openai.com/v1` transport immediately
   before dispatch left the suite green at 152/18.

Consequence for this migration, revised:

- A stub that echoes only the **id** into a `:text-delta` reproduces weakness
  (1). The stub must expose the resolved model's **transport** (`:api`,
  `:base-url`).
- Asserting on `:execution-result/model` is **not** an acceptable substitute —
  it is weakness (2), and offering it as one would let this migration land with
  a zero-strength dispatch assertion while satisfying its own acceptance
  criteria.
- The observation must be taken **downstream of dispatch**. The shipped pattern:
  register the stub under the transport keys (`:api`), which is how
  `resolve-provider` keys a model whose `:provider` is absent from the registry,
  and echo `(:id model)`/`(:api model)`/`(:base-url model)` into a
  `:text-delta`, then assert on the resulting assistant-message content.
  Register **both** the codex and the plain transport so a regression fails with
  a content diff rather than an "Unknown provider" throw.
- Verification bar for each migrated dispatch assertion: inject the transport
  regression and confirm the test fails. For the astra test it fails 4
  assertions where the pre-migration version failed 0.

## Constraints

- Behaviour-preserving: every migrated test keeps its current assertions
  (preflight resolution, no `:runtime/unsupported?` marker, non-error shape,
  `:stop` stop-reason). The astra/variant test is the reference: it already
  proves the provider received the codex-resolved model — verbatim id **and**
  codex `:api`/`:base-url` — by echoing them downstream of dispatch, and that
  strength must not be traded back for an upstream restatement.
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
  id-only dispatch assertion, or one taken upstream of dispatch
  (`:execution-result/model`), is a regression, not parity.
- Every dispatch assertion introduced by this task is verified by probe:
  injecting a transport regression before dispatch makes it fail. An assertion
  that survives the probe is not coverage.
- `bb test --focus psi.turn-runtime.response-mode-test` green; `clj-kondo` and
  `bb fmt:check` clean.
