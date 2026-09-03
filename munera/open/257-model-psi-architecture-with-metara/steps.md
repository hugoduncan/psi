# Steps

## Plan-review follow-up resolution

- [x] Resolve epistemic-status encoding gate: pinned public Metara vocabulary has no general canonical status for arbitrary architecture statements; the revised design permits the minimum supported project-owned vocabulary extension, retaining explicit provenance and the observed/current-migration/intent/inference distinction.
- [x] Resolve publication ownership: the task's explicit completion instruction authorizes one task-owned commit after validation; design and plan now require staging and committing only task-owned canonical model/documentation artifacts, never generated state or unrelated worktree changes.
- [x] Resolve UUID-v7 construction dependency: added `danlentz/clj-uuid` `0.2.5` directly to psi's `:dev` alias beside the unchanged pinned Metara coordinate; `clj-uuid.core/v7` resolves.
- [x] Resolve canonical evidence-reference representation: import `architecture.reasoning` v1 for its canonical `:architecture.reasoning/evidence` target type; every project-owned statement has one or more such provenance targets, retaining all independently authoritative locators. Their required source, recorded-at, and shared-owner facts use `:psi.evidence-source/repository-location`, a transaction-time instant, and `:psi.project/system`. The evidence entity identity reversibly encodes its exact repository-relative path and inclusive line range as `:psi.evidence/<encoded-path>%40L<start>-L<end>` (UTF-8 percent encoding, uppercase hexadecimal); no ad hoc scalar locator fields are introduced.
- [x] Specify the bounded retrieval proof: after rebuilding the disposable selected-head root, public `modelling-platform.query/query-project` takes the fixed statement/provenance query and `[:psi.architecture/revision-r1]`, then must return a valid report with exactly the thirteen sorted `:psi.architecture.statement/*` identities for the bounded component and boundary set. The query is read-only; `architecture.reasoning` v1 supplies canonical evidence and transitively imports `model.view`, so the former stale provenance gate is resolved rather than reopened.
- [x] Resolve statement provenance cardinality: retain every independently authoritative path/range evidence locator from the statement ledger, with at least one provenance reference per statement; do not manufacture redundant references. The fixed retrieval query's provenance join is existential, so its thirteen distinct statement identities prove evidence presence without requiring one evidence row per statement; transaction facts preserve the full per-statement provenance set.

## Slice 1 — Evidence and vocabulary gate

- [x] Inspect the pinned `org.hugoduncan/metara` coordinate, resolve its canonical checkout and full SHA, classify its tracked/untracked state, and verify the public project, vocabulary-validation, rebuild, and query APIs through psi's managed nREPL convention. — `deps.edn` pins `298ada17b8cc72f5c9755772cd8cdbffdbb4ea14`; the checkout has no tracked changes (only ignored/generated state), and all required public vars plus `clj-uuid.core/v7` resolve under `clojure -Srepro -M:dev`. No psi-managed nREPL was available, so the reproducible consumer classpath command provided the public API proof.
- [ ] Read the Metara kernel, `model.view` v1, and `architecture.reasoning` v1 references; record the minimum canonical concepts/imports required for the bounded view, and explicitly justify including or excluding `architecture.reasoning`.
- [ ] Define the smallest project-owned content language for unsupported general statement status: one architecture-statement model-element type, four status entity types, one required single-valued status reference, and one required many-valued provenance reference; verify it neither modifies nor shadows imported vocabulary.
- [ ] Inventory evidence in `AGENTS.md`, `ramora/META.md`, `doc/architecture.md`, relevant component dependency declarations, and directly relevant implementation files for every scoped component and boundary.
- [ ] Build a candidate statement ledger that assigns each statement authoritative source locations and classifies it as observed implementation, documented current/migration state, documented intent, or inference; remove unsupported or name-only claims.
- [ ] Define stable project-owned keyword identities for the project, bounded view/revision, components, contexts/evidence, supported relations, and the minimal vocabulary extension; verify that none collide with or shadow imported or existing identities.
- [ ] Confirm the final statement set covers every scoped major component and only source-supported canonical-state, dispatch/effects, introspection, extension, and adapter-convergence boundaries.

## Slice 2 — Canonical model source

- [ ] Create a disposable preflight project and construct an ordinary format-v1, UUID-v7 project-owned vocabulary-extension transaction using supported closed-registry built-in vocabulary imports, followed by a based architecture-view transaction using the selected canonical statement shapes.
- [ ] Apply Metara's public transaction content-hash function and canonical transaction serializer, then write both UUID-named transactions and a manifest selecting the architecture-view transaction as its single head in the disposable root.
- [ ] Validate the disposable canonical source generically and with every applicable imported-vocabulary semantic validator in dependency order; correct source facts rather than patching generated state.
- [ ] Recheck that repository `.project-model/` is still absent, that planned identities do not collide, and that relevant Git state has not changed since preflight.
- [ ] Publish the byte-identical manifest and transaction tree to `.project-model/` without copying generated state or altering the existing Metara dependency configuration.
- [ ] Inspect the published transaction DAG, manifest head, canonical bytes, and Git diff to verify the vocabulary-extension basis, one selected architecture-view head, valid imports, and only canonical source under `.project-model/`.

## Slice 3 — Validation and retrieval proof

- [ ] Run `validate-project` against the published source and verify both the public report predicate and valid result.
- [ ] Run each applicable public semantic validator in dependency order and verify its public report predicate and valid result.
- [ ] Copy the canonical model to a disposable root, rebuild its projection through the public Datahike API, and verify the rebuild report is both valid and verified.
- [ ] Run a bounded read-only public query against the disposable projection and verify its report, row count, and expected scoped architecture entities or relations.
- [ ] Remove the disposable projection/root and verify no `.project-model/generated/` or other derived projection artifact exists in the repository or staged changes.

## Slice 4 — Maintainer documentation and final coherence

- [ ] Update the appropriate repository architecture documentation with the canonical model location, bounded initial scope, authoritative evidence sources, and the rule separating observed facts, migration/current-state claims, intent, and inference.
- [ ] Document the reproducible public-API validation, disposable rebuild, and bounded query workflow, including expected success conditions and the prohibition on query-driven repair.
- [ ] Document append-only evolution: preserve existing transaction bytes, base a new UUID-v7 transaction on the selected head, validate it, and advance only the manifest's singular head.
- [ ] Cross-check the model and documentation against every acceptance criterion and the evidence ledger, removing any unsupported relation or accidental roadmap-as-implementation assertion.
- [ ] Run focused formatting/lint checks for changed source or documentation assets as applicable, rerun the complete Metara validation/rebuild/query proof, and inspect the final task-owned diff.
- [ ] Verify unrelated worktree changes and the existing pinned Metara dependency remain untouched. Stage and commit only validated task-owned canonical model/documentation and task artifacts; exclude generated state and unrelated changes.
