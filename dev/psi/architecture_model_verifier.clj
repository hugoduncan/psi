(ns psi.architecture-model-verifier
  "Orchestrates psi's bounded Metara architecture-model verification."
  (:require [psi.architecture-model-ledger :as ledger]
            [psi.architecture-model-lifecycle :as lifecycle]
            [psi.architecture-model-metara :as metara]
            [psi.architecture-model-source :as source])
  (:import (java.nio.file Files Path)
           (java.nio.file.attribute FileAttribute)))

(def ledger-path
  "doc/architecture-model-evidence.md")

(defn with-verification-root
  "Runs body with a disposable verification root and always removes that root."
  [body]
  (let [root (Files/createTempDirectory "psi-architecture-verification-"
                                        (make-array FileAttribute 0))]
    (lifecycle/run-with-cleanup! #(body root) [#(lifecycle/delete-tree! root)])))

(defn verify-at-root!
  "Checks canonical inputs, then validates and retrieves their disposable projection."
  [parsed-ledger ^Path root]
  (let [model-root (Path/of ".project-model" (make-array String 0))]
    (ledger/require-bounded-statement-scope! parsed-ledger)
    (source/require-evidence-ranges-at-revision!
     "." (:revision parsed-ledger) (:entries parsed-ledger))
    (source/require-canonical-source-tree! model-root)
    (source/copy-canonical-tree! model-root root)
    (metara/verify-project! parsed-ledger root)))

(defn verify!
  "Validates, rebuilds, and retrieves a disposable selected-head projection."
  ([] (verify! ledger-path))
  ([path]
   (let [parsed-ledger (ledger/parse-ledger path)]
     (with-verification-root #(verify-at-root! parsed-ledger %)))))

(defn -main [& _]
  (verify!))
