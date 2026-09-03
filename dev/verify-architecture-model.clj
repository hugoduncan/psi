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

(def expected-statuses
  (assoc (zipmap (keys expected-statements)
                 (repeat :psi.architecture-statement/status-observed-implementation))
         :psi.architecture.statement/adapter-convergence
         :psi.architecture-statement/status-documented-intent))

(def expected-status-rows
  (sort-by first expected-statuses))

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

(def status-query
  [:find '?statement-id '?status
   :in '$ '?revision
   :where
   ['?statement :model.entity/id '?statement-id]
   ['?statement :model.entity/type :psi.architecture-statement/statement]
   ['?statement :model.view/member-of '?revision]
   ['?statement :psi.architecture-statement/status '?status]])

(def expected-evidence
  {:psi.architecture.statement/adapter-convergence
   #{:psi.evidence/doc%2Farchitecture.md%40L65-L88
     :psi.evidence/AGENTS.md%40L321-L325}
   :psi.architecture.statement/agent-session
   #{:psi.evidence/components%2Fagent-session%2Fsrc%2Fpsi%2Fagent_session%2Fcore.clj%40L16-L230}
   :psi.architecture.statement/ai-providers
   #{:psi.evidence/components%2Fai%2Fsrc%2Fpsi%2Fai%2Fcore.clj%40L90-L108
     :psi.evidence/components%2Fai%2Fsrc%2Fpsi%2Fai%2Fcore.clj%40L203-L217}
   :psi.architecture.statement/app-runtime
   #{:psi.evidence/components%2Fapp-runtime%2Fsrc%2Fpsi%2Fapp_runtime.clj%40L272-L340
     :psi.evidence/components%2Fapp-runtime%2Fsrc%2Fpsi%2Fapp_runtime.clj%40L536-L551}
   :psi.architecture.statement/canonical-state
   #{:psi.evidence/components%2Fagent-session%2Fsrc%2Fpsi%2Fagent_session%2Fcontext.clj%40L96-L105
     :psi.evidence/components%2Fagent-session%2Fsrc%2Fpsi%2Fagent_session%2Fcontext.clj%40L300-L319}
   :psi.architecture.statement/dispatch-effects
   #{:psi.evidence/components%2Fagent-session%2Fsrc%2Fpsi%2Fagent_session%2Fdispatch.clj%40L148-L184}
   :psi.architecture.statement/emacs-ui
   #{:psi.evidence/components%2Femacs-ui%2Fpsi-entry.el%40L137-L200}
   :psi.architecture.statement/engine-statecharts
   #{:psi.evidence/components%2Fengine%2Fsrc%2Fpsi%2Fengine%2Fcore.clj%40L46-L58
     :psi.evidence/components%2Fengine%2Fsrc%2Fpsi%2Fengine%2Fcore.clj%40L113-L134}
   :psi.architecture.statement/extensions
   #{:psi.evidence/components%2Fagent-session%2Fsrc%2Fpsi%2Fagent_session%2Fextensions.clj%40L1-L44
     :psi.evidence/components%2Fagent-session%2Fsrc%2Fpsi%2Fagent_session%2Fcontext.clj%40L300-L319}
   :psi.architecture.statement/introspection
   #{:psi.evidence/components%2Fintrospection%2Fsrc%2Fpsi%2Fintrospection%2Fcore.clj%40L55-L69
     :psi.evidence/components%2Fintrospection%2Fsrc%2Fpsi%2Fintrospection%2Fcore.clj%40L136-L165
     :psi.evidence/components%2Fintrospection%2Fsrc%2Fpsi%2Fintrospection%2Fcore.clj%40L167-L245}
   :psi.architecture.statement/query-eql
   #{:psi.evidence/components%2Fquery%2Fsrc%2Fpsi%2Fquery%2Fcore.clj%40L64-L76
     :psi.evidence/components%2Fquery%2Fsrc%2Fpsi%2Fquery%2Fcore.clj%40L121-L144}
   :psi.architecture.statement/rpc
   #{:psi.evidence/components%2Frpc%2Fsrc%2Fpsi%2Frpc.clj%40L16-L28}
   :psi.architecture.statement/tui
   #{:psi.evidence/components%2Ftui%2Fsrc%2Fpsi%2Ftui%2Fcore.clj%40L116-L167
     :psi.evidence/components%2Ftui%2Fsrc%2Fpsi%2Ftui%2Fcore.clj%40L171-L285}})

(def expected-evidence-rows
  (sort
   (for [[statement-id evidence-ids] expected-evidence
         evidence-id evidence-ids]
     [statement-id evidence-id evidence-revision])))

(def evidence-query
  [:find '?statement-id '?evidence-id '?evidence-revision
   :in '$ '?revision
   :where
   ['?statement :model.entity/id '?statement-id]
   ['?statement :model.entity/type :psi.architecture-statement/statement]
   ['?statement :model.view/member-of '?revision]
   ['?statement :psi.architecture-statement/provenance '?evidence]
   ['?evidence :model.entity/id '?evidence-id]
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
                                                             evidence-revision]))
          evidence-report (require-valid! query/query-project-report?
                                          :model.query/valid?
                                          (query/query-project root evidence-query
                                                               [:psi.architecture/revision-r1]))
          status-report (require-valid! query/query-project-report?
                                        :model.query/valid?
                                        (query/query-project root status-query
                                                             [:psi.architecture/revision-r1]))]
      (assert (:model.datahike/verified? rebuild-report))
      (let [rows (:model.query/rows query-report)
            evidence-rows (:model.query/rows evidence-report)
            status-rows (:model.query/rows status-report)]
        (assert (= (count expected-rows) (:model.query/row-count query-report)))
        (assert (= (count expected-rows) (count rows)))
        (assert (= expected-rows (sort-by first rows)))
        (assert (= (count expected-evidence-rows)
                   (:model.query/row-count evidence-report)))
        (assert (= (count expected-evidence-rows) (count evidence-rows)))
        (assert (= expected-evidence-rows (sort evidence-rows)))
        (assert (= (count expected-status-rows) (:model.query/row-count status-report)))
        (assert (= (count expected-status-rows) (count status-rows)))
        (assert (= expected-status-rows (sort-by first status-rows))))
      (println (pr-str {:project-valid (:model.project/valid? project-report)
                        :model-view-valid (:model.view.validation/valid? model-view-report)
                        :architecture-valid (:architecture.reasoning.validation/valid? architecture-report)
                        :rebuild-verified (:model.datahike/verified? rebuild-report)
                        :statement-ids (:model.query/rows query-report)
                        :statement-evidence (:model.query/rows evidence-report)
                        :statement-statuses (:model.query/rows status-report)})))
    (finally
      (delete-tree! root))))
