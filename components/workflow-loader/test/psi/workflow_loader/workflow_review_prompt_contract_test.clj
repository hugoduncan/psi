(ns psi.workflow-loader.workflow-review-prompt-contract-test
  "Prompt-body contract tests for the merged design/plan review workflows.

   Locks the shared-session loader/reuser framing of the review prompts, the
   batch-follow-up evidence rules of the design/plan follow-up profiles, the
   create-plan procedure (including its plan/steps ambiguity and design
   inconsistency checks), and the task-design skill content the design/plan
   workflow family depends on. Split from workflow-definitions-test to keep each
   test file within the file-length gate; the shared loader seam
   (slurp-workflow-file) is single-sourced in
   psi.workflow-loader.workflow-test-support."
  (:require
   [clojure.java.io :as io]
   [clojure.test :refer [deftest is testing]]
   [psi.prompt-assets.skills :as skills]
   [psi.workflow-loader.workflow-test-support
    :refer [slurp-workflow-file]]))

(defn- terminal-review-pass-status-menu?
  [content]
  (boolean
   (re-find #"(?s)End your final response with exactly one of:\nPASS_STATUS: ACTIONABLE_FEEDBACK\nPASS_STATUS: REVIEW_COMPLETE\s*\z"
            content)))

(deftest review-task-design-prompt-contract-test
  ;; Locks the merged design-review prompt contracts: the first turn loads the
  ;; shared context and later turns reuse it by default, with only targeted
  ;; re-reads. All review prompts must end with the same terminal PASS_STATUS menu.
  (let [architecture (slurp-workflow-file "review-task-design-architecture-review.md")
        ambiguity (slurp-workflow-file "review-task-design-ambiguity-review.md")
        inconsistency (slurp-workflow-file "review-task-design-inconsistency-review.md")]
    (testing "architecture prompt is the shared-session loader"
      (doseq [needle ["first turn of the shared `design-review` multi-prompt session"
                      "Read the task's design.md"
                      "AGENTS.md"
                      "ramora/META.md"
                      "doc/architecture.md"
                      "loads the task design and architecture context"]]
        (is (.contains architecture needle) needle))
      (is (.contains architecture "review-task-architecture")
          "architecture-review prompt loads the architecture review skill"))
    (testing "ambiguity prompt reuses prior shared-session context by default"
      (doseq [needle ["second turn of the shared `design-review` multi-prompt session"
                      "Use the already-loaded task design.md, architecture sources, and architecture-review reply"
                      "Perform only targeted re-reads when specific referenced material is missing from context, ambiguous, or plausibly stale"
                      "do not unconditionally re-read the whole task design and architecture source set"]]
        (is (.contains ambiguity needle) needle)))
    (testing "inconsistency prompt reuses both prior review replies by default"
      (doseq [needle ["third turn of the shared `design-review` multi-prompt session"
                      "Use the already-loaded task design.md, architecture sources, architecture-review reply, and ambiguity-review reply"
                      "Perform only targeted re-reads for specific missing or stale referenced material needed to decide an inconsistency"
                      "do not unconditionally re-read the whole task design and architecture source set"]]
        (is (.contains inconsistency needle) needle)))
    (testing "all design-review prompts end with the exact terminal PASS_STATUS menu"
      (doseq [[label content] {"architecture" architecture
                               "ambiguity" ambiguity
                               "inconsistency" inconsistency}]
        (is (terminal-review-pass-status-menu? content)
            (str label " prompt must end with the contiguous two-line PASS_STATUS menu"))))))

(deftest review-follow-up-design-prompt-contract-test
  ;; Locks the design follow-up profile: it executes unchecked design-step items
  ;; from design-steps.md against design.md, records carry-forward context, and
  ;; defers SCOPE_QUESTION items to the user. The earlier batch-baseline git
  ;; mechanics were deliberately removed in 7fa6522b0 and are not asserted.
  (let [content (slurp-workflow-file "review-follow-up-design.md")]
    (testing "executes unchecked design-step items as a design profile"
      (doseq [needle ["execute the unchecked,\nactionable design-review follow-up items in design-steps.md"
                      "with updates to\ndesign.md"
                      "Work independently."
                      "If a design-step is completed, mark it done in design-steps.md."]]
        (is (.contains content needle) needle)))
    (testing "introduces no new ambiguity or inconsistency"
      (is (.contains content "Be careful not to introduce new ambiguity or inconsistencies.")))
    (testing "records carry-forward context and commits"
      (doseq [needle ["Append a minimalist entry to\nimplementation.md"
                      "Avoid adding duplicate information already in the task files."
                      "Commit when done."]]
        (is (.contains content needle) needle)))
    (testing "defers SCOPE_QUESTION items to the user"
      (doseq [needle ["**Do not execute `SCOPE_QUESTION:` items.**"
                      "only a human may decide"
                      "Leave every such item unchecked"
                      "do not change\nthe design's scope boundary in response to it"
                      "the scope question is deferred to the user"]]
        (is (.contains content needle) needle)))))

