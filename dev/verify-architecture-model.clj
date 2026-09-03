;; Validates and retrieves the disposable psi Metara architecture projection.
(require '[modelling-platform.architecture-reasoning :as architecture-reasoning]
         '[modelling-platform.datahike :as datahike]
         '[modelling-platform.model-view :as model-view]
         '[modelling-platform.project :as project]
         '[modelling-platform.query :as query])
(import '(java.nio.file Files Path)
        '(java.nio.file.attribute FileAttribute))

(def expected-statement-ids
  [[:psi.architecture.statement/adapter-convergence]
   [:psi.architecture.statement/agent-session]
   [:psi.architecture.statement/ai-providers]
   [:psi.architecture.statement/app-runtime]
   [:psi.architecture.statement/canonical-state]
   [:psi.architecture.statement/dispatch-effects]
   [:psi.architecture.statement/emacs-ui]
   [:psi.architecture.statement/engine-statecharts]
   [:psi.architecture.statement/extensions]
   [:psi.architecture.statement/introspection]
   [:psi.architecture.statement/query-eql]
   [:psi.architecture.statement/rpc]
   [:psi.architecture.statement/tui]])

(def statement-query
  [:find '?statement-id
   :in '$ '?revision
   :where
   ['?statement :model.entity/id '?statement-id]
   ['?statement :model.entity/type :psi.architecture-statement/statement]
   ['?statement :model.view/member-of '?revision]
   ['?statement :psi.architecture-statement/provenance '?evidence]])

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
                                                            [:psi.architecture/revision-r1]))]
      (assert (:model.datahike/verified? rebuild-report))
      (assert (= expected-statement-ids (sort (:model.query/rows query-report))))
      (println (pr-str {:project-valid (:model.project/valid? project-report)
                        :model-view-valid (:model.view.validation/valid? model-view-report)
                        :architecture-valid (:architecture.reasoning.validation/valid? architecture-report)
                        :rebuild-verified (:model.datahike/verified? rebuild-report)
                        :statement-ids (:model.query/rows query-report)})))
    (finally
      (delete-tree! root))))
