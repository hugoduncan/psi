(ns psi.architecture-model-lifecycle
  (:import (java.nio.file Files Path)))

(defn delete-tree!
  "Recursively deletes a disposable architecture-model filesystem tree."
  [^Path root]
  (when (Files/exists root (make-array java.nio.file.LinkOption 0))
    (with-open [paths (Files/walk root (make-array java.nio.file.FileVisitOption 0))]
      (run! Files/deleteIfExists
            (sort-by #(.getNameCount ^Path %) >
                     (iterator-seq (.iterator paths)))))))

(defn run-with-cleanup!
  "Runs body, then every cleanup, preserving the primary failure.

   Cleanup-only failures are surfaced. Later cleanup failures are attached to
   the first failure as suppressed exceptions."
  [body cleanups]
  (let [result (volatile! nil)
        primary-error (volatile! nil)]
    (try
      (vreset! result (body))
      (catch Throwable error
        (vreset! primary-error error)))
    (doseq [cleanup cleanups]
      (try
        (cleanup)
        (catch Throwable cleanup-error
          (if-let [error @primary-error]
            (when-not (identical? error cleanup-error)
              (.addSuppressed ^Throwable error cleanup-error))
            (vreset! primary-error cleanup-error)))))
    (if-let [error @primary-error]
      (throw error)
      @result)))