(deftest review-task-plan-prompt-contract-test
  ;; Locks the merged plan-review prompt contracts: the first turn loads the
  ;; shared plan context and the later turn reuses it by default, with only
  ;; targeted re-reads. Both review prompts must end with the same terminal
  ;; PASS_STATUS menu.
  (let [ambiguity (slurp-workflow-file "review-task-plan-ambiguity-review.md")
        inconsistency (slurp-workflow-file "review-task-plan-inconsistency-review.md")]
    (testing "ambiguity prompt is the shared-session loader"
      (doseq [needle ["first turn of the shared `plan-review` multi-prompt session"
                      "Read the task artifacts, especially plan.md, steps.md, and implementation.md"
                      "loads the task plan context"]]
        (is (.contains ambiguity needle) needle)))
    (testing "inconsistency prompt reuses prior shared-session context by default"
      (doseq [needle ["second turn of the shared `plan-review` multi-prompt session"
                      "Use the already-loaded task plan.md, steps.md, implementation.md, and ambiguity-review reply"
                      "Perform only targeted re-reads for specific missing or stale referenced material needed to decide an inconsistency"
                      "do not unconditionally re-read the whole task plan and referenced source set"]]
        (is (.contains inconsistency needle) needle)))
    (testing "all plan-review prompts end with the exact terminal PASS_STATUS menu"
      (doseq [[label content] {"ambiguity" ambiguity
                               "inconsistency" inconsistency}]
        (is (terminal-review-pass-status-menu? content)
            (str label " prompt must end with the contiguous two-line PASS_STATUS menu"))))))

(deftest review-follow-up-plan-prompt-contract-test
  ;; Locks the plan follow-up profile: 7fa6522b0 deliberately repointed it to
  ;; read follow-up items from design-steps.md while keeping plan.md/steps.md as
  ;; its write surface and design.md read-only. The earlier batch-baseline git
  ;; mechanics were removed in that same commit and are not asserted.
  (let [content (slurp-workflow-file "review-follow-up-plan.md")]
    (testing "reads plan-review follow-up items from design-steps.md"
      (doseq [needle ["execute the unchecked,\nactionable plan-review follow-up items in design-steps.md"
                      "with updates to plan.md and\nsteps.md"
                      "Work independently."]]
        (is (.contains content needle) needle)))
    (testing "stays a plan/steps profile: design.md read-only, code/tests/docs writable"
      (doseq [needle ["design.md as read-only context"
                      "may update plan.md, steps.md, implementation.md"
                      "code, tests, and docs"
                      "If a step is completed, mark it done in steps.md."]]
        (is (.contains content needle) needle)))
    (testing "introduces no new ambiguity or inconsistency"
      (is (.contains content "Be careful not to introduce new ambiguity or inconsistencies.")))
    (testing "records carry-forward context and commits"
      (doseq [needle ["Append a minimalist entry to\nimplementation.md"
                      "paths to relevant project (non-task) files"
                      "Avoid adding duplicate information already in the task files."
                      "Commit when done."]]
        (is (.contains content needle) needle)))))

(deftest create-task-plan-create-plan-prompt-contract-test
  ;; Locks the create-plan procedure contract: before committing, the planner
  ;; must check the produced plan/steps for ambiguities (steps.md as read-only
  ;; task context) and the task design for inconsistencies, using the same
  ;; internal/referenced-artifact framing as the design inconsistency review.
  (let [content (slurp-workflow-file "create-task-plan-create-plan.md")]
    (testing "declares the planning skills used to run the checks"
      (doseq [needle ["skills:"
                      "work-independently"
                      "task-design"]]
        (is (.contains content needle) needle)))
    (testing "checks the plan and steps for ambiguities with steps.md read-only"
      (doseq [needle ["Check the task plan and steps for ambiguities"
                      "treating steps.md as read-only task context"]]
        (is (.contains content needle) needle)))
    (testing "checks the task design for inconsistencies mirroring the design inconsistency review"
      (doseq [needle ["Check the task design for inconsistencies"
                      "internal inconsistency within design.md and"
                      "between design.md and referenced artifacts"]]
        (is (.contains content needle) needle)))
    (testing "runs both checks before committing and summarizing"
      (let [ambiguity-index (.indexOf content "Check the task plan and steps for ambiguities")
            inconsistency-index (.indexOf content "Check the task design for inconsistencies")
            commit-index (.indexOf content "Commit the created/updated plan.md and steps.md")
            summary-index (.indexOf content "Summarize what was created and any open questions")]
        (is (pos? ambiguity-index))
        (is (pos? inconsistency-index))
        (is (< inconsistency-index commit-index)
            "design inconsistency check precedes the commit step")
        (is (< commit-index summary-index)
            "commit precedes the final summary step")))))

(deftest task-design-skill-content-lock-test
  ;; Locks the task-design skill's design-quality requirements. The
  ;; `self_consistent` requirement is what the create-plan and design-review
  ;; workflows rely on when they check design.md against referenced artifacts.
  (let [skills-dir (str (io/file (System/getProperty "user.dir") ".psi/skills"))
        {:keys [skills]}
        (skills/load-skills-from-dir skills-dir :project true)
        skill (first (filter #(= "task-design" (:name %)) skills))
        body (some-> skill :file-path io/file slurp)]
    (is (some? skill) "task-design skill is discovered")
    (is (seq body) "task-design SKILL.md body is non-empty")
    (when body
      (testing "requires the design to be self-consistent"
        (is (.contains body "self_consistent(x)")
            "task design must be internally self-consistent"))
      (testing "keeps the sibling unambiguous requirement"
        (is (.contains body "unambiguous(x)")
            "task design must be unambiguous")))))
