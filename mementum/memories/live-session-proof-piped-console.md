🔁 live-session-proof-piped-console

Prove real agent-session turns through user commands and dispatch from the repo root:

```bash
printf '%s\n' '/model anthropic <id>' '/thinking high' 'Prompt one.' \
  '/thinking off' 'Prompt two.' '/quit' | clojure -M:run 2>&1 | tee /tmp/proof.log
```

`cli/run-cli-loop!` routes slash commands through `commands/dispatch-in`; `run-prompt!` blocks until completion.

- Use source `clojure -M:run`, not a possibly stale installed launcher. `--model`/`--thinking-level` bypass the command path.
- Inputs are not echoed. Inspect `ψ:` replies and surfaced errors. Use distinct prompts: a silently failed turn can reprint the previous reply.
- Back up `.psi/project.local.edn` before commands and restore it afterwards, including original absence.
- For nREPL inspection, keep console stdin open: EOF exits the console and stops nREPL in `finally`; attaching later otherwise fails.
- Console replies prove neither returned model identity nor transport. Inspect sanitized completed-response captures using the actual app-runtime ctx, explicit `:psi.agent-session/session-id` in `query-in`'s third argument, and nested reply fields. Task 269 recovered evidence this way after an unscoped query raised StackOverflowError; no runtime patch was needed. Record returned id/status/error and effective transport separately; never print credentials.

Evidence: tasks 268–269; task 269 commit `e21ccc3f5`.
