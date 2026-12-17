(ns tg-dump-sanitizer.core-test
  (:require [clojure.test :refer [deftest is testing]]
            [clojure.string :as str]
            [cheshire.core :as json]
            [tg-dump-sanitizer.core :as core]
            [tg-dump-sanitizer.format :as fmt]))

(def sample-data
  (json/parse-string (slurp "test/fixtures/sample_export.json") true))

(deftest sanitize-export-test
  (let [res (core/sanitize-export sample-data)]
    (testing "Filters out service messages"
      (is (= 6 (count res))))

    (testing "Deterministically anonymizes senders and mentions"
      (is (= "User_1" (:sender (nth res 0))))
      (is (= "User_2" (:sender (nth res 2))))
      (is (str/includes? (:text (nth res 0)) "@mention_1"))
      (is (str/includes? (:text (nth res 2)) "@mention_1")))

    (testing "Masks phone numbers and emails"
      (is (str/includes? (:text (nth res 0)) "[PHONE]"))
      (is (str/includes? (:text (nth res 2)) "[EMAIL]"))
      (is (not (str/includes? (:text (nth res 2)) "bob@example.com"))))

    (testing "Preserves attached photos and media files"
      (is (= "[PHOTO: photos/photo_1@01-01-2026_12-01-00.jpg] Here is the diagram"
             (:text (nth res 1))))
      (is (= "[VOICE_MESSAGE: voice_messages/audio_1.ogg]"
             (:text (nth res 3)))))

    (testing "Resolves valid reply_to_message_id with parent timestamp and ignores missing parents"
      (is (= {:sender "User_1"
              :date "2026-01-01T12:00:00"
              :snippet "Hey @mention_1, check out this spec and call [PHON..."}
             (:reply-to (nth res 2))))
      (is (nil? (:reply-to (nth res 4)))))))

(deftest format-compact-log-test
  (let [cleaned (core/sanitize-export sample-data)
        md (fmt/format-compact-log cleaned {:max-gap-mins 2})]
    (testing "Groups messages by day headers"
      (is (str/includes? md "### 2026-01-01"))
      (is (str/includes? md "### 2026-01-02")))

    (testing "Coalesces consecutive messages within 2 minutes"
      (is (str/includes? md "[12:00] User_1: Hey @mention_1, check out this spec and call [PHONE] [PHOTO: photos/photo_1@01-01-2026_12-01-00.jpg] Here is the diagram")))

    (testing "Formats same-day reply with @ HH:MM"
      (is (str/includes? md "[12:05] User_2 (reply to User_1 @ 12:00: \"Hey @mention_1, check out this spec and call [PHON...\"): Got it! Send details to [EMAIL] or ping @mention_1")))

    (testing "Formats cross-day reply with @ YYYY-MM-DD HH:MM"
      (is (str/includes? md "[10:00] User_2 (reply to User_1 @ 2026-01-01 12:00: \"Hey @mention_1, check out this spec and call [PHON...\"): Following up on yesterday's spec.")))))
