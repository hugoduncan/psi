🔁 live-session-proof-piped-console

To prove a real agent-session turn through the user command path and dispatch, without a TTY, pipe lines into psi's default console mode. Run it from the repo root:

```bash
printf '%s\n' '/model anthropic <id>' '/thinking high' 'Prompt one.' \
  '/thinking off' 'Prompt two.' '/quit' | clojure -M:run 2>&1 | tee /tmp/proof.log
```

`cli/run-cli-loop!` sends slash lines to `commands/dispatch-in` and other lines to `run-prompt!`, which blocks until the turn ends.

- Use `clojure -M:run`. The installed `psi` launcher may predate your change. Don't pass `--model` or `--thinking-level`: they bypass the command path.
- Input lines are not echoed, so use stdout as the evidence. A good turn prints `ψ: <text>`. Failures print `[Error: …]`, `[Provider error: …]` or `ψ: (no response)`. Use a different prompt for each turn: a turn that fails silently reprints the previous reply.
- `/model` and `/thinking` without a scope token write the gitignored `.psi/project.local.edn`. Back it up before the run and restore it afterwards.
- ❌ Don't try `--nrepl` and attach later. Without a TTY, stdin hits EOF at once, the console exits, and nREPL stops in a `finally`.

Task 268: took three plan-review passes.
