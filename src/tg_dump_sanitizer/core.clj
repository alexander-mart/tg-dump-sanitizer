(ns tg-dump-sanitizer.core
  (:require [clojure.string :as str]))

(defn flatten-text
  "Normalizes Telegram :text field (string or vector of formatting entities) into a plain string."
  [text]
  (cond
    (string? text) text
    (sequential? text) (apply str (map #(if (string? %) % (:text %)) text))
    :else ""))

(defn extract-media
  "Extracts relative paths to attached photos and files from a message map."
  [msg]
  (let [photo (when-let [p (:photo msg)] (str "[PHOTO: " p "]"))
        file  (when-let [f (:file msg)]
                (let [mtype (or (:media_type msg) "FILE")]
                  (str "[" (str/upper-case mtype) ": " f "]")))]
    (->> [photo file]
         (remove nil?)
         (str/join " "))))

(defn build-user-map
  "Collects unique message senders and maps them to sequential aliases (User_1, User_2...)."
  [messages]
  (->> messages
       (map :from)
       (remove nil?)
       distinct
       (map-indexed (fn [idx name] [name (str "User_" (inc idx))]))
       (into {})))

(def mention-regex #"(?<![a-zA-Z0-9._%+-])@[a-zA-Z0-9_]{4,}")

(defn build-mention-map
  "Finds all unique @usernames across message texts and maps them to @mention_1, @mention_2..."
  [messages]
  (->> messages
       (map #(flatten-text (:text %)))
       (mapcat #(re-seq mention-regex %))
       distinct
       (map-indexed (fn [idx handle] [handle (str "@mention_" (inc idx))]))
       (into {})))

(defn scrub-pii
  "Masks email addresses, phone numbers, and @usernames in the given string."
  [s mention-map]
  (-> s
      (str/replace #"[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}" "[EMAIL]")
      (str/replace #"\+?\d[\d\-\(\) ]{8,}\d" "[PHONE]")
      (str/replace mention-regex #(get mention-map % "@mention"))))

(defn make-snippet
  "Truncates text to max-len characters for compact reply context."
  [s max-len]
  (let [clean (str/replace s #"\s+" " ")]
    (if (> (count clean) max-len)
      (str (subs clean 0 max-len) "...")
      clean)))

(defn sanitize-export
  "Main pure function: takes a parsed Telegram JSON export map and returns a vector of sanitized messages
   with resolved :reply-to context snippets and parent timestamps."
  [data]
  (let [messages (:messages data)
        users (build-user-map messages)
        mentions (build-mention-map messages)
        base-msgs (->> messages
                       (filter #(= "message" (:type %)))
                       (map (fn [msg]
                              (let [media (extract-media msg)
                                    clean-txt (scrub-pii (flatten-text (:text msg)) mentions)
                                    full-text (->> [media clean-txt]
                                                   (remove str/blank?)
                                                   (str/join " "))]
                                {:id (:id msg)
                                 :date (:date msg)
                                 :sender (get users (:from msg) "Unknown")
                                 :reply-to-id (:reply_to_message_id msg)
                                 :text full-text})))
                       (remove #(str/blank? (:text %)))
                       vec)
        msg-index (into {} (map (juxt :id identity) base-msgs))]
    (mapv (fn [msg]
            (let [parent (when-let [rid (:reply-to-id msg)] (get msg-index rid))
                  base (dissoc msg :id :reply-to-id)]
              (if parent
                (assoc base :reply-to {:sender (:sender parent)
                                       :date (:date parent)
                                       :snippet (make-snippet (:text parent) 50)})
                base)))
          base-msgs)))
