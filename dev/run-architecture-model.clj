#!/usr/bin/env bb

(load-file "dev/psi/architecture_model_launcher.clj")

(try
  (let [run! (requiring-resolve
              'psi.architecture-model-launcher/run-architecture-model!)]
    (System/exit (run! *command-line-args*)))
  (catch clojure.lang.ExceptionInfo error
    (binding [*out* *err*]
      (println (.getMessage error)))
    (System/exit 1)))
