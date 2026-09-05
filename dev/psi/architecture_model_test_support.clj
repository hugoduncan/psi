(ns psi.architecture-model-test-support
  (:require [clojure.java.shell :as shell]
            [clojure.string :as string]
            [psi.architecture-model-lifecycle :as lifecycle])
  (:import (java.nio.file Files Path)))

(def run-with-cleanup!
  "Test-facing alias for the shared architecture-model lifecycle contract."
  lifecycle/run-with-cleanup!)

(defn run-git!
  "Runs a Git fixture command with repository-local policy or fails immediately."
  [root & arguments]
  (let [{:keys [exit out err] :as result}
        (apply shell/sh
               (concat ["git"
                        "-c" "commit.gpgsign=false"
                        "-c" "core.hooksPath=disabled-hooks"
                        "-c" "user.email=test@example.com"
                        "-c" "user.name=Test"]
                       arguments
                       [:dir (str root)]))]
    (when-not (zero? exit)
      (throw (ex-info (str "Git fixture setup failed: "
                           (string/join " " arguments) "\n" err out)
                      {:arguments arguments :exit exit})))
    result))

(defn delete-tree!
  "Recursively deletes a test-owned filesystem tree."
  [^Path root]
  (when (Files/exists root (make-array java.nio.file.LinkOption 0))
    (with-open [paths (Files/walk root (make-array java.nio.file.FileVisitOption 0))]
      (run! Files/deleteIfExists
            (sort-by #(.getNameCount ^Path %) >
                     (iterator-seq (.iterator paths)))))))

(defn capture-exception
  "Returns the exception thrown by f, or nil when f succeeds."
  [f]
  (try
    (f)
    nil
    (catch Throwable error
      error)))

(defn exception-message
  "Returns the first diagnostic line from f's exception, without assert's prefix."
  [f]
  (some-> (capture-exception f)
          .getMessage
          string/split-lines
          first
          (string/replace "Assert failed: " "")))
