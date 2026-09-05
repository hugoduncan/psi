(ns psi.architecture-model-ledger
  "Parses psi's architecture evidence ledger into bounded retrieval contracts."
  (:require [clojure.string :as string]
            [psi.architecture-model-contract :as contract])
  (:import (java.nio.charset StandardCharsets)))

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
    (contract/require-contract! (and (string/starts-with? line "|")
                                     (string/ends-with? line "|"))
                                (str "Malformed ledger table row: " line))
    (-> (subs line 1 (dec (count line)))
        (string/split #"\|")
        (->> (mapv string/trim)))))

(defn require-distinct!
  "Rejects duplicate retrieval-contract rows with a local diagnostic."
  [kind rows]
  (contract/require-contract! (= (count rows) (count (set rows)))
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
    (contract/require-contract! (re-matches evidence-locator-list-pattern evidence)
                                malformed-message)
    (mapv (fn [[_ path start-text end-text]]
            (contract/require-contract!
             (repository-relative-path? path)
             (str "Ledger evidence path must be normalized, repository-relative, and non-traversing: " path))
            (let [start (parse-long start-text)
                  end (parse-long end-text)]
              (contract/require-contract! (and start end) malformed-message)
              {:id (canonical-evidence-id path start end)
               :path path
               :start start
               :end end}))
          (re-seq evidence-locator-pattern evidence))))

(defn ledger-rows
  "Returns only data rows, rejecting malformed architecture-ledger table rows."
  [contents]
  (let [rows (->> (string/split-lines contents)
                  (filter #(string/starts-with? (string/trim %) "|"))
                  (mapv table-cells))]
    (contract/require-contract! (<= 2 (count rows))
                                "The ledger must contain its header and data rows.")
    (contract/require-contract!
     (= ["Statement identity" "Statement" "Classification" "Authoritative evidence"]
        (first rows))
     "The ledger has an unexpected table header.")
    (contract/require-contract! (= 4 (count (second rows)))
                                "The ledger table separator must contain exactly four cells.")
    (contract/require-contract! (every? #(re-matches #"-{3,}" %) (second rows))
                                "The ledger has an invalid table separator.")
    (doseq [row (drop 2 rows)]
      (contract/require-contract! (= 4 (count row))
                                  (str "Malformed ledger table row: " row)))
    (vec (drop 2 rows))))

(defn parse-ledger-contents
  "Parses ledger Markdown into deterministic retrieval contracts."
  [contents]
  (let [revision-declarations (mapv second
                                    (re-seq #"Git revision\s+`([^`]*)`" contents))
        entries (mapv (fn [[identity statement classification evidence]]
                        (contract/require-contract!
                         (and (string/starts-with? identity "`:")
                              (string/ends-with? identity "`"))
                         (str "Invalid ledger statement identity: " identity))
                        (let [id (keyword (subs identity 2 (dec (count identity))))
                              text (string/replace statement #"`" "")]
                          (contract/require-contract!
                           (not (string/blank? text))
                           (str "Ledger statement text must not be blank: " id))
                          {:id id
                           :text text
                           :status (get status-by-classification classification)
                           :evidence (parse-evidence evidence)}))
                      (ledger-rows contents))]
    (contract/require-contract! (= 1 (count revision-declarations))
                                "The ledger must record exactly one immutable Git revision.")
    (let [revision (first revision-declarations)]
      (contract/require-contract!
       (re-matches #"[0-9a-f]{40}" revision)
       "The ledger must record a 40-character lowercase immutable Git revision.")
      (contract/require-contract! (every? :status entries)
                                  "The ledger has an unsupported classification.")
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
    (contract/require-contract!
     (= (vec (sort bounded-statement-ids)) actual-statement-ids)
     (str "The ledger must contain exactly the fixed bounded statement scope: expected "
          bounded-statement-ids ", got " actual-statement-ids))))
