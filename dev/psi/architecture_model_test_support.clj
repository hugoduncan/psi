(ns psi.architecture-model-test-support)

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
            (.addSuppressed ^Throwable error cleanup-error)
            (vreset! primary-error cleanup-error)))))
    (if-let [error @primary-error]
      (throw error)
      @result)))
