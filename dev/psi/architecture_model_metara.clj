(ns psi.architecture-model-metara
  "Validates and queries a disposable Metara architecture projection."
  (:require [modelling-platform.architecture-reasoning :as architecture-reasoning]
            [modelling-platform.datahike :as datahike]
            [modelling-platform.model-view :as model-view]
            [modelling-platform.project :as project]
            [modelling-platform.query :as query]
            [psi.architecture-model-contract :as contract]))

(def statement-query
  [:find '?statement-id '?text :in '$ '?revision '?evidence-revision :where
   ['?statement :model.entity/id '?statement-id]
   ['?statement :model.entity/type :psi.architecture-statement/statement]
   ['?statement :model.view/member-of '?revision]
   ['?statement :psi.architecture-statement/text '?text]
   ['?statement :psi.architecture-statement/provenance '?evidence]
   ['?evidence :psi.architecture-statement/repository-revision '?evidence-revision]])

(def status-query
  [:find '?statement-id '?status :in '$ '?revision :where
   ['?statement :model.entity/id '?statement-id]
   ['?statement :model.entity/type :psi.architecture-statement/statement]
   ['?statement :model.view/member-of '?revision]
   ['?statement :psi.architecture-statement/status '?status]])

(def evidence-query
  [:find '?statement-id '?evidence-id '?evidence-revision :in '$ '?revision :where
   ['?statement :model.entity/id '?statement-id]
   ['?statement :model.entity/type :psi.architecture-statement/statement]
   ['?statement :model.view/member-of '?revision]
   ['?statement :psi.architecture-statement/provenance '?evidence]
   ['?evidence :model.entity/id '?evidence-id]
   ['?evidence :psi.architecture-statement/repository-revision '?evidence-revision]])

(defn require-valid!
  "Returns a valid public report, with contextual shape and validity diagnostics."
  [kind predicate validity-key report]
  (contract/require-contract! (predicate report)
                              (str kind " report has an invalid public shape: " (pr-str report)))
  (contract/require-contract! (get report validity-key)
                              (str kind " report is not valid at " validity-key ": " (pr-str report)))
  report)

(defn require-verified-projection!
  "Returns a verified projection rebuild report, retaining failure diagnostics."
  [report]
  (contract/require-contract!
   (:model.datahike/verified? report)
   (str "Projection rebuild report is not verified at :model.datahike/verified?: "
        (pr-str report)))
  report)

(defn require-query-rows!
  "Verifies an exact deterministic retrieval contract and returns the report."
  [kind expected report sorter]
  (let [rows (:model.query/rows report)
        expected-count (count expected)
        reported-count (:model.query/row-count report)]
    (contract/require-contract!
     (= expected-count reported-count)
     (str kind " query reported " reported-count " rows; expected " expected-count "."))
    (contract/require-contract!
     (= expected-count (count rows))
     (str kind " query returned " (count rows) " rows; expected " expected-count "."))
    (contract/require-contract! (= (count rows) (count (set rows)))
                                (str kind " query returned duplicate rows."))
    (contract/require-contract! (= expected (sorter rows))
                                (str kind " query rows do not match the expected retrieval contract."))
    report))

(defn verify-project!
  "Validates, rebuilds, and retrieves a copied canonical project at root."
  [ledger root]
  (let [project-report (require-valid! "Project validation"
                                       #(project/project-validation-report? root %)
                                       :model.project/valid? (project/validate-project root))
        graph (:model.project/graph project-report)
        model-view-report (require-valid! "Model-view semantic validation"
                                          model-view/semantic-validation-report?
                                          :model.view.validation/valid?
                                          (model-view/validate-semantics graph))
        architecture-report (require-valid! "Architecture semantic validation"
                                            architecture-reasoning/semantic-validation-report?
                                            :architecture.reasoning.validation/valid?
                                            (architecture-reasoning/validate-semantics graph))
        rebuild-report (require-verified-projection!
                        (require-valid! "Projection rebuild"
                                        datahike/rebuild-report?
                                        :model.datahike/valid?
                                        (datahike/rebuild-project root)))
        query-report (require-valid! "Statement query"
                                     query/query-project-report?
                                     :model.query/valid?
                                     (query/query-project
                                      root statement-query
                                      [:psi.architecture/revision-r1 (:revision ledger)]))
        evidence-report (require-valid! "Evidence query"
                                        query/query-project-report?
                                        :model.query/valid?
                                        (query/query-project
                                         root evidence-query
                                         [:psi.architecture/revision-r1]))
        status-report (require-valid! "Status query"
                                      query/query-project-report?
                                      :model.query/valid?
                                      (query/query-project
                                       root status-query
                                       [:psi.architecture/revision-r1]))]
    (doseq [[kind expected report sorter]
            [["Statement" (:statement-rows ledger) query-report #(sort-by first %)]
             ["Evidence" (:evidence-rows ledger) evidence-report sort]
             ["Status" (:status-rows ledger) status-report #(sort-by first %)]]]
      (require-query-rows! kind expected report sorter))
    (println (pr-str {:project-valid (:model.project/valid? project-report)
                      :model-view-valid (:model.view.validation/valid? model-view-report)
                      :architecture-valid (:architecture.reasoning.validation/valid? architecture-report)
                      :rebuild-verified (:model.datahike/verified? rebuild-report)
                      :statement-ids (:model.query/rows query-report)
                      :statement-evidence (:model.query/rows evidence-report)
                      :statement-statuses (:model.query/rows status-report)}))))
