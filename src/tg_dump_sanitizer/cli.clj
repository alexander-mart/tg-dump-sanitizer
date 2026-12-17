(ns tg-dump-sanitizer.cli
  (:require [cheshire.core :as json]
            [tg-dump-sanitizer.core :as core]
            [tg-dump-sanitizer.format :as fmt]))

(defn -main [& args]
  (let [[input-path out-format] args
        input-source (if (or (nil? input-path) (= "-" input-path)) *in* input-path)
        data (json/parse-string (slurp input-source) true)
        cleaned (core/sanitize-export data)]
    (if (= "json" out-format)
      (println (json/generate-string cleaned {:pretty true}))
      (println (fmt/format-compact-log cleaned)))))
