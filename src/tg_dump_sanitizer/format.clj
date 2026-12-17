(ns tg-dump-sanitizer.format
  (:require [clojure.string :as str])
  (:import [java.time LocalDateTime]
           [java.time.temporal ChronoUnit]))

(defn parse-dt [iso-str]
  (LocalDateTime/parse iso-str))

(defn within-minutes? [dt1 dt2 max-mins]
  (<= (Math/abs (.between ChronoUnit/MINUTES dt1 dt2)) max-mins))

(defn coalesce-messages
  "Merges consecutive messages from the same sender if the time gap is <= max-mins
   and the new message is not a reply to a specific message."
  [messages max-mins]
  (reduce
   (fn [acc msg]
     (let [prev (peek acc)
           curr-dt (parse-dt (:date msg))]
       (if (and prev
                (nil? (:reply-to msg))
                (= (:sender prev) (:sender msg))
                (= (.toLocalDate (:dt prev)) (.toLocalDate curr-dt))
                (within-minutes? (:dt prev) curr-dt max-mins))
         ;; Append text to the previous message
         (conj (pop acc)
               (update prev :text #(str % " " (:text msg))))
         ;; Start a new message turn
         (conj acc (assoc msg :dt curr-dt)))))
   []
   messages))

(defn format-reply-ref [curr-dt {:keys [sender date snippet]}]
  (let [parent-dt (parse-dt date)
        parent-time (format "%02d:%02d" (.getHour parent-dt) (.getMinute parent-dt))
        ts-str (if (= (.toLocalDate curr-dt) (.toLocalDate parent-dt))
                 parent-time
                 (str (.toLocalDate parent-dt) " " parent-time))]
    (format " (reply to %s @ %s: \"%s\")" sender ts-str snippet)))

(defn format-line [m]
  (let [time-str (format "%02d:%02d"
                         (.getHour (:dt m))
                         (.getMinute (:dt m)))
        reply-ctx (when-let [rep (:reply-to m)]
                    (format-reply-ref (:dt m) rep))]
    (format "[%s] %s%s: %s" time-str (:sender m) (or reply-ctx "") (:text m))))

(defn format-compact-log
  "Formats sanitized messages into a token-efficient Markdown log grouped by day."
  ([messages] (format-compact-log messages {:max-gap-mins 2}))
  ([messages {:keys [max-gap-mins] :or {max-gap-mins 2}}]
   (let [coalesced (coalesce-messages messages max-mins)
         by-day (partition-by #(.toLocalDate (:dt %)) coalesced)]
     (->> by-day
          (map (fn [day-msgs]
                 (let [day-str (str (.toLocalDate (:dt (first day-msgs))))
                       lines (map format-line day-msgs)]
                   (str "### " day-str "\n" (str/join "\n" lines)))))
          (str/join "\n\n")))))
