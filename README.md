# tg-dump-sanitizer

[![Tests](https://github.com)](https://github.com)

> AI Agents: see [llms.txt](./llms.txt) for concise API and CLI specifications.

Fast, zero-dependency CLI & Babashka/Clojure library to scrub PII and compress Telegram Desktop JSON exports (`result.json`) for LLMs.

## Features

- **PII Scrubbing:** Deterministic replacement of message senders (`User_1`, `User_2`...) and `@mentions` (`@mention_1`, `@mention_2`...), plus masking of emails and phone numbers.
- **Reply Context Resolution:** Resolves `reply_to_message_id` into inline parent quote snippets (`(reply to User_1: "...")`) without wasting tokens on raw message IDs.
- **Media Preservation:** Keeps relative paths to attached photos and files (`[PHOTO: photos/...]`, `[VOICE_MESSAGE: ...]`).
- **Token Compression:** Groups messages by day, drops redundant timestamps, and coalesces consecutive messages from the same sender (within 2 minutes) into a dense Markdown log (~60–70% fewer tokens than raw JSON).
- **Zero External Runtime Deps:** Uses Babashka's built-in `cheshire.core`, `clojure.test`, and `java.time`.

## CLI Usage (via `bbin`)

```bash
bbin install io.github.alexander-mart/tg-dump-sanitizer

# Compact Markdown log for LLM prompts (default)
tg-sanitize result.json > clean.md

# Sanitized JSON for ETL pipelines
tg-sanitize result.json json > clean.json

# Pipe via stdin
cat result.json | tg-sanitize > clean.md
```

### Example Output (`clean.md`)

```markdown
### 2026-01-01
[12:00] User_1: Hey @mention_1, check out this spec and call [PHONE] [PHOTO: photos/photo_1.jpg] Here is the diagram
[12:05] User_2 (reply to User_1: "Hey @mention_1, check out this spec and call [PHON..."): Got it! Send details to [EMAIL]
```

## Library Usage (`deps.edn` / `bb.edn`)

```clojure
;; Add to deps.edn or bb.edn:
{:deps {io.github.alexander-mart/tg-dump-sanitizer
        {:git/tag "v0.2.0" :git/sha "<commit-sha>"}}}
```

```clojure
(require '[tg-dump-sanitizer.core :as core]
         '[tg-dump-sanitizer.format :as fmt])

(-> parsed-tg-export
    (core/sanitize-export)
    (fmt/format-compact-log {:max-gap-mins 2}))
```

## Running Tests

```bash
bb test
```

Put local test `result.json` files inside `samples/` (ignored by Git via `.gitignore`).

## License

MIT
