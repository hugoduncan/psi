(ns psi.architecture-model-source
  "Verifies and copies canonical architecture source and its Git evidence."
  (:require [clojure.java.shell :as shell]
            [clojure.string :as string]
            [psi.architecture-model-contract :as contract])
  (:import (java.nio.file Files Path)
           (java.nio.file.attribute FileAttribute)))

(defn git-lines
  "Returns lines in path at revision in repository-root, or fails with Git's diagnostic."
  [repository-root revision path]
  (let [{:keys [exit out err]} (shell/sh "git" "show" (str revision ":" path)
                                         :dir repository-root)]
    (contract/require-contract! (zero? exit)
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
      (contract/require-contract!
       (inclusive-line-range? line-count start end)
       (str "Ledger evidence range is invalid at " revision ":" path
            ":L" start "-L" end " for " id)))))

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
  (contract/require-contract!
   (directory-not-link? model-root)
   "The canonical project model root must be a directory, not a symbolic link.")
  (contract/require-contract!
   (regular-file-not-link? (.resolve model-root "project-model.edn"))
   "The canonical project model must contain project-model.edn.")
  (contract/require-contract!
   (directory-not-link? (.resolve model-root "transactions"))
   "The canonical project model must contain a transactions directory.")
  (with-open [paths (Files/walk model-root (make-array java.nio.file.FileVisitOption 0))]
    (doseq [^Path path (iterator-seq (.iterator paths))
            :let [relative (str (.relativize model-root path))]
            :when (not (string/blank? relative))]
      (contract/require-contract!
       (or (and (= "project-model.edn" relative)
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
