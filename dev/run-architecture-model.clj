#!/usr/bin/env bb

(require '[babashka.process :as process]
         '[clojure.string :as string])

(def metara-sha "298ada17b8cc72f5c9755772cd8cdbffdbb4ea14")

(defn fail! [message]
  (binding [*out* *err*]
    (println message))
  (System/exit 1))

(defn git-output [root & args]
  (let [result @(process/process (into ["git" "-C" root] args)
                                 {:out :string :err :string})]
    (when-not (zero? (:exit result))
      (fail! (str "Metara checkout inspection failed: "
                  (string/trim (:err result)))))
    (string/trim (:out result))))

(defn metara-coordinate []
  (let [supplied-root (System/getenv "METARA_ROOT")]
    (when (string/blank? supplied-root)
      (fail! "Set METARA_ROOT to a clean local Metara Git checkout."))
    (let [root (git-output supplied-root "rev-parse" "--show-toplevel")
          tracked-status (git-output root "status" "--porcelain=v1"
                                     "--untracked-files=no")]
      (when (seq tracked-status)
        (fail! "METARA_ROOT has staged or unstaged tracked changes."))
      (git-output root "cat-file" "-e" (str metara-sha "^{commit}"))
      {'org.hugoduncan/metara
       {:git/url (str (.toURI ^java.io.File
                       (.getCanonicalFile (java.io.File. root))))
        :git/sha metara-sha
        :deps/root "projects/model-platform-api"}})))

(def commands
  {"verify" ["-M:architecture-model" "dev/verify-architecture-model.clj"]
   "test" ["-M:architecture-model:test-paths" "-m" "scry.cli"
           "--namespace" "psi.architecture-model-verifier-test"]})

(let [operation (or (first *command-line-args*) "verify")
      command (get commands operation)]
  (when-not command
    (fail! "Usage: bb dev/run-architecture-model.clj [verify|test]"))
  (let [injected-deps (pr-str {:deps (metara-coordinate)})
        result @(process/process (into ["clojure" "-Srepro" "-Sdeps" injected-deps]
                                       command)
                                 {:inherit true})]
    (System/exit (:exit result))))
