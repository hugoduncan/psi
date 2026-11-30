(ns psi.architecture-model-launcher
  (:require [babashka.process :as process]
            [clojure.string :as string]))

(def metara-sha "298ada17b8cc72f5c9755772cd8cdbffdbb4ea14")

(defn git-output
  "Runs a read-only Git inspection command in root."
  [root & args]
  (let [result @(process/process (into ["git" "-C" root] args)
                                 {:out :string :err :string})]
    (when-not (zero? (:exit result))
      (throw (ex-info (str "Metara checkout inspection failed: "
                           (string/trim (:err result)))
                      {:exit (:exit result)})))
    (string/trim (:out result))))

(defn checkout-status
  "Classifies porcelain status lines into tracked changes and untracked files."
  [root]
  (let [lines (->> (git-output root "status" "--porcelain=v1"
                               "--untracked-files=all")
                   string/split-lines
                   (remove string/blank?))]
    {:tracked (vec (remove #(string/starts-with? % "?? ") lines))
     :untracked (vec (filter #(string/starts-with? % "?? ") lines))}))

(defn inspect-checkout!
  "Reports untracked files and rejects staged or unstaged tracked changes."
  [root]
  (let [{:keys [tracked untracked] :as status} (checkout-status root)]
    (when (seq untracked)
      (binding [*out* *err*]
        (println "METARA_ROOT has untracked files excluded from the pinned dependency:")
        (run! println untracked)))
    (when (seq tracked)
      (throw (ex-info "METARA_ROOT has staged or unstaged tracked changes."
                      {:tracked tracked})))
    status))

(defn metara-coordinate-for-root
  "Builds the pinned Metara coordinate for a supplied local checkout."
  [supplied-root]
  (let [root (git-output supplied-root "rev-parse" "--show-toplevel")]
    (inspect-checkout! root)
    (git-output root "cat-file" "-e" (str metara-sha "^{commit}"))
    {'org.hugoduncan/metara
     {:git/url (str (.toUri (.toRealPath
                             (java.nio.file.Paths/get
                              root (make-array String 0))
                             (make-array java.nio.file.LinkOption 0))))
      :git/sha metara-sha
      :deps/root "projects/model-platform-api"}}))

(defn metara-coordinate
  "Builds the pinned Metara coordinate from the configured local checkout."
  []
  (let [supplied-root (System/getenv "METARA_ROOT")]
    (when (string/blank? supplied-root)
      (throw (ex-info "Set METARA_ROOT to a local Metara Git checkout." {})))
    (metara-coordinate-for-root supplied-root)))

(def commands
  {"verify" ["-M:architecture-model" "dev/verify-architecture-model.clj"]
   "test" ["-M:architecture-model:test-paths" "-m" "scry.cli"
           "--namespace" "psi.architecture-model-launcher-test"
           "--namespace" "psi.architecture-model-test-support-test"
           "--namespace" "psi.architecture-model-ledger-test"
           "--namespace" "psi.architecture-model-source-test"
           "--namespace" "psi.architecture-model-metara-test"
           "--namespace" "psi.architecture-model-verifier-test"]
   "smoke" ["-M:architecture-model:test-paths" "-m" "scry.cli"
            "--namespace" "psi.architecture-model-launcher-smoke-test"]})

(defn command-for-operation
  "Returns the Clojure arguments for a supported launcher operation."
  [operation]
  (or (get commands operation)
      (throw (ex-info "Usage: bb dev/run-architecture-model.clj [verify|test|smoke]" {}))))

(defn clojure-command
  "Builds the complete child command from a dependency coordinate and operation."
  [coordinate operation]
  (into ["clojure" "-Srepro" "-Sdeps" (pr-str {:deps coordinate})]
        (command-for-operation operation)))

(defn run-architecture-model!
  "Runs the selected architecture-model operation and returns its exit status."
  [args]
  (let [operation (or (first args) "verify")]
    (command-for-operation operation)
    (let [command (clojure-command (metara-coordinate) operation)
          result @(process/process command {:inherit true})]
      (:exit result))))
