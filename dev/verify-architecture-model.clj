;; Validates and retrieves the disposable psi Metara architecture projection.
(require '[clojure.java.shell :as shell]
         '[clojure.string :as string]
         '[modelling-platform.architecture-reasoning :as architecture-reasoning]
         '[modelling-platform.datahike :as datahike]
         '[modelling-platform.model-view :as model-view]
         '[modelling-platform.project :as project]
         '[modelling-platform.query :as query])
(import '(java.nio.charset StandardCharsets)
        '(java.nio.file Files Path)
        '(java.nio.file.attribute FileAttribute))

(def ledger-path
  "munera/open/257-model-psi-architecture-with-metara/evidence-ledger.md")

(def status-by-classification
  {"observed implementation"
   :psi.architecture-statement/status-observed-implementation
   "documented current/migration state"
   :psi.architecture-statement/status-documented-current-migration
   "documented intent"
   :psi.architecture-statement/status-documented-intent
   "inference"
   :psi.architecture-statement/status-inference})

(defn table-cells
  "Returns the cells of a conventionally spaced Markdown table row."
  [line]
  (let [line (string/trim line)]
    (-> (subs line 1 (dec (count line)))
        string/trim
        (string/split #"\s+\|\s+")
        vec)))

(defn canonical-evidence-id
  "Encodes a ledger repository range as its project-owned evidence identity."
  [path start end]
  (let [encoded-path
        (apply str
               (map (fn [octet]
                      (let [value (bit-and (int octet) 0xff)
                            character (char value)]
                        (if (or (<= (int \A) value (int \Z))
                                (<= (int \a) value (int \z))
                                (<= (int \0) value (int \9))
                                (contains? #{\_ \. \-} character))
                          (str character)
                          (format "%%%02X" value))))
                    (.getBytes path StandardCharsets/UTF_8)))]
    (keyword (str "psi.evidence/" encoded-path "%40L" start "-L" end))))

(defn parse-evidence
  "Returns the repository ranges from a ledger evidence cell."
  [evidence]
  (->> (re-seq #"`([^`]+):L(\d+)-L(\d+)`" evidence)
       (map (fn [[_ path start end]]
              {:id (canonical-evidence-id path start end)
               :path path
               :start (parse-long start)
               :end (parse-long end)}))
       set))

(defn git-lines
  "Returns the lines in path at revision, or fails with Git's diagnostic."
  [revision path]
  (let [{:keys [exit out err]} (shell/sh "git" "show" (str revision ":" path))]
    (assert (zero? exit)
            (str "Ledger evidence is unavailable at " revision ":" path ": " err))
    (string/split-lines out)))

(defn require-evidence-ranges-at-revision!
  "Verifies every ledger evidence range resolves at the recorded Git revision."
  [revision entries]
  (doseq [{:keys [id evidence]} entries
          {:keys [path start end]} evidence]
    (let [line-count (count (git-lines revision path))]
      (assert (<= 1 start end line-count)
              (str "Ledger evidence range is invalid at " revision ":" path
                   ":L" start "-L" end " for " id)))))

(def bounded-statement-ids
  "The fixed acceptance scope, independent of the mutable evidence ledger."
  [:psi.architecture.statement/adapter-convergence
   :psi.architecture.statement/agent-session
   :psi.architecture.statement/ai-providers
   :psi.architecture.statement/app-runtime
   :psi.architecture.statement/canonical-state
   :psi.architecture.statement/dispatch-effects
   :psi.architecture.statement/emacs-ui
   :psi.architecture.statement/engine-statecharts
   :psi.architecture.statement/extensions
   :psi.architecture.statement/introspection
   :psi.architecture.statement/query-eql
   :psi.architecture.statement/rpc
   :psi.architecture.statement/tui])

(defn parse-ledger
  "Reads the bounded architecture ledger into the verifier's expected contracts."
  [path]
  (let [contents (slurp path)
        revision (second (re-find #"Git revision\s+`([0-9a-f]+)`" contents))
        entries (->> (string/split-lines contents)
                     (filter #(string/starts-with? (string/trim %) "|"))
                     (map table-cells)
                     (filter #(= 4 (count %)))
                     (filter #(string/starts-with? (first %) "`:"))
                     (map (fn [[identity statement classification evidence]]
                            {:id (keyword (subs identity 2 (dec (count identity))))
                             :text (string/replace statement #"`" "")
                             :status (get status-by-classification classification)
                             :evidence (parse-evidence evidence)}))
                     vec)]
    (assert revision "The ledger must record its immutable Git revision.")
    (assert (every? :status entries) "The ledger has an unsupported classification.")
    (assert (every? seq (map :evidence entries)) "Each ledger statement needs evidence.")
    (require-evidence-ranges-at-revision! revision entries)
    (let [statement-ids (->> entries (map :id) sort vec)]
      (assert (= bounded-statement-ids statement-ids)
              "The ledger must contain exactly the fixed bounded statement scope.")
      {:revision revision
       :statement-rows (sort-by first (map (juxt :id :text) entries))
       :status-rows (sort-by first (map (juxt :id :status) entries))
       :evidence-rows (sort (mapcat (fn [{:keys [id evidence]}]
                                      (map #(vector id (:id %) revision) evidence))
                                    entries))})))

(def ledger (parse-ledger ledger-path))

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
                                                             (:revision ledger)]))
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
        (assert (= (count (:statement-rows ledger)) (:model.query/row-count query-report)))
        (assert (= (count (:statement-rows ledger)) (count rows)))
        (assert (= (:statement-rows ledger) (sort-by first rows)))
        (assert (= (count (:evidence-rows ledger)) (:model.query/row-count evidence-report)))
        (assert (= (count (:evidence-rows ledger)) (count evidence-rows)))
        (assert (= (:evidence-rows ledger) (sort evidence-rows)))
        (assert (= (count (:status-rows ledger)) (:model.query/row-count status-report)))
        (assert (= (count (:status-rows ledger)) (count status-rows)))
        (assert (= (:status-rows ledger) (sort-by first status-rows))))
      (println (pr-str {:project-valid (:model.project/valid? project-report)
                        :model-view-valid (:model.view.validation/valid? model-view-report)
                        :architecture-valid (:architecture.reasoning.validation/valid? architecture-report)
                        :rebuild-verified (:model.datahike/verified? rebuild-report)
                        :statement-ids (:model.query/rows query-report)
                        :statement-evidence (:model.query/rows evidence-report)
                        :statement-statuses (:model.query/rows status-report)})))
    (finally
      (delete-tree! root))))
