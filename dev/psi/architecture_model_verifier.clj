(ns psi.architecture-model-verifier
  "Parses and verifies psi's bounded Metara architecture-model contracts."
  (:require [clojure.java.shell :as shell]
            [clojure.string :as string]
            [modelling-platform.architecture-reasoning :as architecture-reasoning]
            [modelling-platform.datahike :as datahike]
            [modelling-platform.model-view :as model-view]
            [modelling-platform.project :as project]
            [modelling-platform.query :as query]
            [psi.architecture-model-lifecycle :as lifecycle])
  (:import (java.nio.charset StandardCharsets)
           (java.nio.file Files Path)
           (java.nio.file.attribute FileAttribute)))

(def ledger-path
  "doc/architecture-model-evidence.md")

(defn require-contract!
  "Requires condition or throws a diagnostic verifier contract failure."
  [condition message]
  (when-not condition
    (throw (ex-info message
                    {:psi.architecture-model-verifier/contract-failure true}))))

(def status-by-classification
  {"observed implementation" :psi.architecture-statement/status-observed-implementation
   "documented current/migration state" :psi.architecture-statement/status-documented-current-migration
   "documented intent" :psi.architecture-statement/status-documented-intent
   "inference" :psi.architecture-statement/status-inference})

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

(defn table-cells
  "Returns the cells of a conventionally spaced Markdown table row."
  [line]
  (let [line (string/trim line)]
    (require-contract! (and (string/starts-with? line "|")
                            (string/ends-with? line "|"))
                       (str "Malformed ledger table row: " line))
    (-> (subs line 1 (dec (count line)))
        (string/split #"\|")
        (->> (mapv string/trim)))))

(defn require-distinct!
  "Rejects duplicate retrieval-contract rows with a local diagnostic."
  [kind rows]
  (require-contract! (= (count rows) (count (set rows)))
                     (str "The ledger has duplicate " kind " rows.")))

(defn canonical-evidence-id
  "Encodes a ledger repository range as its project-owned evidence identity."
  [path start end]
  (let [encoded-path (apply str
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

(def evidence-locator-pattern
  "The canonical backtick-delimited repository source-range locator."
  #"`([^`]+):L([1-9]\d*)-L([1-9]\d*)`")

(def evidence-locator-list-pattern
  "The complete canonical semicolon-separated evidence-cell grammar."
  #"`[^`]+:L[1-9]\d*-L[1-9]\d*`(?:; `[^`]+:L[1-9]\d*-L[1-9]\d*`)*")

(defn repository-relative-path?
  "Returns whether path is a normalized, non-traversing repository-relative Git path."
  [path]
  (and (not (string/starts-with? path "/"))
       (not (string/ends-with? path "/"))
       (not (string/includes? path "//"))
       (not-any? #{"." ".."} (string/split path #"/"))))

(defn parse-evidence
  "Returns every repository range from one complete ledger evidence cell."
  [evidence]
  (let [malformed-message (str "Malformed ledger evidence: " evidence)]
    (require-contract! (re-matches evidence-locator-list-pattern evidence)
                       malformed-message)
    (mapv (fn [[_ path start-text end-text]]
            (require-contract! (repository-relative-path? path)
                               (str "Ledger evidence path must be normalized, repository-relative, and non-traversing: " path))
            (let [start (parse-long start-text)
                  end (parse-long end-text)]
              (require-contract! (and start end) malformed-message)
              {:id (canonical-evidence-id path start end)
               :path path
               :start start
               :end end}))
          (re-seq evidence-locator-pattern evidence))))

(defn git-lines
  "Returns lines in path at revision in repository-root, or fails with Git's diagnostic."
  [repository-root revision path]
  (let [{:keys [exit out err]} (shell/sh "git" "show" (str revision ":" path)
                                         :dir repository-root)]
    (require-contract! (zero? exit)
                       (str "Ledger evidence is unavailable at " revision ":" path ": " err))
    (string/split-lines out)))

(defn inclusive-line-range?
  "Returns whether start and end form a one-based inclusive range within line-count."
  [line-count start end]
  (<= 1 start end line-count))

(defn require-evidence-ranges-at-revision!
  "Verifies every ledger evidence range resolves at its recorded Git revision."
  [repository-root revision entries]
  (doseq [{:keys [id evidence]} entries
          {:keys [path start end]} evidence]
    (let [line-count (count (git-lines repository-root revision path))]
      (require-contract! (inclusive-line-range? line-count start end)
                         (str "Ledger evidence range is invalid at " revision ":" path
                              ":L" start "-L" end " for " id)))))

(defn ledger-rows
  "Returns only data rows, rejecting malformed architecture-ledger table rows."
  [contents]
  (let [rows (->> (string/split-lines contents)
                  (filter #(string/starts-with? (string/trim %) "|"))
                  (mapv table-cells))]
    (require-contract! (<= 2 (count rows)) "The ledger must contain its header and data rows.")
    (require-contract! (= ["Statement identity" "Statement" "Classification" "Authoritative evidence"]
                          (first rows))
                       "The ledger has an unexpected table header.")
    (require-contract! (= 4 (count (second rows)))
                       "The ledger table separator must contain exactly four cells.")
    (require-contract! (every? #(re-matches #"-{3,}" %) (second rows))
                       "The ledger has an invalid table separator.")
    (doseq [row (drop 2 rows)]
      (require-contract! (= 4 (count row)) (str "Malformed ledger table row: " row)))
    (vec (drop 2 rows))))

(defn parse-ledger-contents
  "Parses ledger Markdown into deterministic retrieval contracts."
  [contents]
  (let [revision-declarations (mapv second
                                    (re-seq #"Git revision\s+`([^`]*)`" contents))
        entries (mapv (fn [[identity statement classification evidence]]
                        (require-contract! (and (string/starts-with? identity "`:")
                                                (string/ends-with? identity "`"))
                                           (str "Invalid ledger statement identity: " identity))
                        (let [id (keyword (subs identity 2 (dec (count identity))))
                              text (string/replace statement #"`" "")]
                          (require-contract! (not (string/blank? text))
                                             (str "Ledger statement text must not be blank: " id))
                          {:id id
                           :text text
                           :status (get status-by-classification classification)
                           :evidence (parse-evidence evidence)}))
                      (ledger-rows contents))]
    (require-contract! (= 1 (count revision-declarations))
                       "The ledger must record exactly one immutable Git revision.")
    (let [revision (first revision-declarations)]
      (require-contract! (re-matches #"[0-9a-f]{40}" revision)
                         "The ledger must record a 40-character lowercase immutable Git revision.")
      (require-contract! (every? :status entries) "The ledger has an unsupported classification.")
      (require-distinct! "statement" (mapv :id entries))
      (let [statement-rows (sort-by first (mapv (juxt :id :text) entries))
            status-rows (sort-by first (mapv (juxt :id :status) entries))
            evidence-rows (sort (mapcat (fn [{:keys [id evidence]}]
                                          (map #(vector id (:id %) revision) evidence))
                                        entries))]
        (require-distinct! "statement/text" statement-rows)
        (require-distinct! "statement/status" status-rows)
        (require-distinct! "statement/evidence" evidence-rows)
        {:revision revision
         :entries entries
         :statement-rows statement-rows
         :status-rows status-rows
         :evidence-rows evidence-rows}))))

(defn parse-ledger
  "Reads ledger Markdown into deterministic retrieval contracts."
  [path]
  (parse-ledger-contents (slurp path)))

(defn require-bounded-statement-scope!
  "Verifies that parsed contracts contain exactly psi's fixed architecture scope."
  [{:keys [statement-rows]}]
  (let [actual-statement-ids (mapv first statement-rows)]
    (require-contract! (= (vec (sort bounded-statement-ids)) actual-statement-ids)
                       (str "The ledger must contain exactly the fixed bounded statement scope: expected "
                            bounded-statement-ids ", got " actual-statement-ids))))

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

(def transaction-source-pattern
  "The canonical relative path of a lowercase UUID-v7 transaction source."
  #"transactions/[0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}\.edn")

(defn regular-file-not-link?
  "Returns whether path is a regular file rather than a symbolic link."
  [^Path path]
  (and (not (Files/isSymbolicLink path))
       (Files/isRegularFile path (make-array java.nio.file.LinkOption 0))))

(defn directory-not-link?
  "Returns whether path is a directory rather than a symbolic link."
  [^Path path]
  (and (not (Files/isSymbolicLink path))
       (Files/isDirectory path (make-array java.nio.file.LinkOption 0))))

(defn require-canonical-source-tree!
  "Verifies that a project-model tree contains canonical source paths only."
  [^Path model-root]
  (require-contract! (directory-not-link? model-root)
                     "The canonical project model root must be a directory, not a symbolic link.")
  (require-contract! (regular-file-not-link? (.resolve model-root "project-model.edn"))
                     "The canonical project model must contain project-model.edn.")
  (require-contract! (directory-not-link? (.resolve model-root "transactions"))
                     "The canonical project model must contain a transactions directory.")
  (with-open [paths (Files/walk model-root (make-array java.nio.file.FileVisitOption 0))]
    (doseq [^Path path (iterator-seq (.iterator paths))
            :let [relative (str (.relativize model-root path))]
            :when (not (string/blank? relative))]
      (require-contract! (or (and (= "project-model.edn" relative)
                                  (regular-file-not-link? path))
                             (and (= "transactions" relative)
                                  (directory-not-link? path))
                             (and (re-matches transaction-source-pattern relative)
                                  (regular-file-not-link? path)))
                         (str "Non-canonical project-model artifact: " relative)))))

(defn copy-canonical-tree!
  "Copies canonical model source into a disposable project root."
  [^Path source-root ^Path project-root]
  (let [destination-root (.resolve project-root ".project-model")]
    (try
      (with-open [paths (Files/walk source-root (make-array java.nio.file.FileVisitOption 0))]
        (doseq [^Path source (iterator-seq (.iterator paths))
                :let [destination (.resolve destination-root
                                            (.relativize source-root source))]]
          (if (Files/isDirectory source (make-array java.nio.file.LinkOption 0))
            (Files/createDirectories destination (make-array FileAttribute 0))
            (Files/copy source destination (make-array java.nio.file.CopyOption 0)))))
      destination-root
      (catch Throwable error
        (throw (ex-info (str "Failed to copy canonical project model from " source-root
                             " to " destination-root ": " (.getMessage error))
                        {:source (str source-root)
                         :destination (str destination-root)
                         :cause (.getMessage error)}
                        error))))))

(defn delete-tree!
  "Deletes a disposable projection tree after verification."
  [^Path path]
  (when (Files/exists path (make-array java.nio.file.LinkOption 0))
    (with-open [paths (Files/walk path (make-array java.nio.file.FileVisitOption 0))]
      (doseq [child (reverse (sort (iterator-seq (.iterator paths))))]
        (Files/deleteIfExists child)))))

(defn with-verification-root
  "Runs body with a disposable verification root and always removes that root."
  [body]
  (let [root (Files/createTempDirectory "psi-architecture-verification-"
                                        (make-array FileAttribute 0))]
    (lifecycle/run-with-cleanup! #(body root) [#(delete-tree! root)])))

(defn require-valid!
  "Returns a valid public report, with contextual shape and validity diagnostics."
  [kind predicate validity-key report]
  (require-contract! (predicate report)
                     (str kind " report has an invalid public shape: " (pr-str report)))
  (require-contract! (get report validity-key)
                     (str kind " report is not valid at " validity-key ": " (pr-str report)))
  report)

(defn require-verified-projection!
  "Returns a verified projection rebuild report, retaining failure diagnostics."
  [report]
  (require-contract! (:model.datahike/verified? report)
                     (str "Projection rebuild report is not verified at :model.datahike/verified?: "
                          (pr-str report)))
  report)

(defn require-query-rows!
  "Verifies an exact deterministic retrieval contract and returns the report."
  [kind expected report sorter]
  (let [rows (:model.query/rows report)
        expected-count (count expected)
        reported-count (:model.query/row-count report)]
    (require-contract! (= expected-count reported-count)
                       (str kind " query reported " reported-count " rows; expected " expected-count "."))
    (require-contract! (= expected-count (count rows))
                       (str kind " query returned " (count rows) " rows; expected " expected-count "."))
    (require-contract! (= (count rows) (count (set rows)))
                       (str kind " query returned duplicate rows."))
    (require-contract! (= expected (sorter rows))
                       (str kind " query rows do not match the expected retrieval contract."))
    report))

(defn verify-at-root!
  "Validates, rebuilds, and retrieves the selected-head projection at root."
  [ledger ^Path root]
  (let [model-root (Path/of ".project-model" (make-array String 0))]
    (require-bounded-statement-scope! ledger)
    (require-evidence-ranges-at-revision! "." (:revision ledger) (:entries ledger))
    (require-canonical-source-tree! model-root)
    (copy-canonical-tree! model-root root)
    (let [project-report (require-valid! "Project validation"
                                         #(project/project-validation-report? root %)
                                         :model.project/valid? (project/validate-project root))
          graph (:model.project/graph project-report)
          model-view-report (require-valid! "Model-view semantic validation"
                                            model-view/semantic-validation-report?
                                            :model.view.validation/valid? (model-view/validate-semantics graph))
          architecture-report (require-valid! "Architecture semantic validation"
                                              architecture-reasoning/semantic-validation-report?
                                              :architecture.reasoning.validation/valid? (architecture-reasoning/validate-semantics graph))
          rebuild-report (require-verified-projection!
                          (require-valid! "Projection rebuild"
                                          datahike/rebuild-report? :model.datahike/valid?
                                          (datahike/rebuild-project root)))
          query-report (require-valid! "Statement query"
                                       query/query-project-report? :model.query/valid?
                                       (query/query-project root statement-query [:psi.architecture/revision-r1 (:revision ledger)]))
          evidence-report (require-valid! "Evidence query"
                                          query/query-project-report? :model.query/valid?
                                          (query/query-project root evidence-query [:psi.architecture/revision-r1]))
          status-report (require-valid! "Status query"
                                        query/query-project-report? :model.query/valid?
                                        (query/query-project root status-query [:psi.architecture/revision-r1]))]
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
                        :statement-statuses (:model.query/rows status-report)})))))

(defn verify!
  "Validates, rebuilds, and retrieves a disposable selected-head projection."
  ([] (verify! ledger-path))
  ([path]
   (let [ledger (parse-ledger path)]
     (with-verification-root #(verify-at-root! ledger %)))))

(defn -main [& _]
  (verify!))
