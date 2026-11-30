(ns psi.agent-session.commands-format-test
  "Tests for the /status, /worktree, /history, /help, /prompts and /skills
   command output formatters."
  (:require
   [clojure.string :as str]
   [clojure.test :refer [deftest is testing]]
   [psi.agent-core.core :as agent]
   [psi.agent-session.commands :as commands]
   [psi.agent-session.test-support :as test-support]
   [psi.prompt-assets.skills :as prompt-skills]
   [psi.session-state.state :as ss]))

(deftest format-status-test
  (let [[ctx session-id] (test-support/make-command-ctx)
        s          (commands/format-status ctx session-id)]
    (is (str/includes? s "Phase"))
    (is (str/includes? s "idle"))
    (is (str/includes? s "Roots"))
    (is (str/includes? s "agent-session-ctx"))))

(deftest format-status-includes-effective-reasoning-effort-test
  (let [[ctx session-id] (test-support/make-command-ctx {:model {:provider "openai"
                                                                 :id "gpt-5.3-codex"
                                                                 :reasoning true}
                                                         :thinking-level :high})
        s          (commands/format-status ctx session-id)]
    (is (str/includes? s "thinking high"))))

(deftest format-worktree-test
  (let [[ctx session-id] (test-support/make-command-ctx)
        s          (commands/format-worktree ctx session-id)]
    (is (str/includes? s "Git worktrees"))
    (is (str/includes? s "cwd"))
    (is (str/includes? s "worktrees:"))))

(deftest format-history-empty-test
  (let [[ctx session-id] (test-support/make-command-ctx)
        s          (commands/format-history ctx session-id)]
    (is (str/includes? s "(empty)"))))

(deftest format-history-with-messages-test
  (let [[ctx session-id] (test-support/make-command-ctx)]
    (agent/append-message-in! (ss/agent-ctx-in ctx session-id)
                              {:role "user" :content [{:type :text :text "hello"}]})
    (let [s (commands/format-history ctx session-id)]
      (is (str/includes? s "[user]"))
      (is (str/includes? s "hello")))))

(deftest format-help-includes-all-commands-test
  (let [[ctx session-id] (test-support/make-command-ctx)
        s          (commands/format-help ctx session-id)]
    (doseq [cmd ["/quit" "/status" "/history" "/new" "/resume" "/tree"
                 "/login" "/logout" "/remember" "/worktree"
                 "/reload-models" "/reload-prompts"
                 "/jobs" "/job" "/cancel-job"
                 "/help" "/prompts" "/skills"]]
      (is (str/includes? s cmd) (str "help should mention " cmd)))
    (is (str/includes? s "/model [provider model-id [session|project|user]]"))
    (is (str/includes? s "~/.psi/agent/models.edn"))
    (is (str/includes? s ".psi/models.edn"))
    (is (not (str/includes? s "/logprobs"))))
  (testing "lists built-in extension-development in the Skills section"
    (let [built-ins (:skills (prompt-skills/built-in-skills-discovery
                              {:config {:built-in-resource-root "psi/skills"}}))
          [ctx session-id] (test-support/make-command-ctx {:skills built-ins})
          s (commands/format-help ctx session-id)
          entry "  /skill:extension-development — Repository-specific guidance for creating, modifying, and debugging psi extensions."]
      (is (str/includes? s "── Skills"))
      (is (str/includes? s entry))))
  (testing "lists built-in workflow in the Skills section"
    (let [built-ins (:skills (prompt-skills/built-in-skills-discovery
                              {:config {:built-in-resource-root "psi/skills"}}))
          [ctx session-id] (test-support/make-command-ctx {:skills built-ins})
          s (commands/format-help ctx session-id)
          entry "  /skill:workflow — Repository-specific guidance for understanding, creating, and updating psi workflows."]
      (is (str/includes? s "── Skills"))
      (is (str/includes? s entry)))))

(deftest format-prompts-none-test
  (let [[ctx session-id] (test-support/make-command-ctx)
        s          (commands/format-prompts ctx session-id)]
    (is (str/includes? s "(none discovered)"))))

(deftest format-skills-none-test
  (let [[ctx session-id] (test-support/make-command-ctx)
        s          (commands/format-skills ctx session-id)]
    (is (str/includes? s "(none discovered)"))))

