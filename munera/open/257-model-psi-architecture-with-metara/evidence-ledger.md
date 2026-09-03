# Initial architecture evidence ledger

This is the bounded, statement-level source ledger for the first revision. An
entry is **observed implementation** only where the cited implementation source
establishes it. A documentation-only entry retains the documented status shown
below; it is not upgraded by a matching component name.

| Statement identity | Statement | Classification | Authoritative evidence |
|---|---|---|---|
| `:psi.architecture.statement/engine-statecharts` | Engine provides statechart infrastructure and system state. | observed implementation | `components/engine/src/psi/engine/core.clj:L1-L5`; `components/engine/src/psi/engine/core.clj:L46-L58` |
| `:psi.architecture.statement/query-eql` | Query provides the Pathom3 EQL query surface and resolver/mutation registration. | observed implementation | `components/query/src/psi/query/core.clj:L1-L28` |
| `:psi.architecture.statement/ai-providers` | AI provides provider streaming and registers query resolvers. | observed implementation | `components/ai/src/psi/ai/core.clj:L1-L18` |
| `:psi.architecture.statement/agent-session` | Agent-session is the public session façade and delegates context, dispatch, prompting, settings, compaction, introspection, and lifecycle operations. | observed implementation | `components/agent-session/src/psi/agent_session/core.clj:L1-L14` |
| `:psi.architecture.statement/app-runtime` | App-runtime owns live interactive session startup/state; RPC transport concerns are separate. | observed implementation | `components/app-runtime/src/psi/app_runtime.clj:L1-L29` |
| `:psi.architecture.statement/rpc` | RPC exposes high-level runtime, transport-loop, and session request-routing entrypoints. | observed implementation | `components/rpc/src/psi/rpc.clj:L1-L28` |
| `:psi.architecture.statement/tui` | TUI is a differential renderer with focus and overlay management. | observed implementation | `components/tui/src/psi/tui/core.clj:L1-L23` |
| `:psi.architecture.statement/emacs-ui` | Emacs UI is a process-buffer frontend using the RPC module. | observed implementation | `components/emacs-ui/psi.el:L1-L16` |
| `:psi.architecture.statement/canonical-state` | The agent-session context creates one root `:state*` map for queryable session state. | observed implementation | `components/agent-session/src/psi/agent_session/context.clj:L96-L105`; `components/agent-session/src/psi/agent_session/context.clj:L300-L319` |
| `:psi.architecture.statement/dispatch-effects` | Agent-session dispatch uses the listed interceptor chain and delegates event handling to the state-kernel pipeline. | observed implementation | `components/agent-session/src/psi/agent_session/dispatch.clj:L148-L184` |
| `:psi.architecture.statement/introspection` | Introspection bridges engine, query, and optional agent-session into a uniform EQL surface. | observed implementation | `components/introspection/src/psi/introspection/core.clj:L1-L35` |
| `:psi.architecture.statement/extensions` | Agent-session has an isolated extension registry. | observed implementation | `components/agent-session/src/psi/agent_session/extensions.clj:L1-L44`; `components/agent-session/src/psi/agent_session/context.clj:L300-L319` |
| `:psi.architecture.statement/adapter-convergence` | Shared TUI/Emacs answers should converge in app-runtime while RPC remains transport/protocol adaptation. | documented intent | `doc/architecture.md:L65-L88`; `AGENTS.md:L321-L325` |

The canonical view records exactly these thirteen identities and their `Statement` text. Evidence
identities use the task-defined reversible form
`:psi.evidence/<percent-encoded-path>%40L<start>-L<end>` for every distinct
source range above. The extension transaction initially defined only the statement type, status
values, and required status/provenance attributes; the append-only follow-up
adds the required statement-text attribute.
