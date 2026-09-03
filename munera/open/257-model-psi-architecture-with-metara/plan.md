# Plan

## Approach

Build the initial Metara record as a source-first vertical slice: establish an evidence ledger from authoritative psi artifacts, choose the least expressive supported vocabulary that can preserve the required status distinctions, construct the minimal project-owned vocabulary-extension transaction followed by one architecture-view transaction through Metara's public APIs, then prove the source and disposable projection before documenting maintenance.

Key decisions:

- Treat `AGENTS.md`, `ramora/META.md`, `doc/architecture.md`, component dependency declarations, and directly inspected implementation as distinct evidence classes. Record only relations supported by those sources; do not infer architecture from names alone.
- The public-vocabulary preflight established that kernel, `model.view`, and `architecture.reasoning` provide no canonical observed/current-migration/intent/inference status for arbitrary architecture statements (`:model.trace-status/inferred` applies only to traces; architecture.reasoning's status shapes apply only to quality, decisions, and derived results). The revised design resolves this gap by allowing the smallest project-owned vocabulary extension through Metara's supported public modelling workflow. Define only the explicit classification concept and permitted values necessary for this bounded record; do not modify, shadow, copy, or re-declare immutable library vocabulary.
- Classify each candidate statement before encoding it. Use built-in canonical shapes where they apply; use the project-owned status concept only for the unsupported general architecture-statement distinction, with explicit provenance. Do not invent any other attributes or classifications.
- Keep the first revision bounded to engine/statecharts, query/EQL, AI providers, agent/session, app-runtime, RPC, TUI, Emacs UI, and the evidenced canonical-state, dispatch/effects, introspection, extensions, and adapter-convergence boundaries.
- Use the existing direct `danlentz/clj-uuid` `0.2.5` entry in psi's `:dev` alias without changing the pinned Metara coordinate; use its public `clj-uuid.core/v7` generator for transaction IDs.
- Use stable project-owned keyword identities, a UUID-v7 transaction ID, Metara's public content-hash and canonical-serialization APIs, and one manifest-selected head. Canonical source consists only of the manifest and UUID-named transaction files, including the minimal project-owned vocabulary definition when required.
- Perform construction and rebuild preflight in a disposable project root. Publish canonical source only after preflight succeeds and after rechecking that `.project-model/` has not appeared concurrently.
- Verify in strict order: generic validation, each imported vocabulary's semantic validation in dependency order, disposable rebuild, then a bounded read-only query asserting retrieval of expected architecture entities or relations.
- Add maintainer guidance to the appropriate user-facing architecture documentation, including model location, evidence/status discipline, exact validation/retrieval workflow, generated-state exclusion, and append-only extension rules.
- Preserve the existing pinned development dependency and all unrelated worktree changes. The task's explicit completion instruction authorizes one task-owned Git commit after validation, including canonical model and documentation changes; stage and commit only those task-owned files, never generated state or unrelated worktree changes.

## Risks

- The built-in vocabulary does not support the required general epistemic label for arbitrary architecture statements, and the project-owned extension could accidentally overreach or violate Metara semantics. Mitigation: define exactly one project-owned architecture-statement type, one required single-valued status reference with the four specified project-owned status entity types, and one required many-valued provenance reference; validate the extension as a content language before recording the view, and omit any statement that still cannot be represented canonically.
- Prose sources mix current facts, migration state, and convergence targets. Mitigation: maintain a statement-by-statement evidence ledger and omit any relation whose source/status remains unclear.
- The local pinned Metara checkout may differ from visible uncommitted Metara work or may not expose the expected public API. Mitigation: verify the pinned SHA/worktree state and managed nREPL classpath before model construction; stop rather than substituting private APIs.
- The UUID-v7 generator must be a direct consumer dependency because Metara's library coordinate does not transitively expose it. Mitigation: retain `danlentz/clj-uuid` `0.2.5` in psi's `:dev` alias alongside the unchanged pinned Metara coordinate and verify `clj-uuid.core/v7` resolves before construction.
- Canonical transaction bytes are immutable and content-hashed. Mitigation: construct and validate in a disposable root, publish byte-identical source once, and make corrections only through later based transactions.
- Rebuild creates generated Datahike state. Mitigation: rebuild only a disposable copy, clean it afterward, and explicitly verify no `generated/` path is staged or committed.
- The broad architecture documentation may tempt an exhaustive model. Mitigation: enforce the named component/boundary set and defer namespace-level, historical, and weakly evidenced facts.
- Concurrent creation or modification of `.project-model/` could invalidate the preflight basis. Mitigation: re-read target existence, manifest/head, transaction inventory, and Git state immediately before publication.

## Slice order

1. **Evidence and vocabulary gate** — verify the pinned Metara API surface, inventory authoritative psi evidence, classify candidate statements, and select/justify the smallest supported vocabulary and stable identities.
2. **Canonical model source** — construct and preflight the format-v1 vocabulary-extension transaction followed by the based architecture-view transaction, with the singular manifest head selecting the latter; then publish only canonical `.project-model/` source after concurrency and collision checks.
3. **Validation and retrieval proof** — run generic and imported-vocabulary semantic validators, rebuild a disposable projection, execute a bounded read-only query, and confirm generated state is absent from canonical source.
4. **Maintainer documentation and final coherence** — document location, evidence/status rules, commands/workflow, and append-only evolution; then verify acceptance coverage, repository cleanliness boundaries, and the final task-owned diff.
