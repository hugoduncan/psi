;; Validates and retrieves the disposable psi Metara architecture projection.
(require '[modelling-platform.architecture-reasoning :as architecture-reasoning]
         '[modelling-platform.datahike :as datahike]
         '[modelling-platform.model-view :as model-view]
         '[modelling-platform.project :as project]
         '[modelling-platform.query :as query])
(import '(java.nio.file Files Path)
        '(java.nio.file.attribute FileAttribute))

(def expected-statements
  {:psi.architecture.statement/adapter-convergence
   "Shared TUI/Emacs answers should converge in app-runtime while RPC remains transport/protocol adaptation."
   :psi.architecture.statement/agent-session
   "Agent-session is the public session façade and delegates context, dispatch, prompting, settings, compaction, introspection, and lifecycle operations."
   :psi.architecture.statement/ai-providers
   "AI provides provider streaming and registers query resolvers."
   :psi.architecture.statement/app-runtime
   "App-runtime creates live interactive session contexts and bootstraps their sessions."
   :psi.architecture.statement/canonical-state
   "The agent-session context creates one root :state* map for queryable session state."
   :psi.architecture.statement/dispatch-effects
   "Agent-session dispatch uses the listed interceptor chain and delegates event handling to the state-kernel pipeline."
   :psi.architecture.statement/emacs-ui
   "Emacs UI opens dedicated process buffers and starts their RPC clients."
   :psi.architecture.statement/engine-statecharts
   "Engine provides statechart infrastructure and system state."
   :psi.architecture.statement/extensions
   "Agent-session has an isolated extension registry."
   :psi.architecture.statement/introspection
   "Introspection bridges engine, query, and optional agent-session into a uniform EQL surface."
   :psi.architecture.statement/query-eql
   "Query provides the Pathom3 EQL query surface and resolver/mutation registration."
   :psi.architecture.statement/rpc
   "RPC exposes high-level runtime, transport-loop, and session request-routing entrypoints."
   :psi.architecture.statement/tui
   "TUI is a differential renderer with focus and overlay management."})

(def expected-rows
  (sort-by first expected-statements))

(def evidence-revision "a922d085f35ec75c67704cc907b025cdb7b16d1c")

(def statement-query
  [:find '?statement-id '?text
   :in '$ '?revision '?evidence-revision
   :where
   ['?statement :model.entity/id '?statement-id]
   ['?statement :model.entity/type :psi.architecture-statement/statement]
   ['?statement :model.view/member-of '?revision]
   ['?statement :psi.architecture-statement/text '?text]
   ['?statement :psi.architecture-statement/provenance '?evidence]
   ['?evidence :psi.architecture-statement/repository-revision '?evidence-revision]])

(defn delete-tree!
  "Deletes a disposable projection tree after verification."
  [^Path path]
  (when (Files/exists path (make-array java.nio.file.LinkOption 0))
    (with-open [paths (Files/walk path (make-array java.nio.file.FileVisitOption 0))]
      (doseq [child (reverse (sort (iterator-seq (.iterator paths))))]
        (Files/deleteIfExists child)))))

(defn require-valid!
  "Returns report when predicate and validity key confirm a valid public report."
  [predicate validity-key report]
  (assert (predicate report))
  (assert (get report validity-key))
  report)

(let [root (Files/createTempDirectory "psi-architecture-verification-"
                                      (make-array FileAttribute 0))]
  (try
    (let [copy-process (.start (ProcessBuilder. ["cp" "-R" ".project-model" (str root)]))]
      (assert (zero? (.waitFor copy-process))))
    (let [project-report (require-valid! #(project/project-validation-report? root %)
                                         :model.project/valid?
                                         (project/validate-project root))
          graph (:model.project/graph project-report)
          model-view-report (require-valid! model-view/semantic-validation-report?
                                            :model.view.validation/valid?
                                            (model-view/validate-semantics graph))
          architecture-report (require-valid! architecture-reasoning/semantic-validation-report?
                                              :architecture.reasoning.validation/valid?
                                              (architecture-reasoning/validate-semantics graph))
          rebuild-report (require-valid! datahike/rebuild-report?
                                         :model.datahike/valid?
                                         (datahike/rebuild-project root))
          query-report (require-valid! query/query-project-report?
                                       :model.query/valid?
                                       (query/query-project root statement-query
                                                            [:psi.architecture/revision-r1
                                                             evidence-revision]))]
      (assert (:model.datahike/verified? rebuild-report))
      (let [rows (:model.query/rows query-report)]
        (assert (= (count expected-rows) (:model.query/row-count query-report)))
        (assert (= (count expected-rows) (count rows)))
        (assert (= expected-rows (sort-by first rows))))
      (println (pr-str {:project-valid (:model.project/valid? project-report)
                        :model-view-valid (:model.view.validation/valid? model-view-report)
                        :architecture-valid (:architecture.reasoning.validation/valid? architecture-report)
                        :rebuild-verified (:model.datahike/verified? rebuild-report)
                        :statement-ids (:model.query/rows query-report)})))
    (finally
      (delete-tree! root))))
