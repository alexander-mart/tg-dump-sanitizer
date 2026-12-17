# tg-dump-sanitizer

Fast CLI & Babashka/Clojure library to scrub PII and compress Telegram JSON exports (`result.json`) for LLMs.

## CLI Usage (via bbin)

```bash
bbin install io.github.YOUR_USER/tg-dump-sanitizer
tg-sanitize result.json > clean.json
# or via stdin
cat result.json | tg-sanitize > clean.json
```

## Library Usage (`deps.edn` / `bb.edn`)

```clojure
(require '[tg-dump-sanitizer.core :as tg])
(tg/sanitize-export parsed-json-map)
```
