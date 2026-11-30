(ns psi.architecture-model-contract
  "Shared failure boundary for architecture-model verification contracts.")

(defn require-contract!
  "Requires condition or throws a diagnostic verifier contract failure."
  [condition message]
  (when-not condition
    (throw (ex-info message
                    {:psi.architecture-model-verifier/contract-failure true}))))
