CREATE UNIQUE INDEX "idx_words_word" ON "words" ("word");

INSERT OR IGNORE INTO "words" ("word", "is_false_friend")
SELECT json_extract("data", '$.word'), MAX("gen_id" <> 4)
FROM "exercises"
WHERE "type" IN (101, 102)
GROUP BY json_extract("data", '$.word');

INSERT OR IGNORE INTO "words" ("word", "is_false_friend")
SELECT DISTINCT "item"."value", 1
FROM "exercises", json_each("exercises"."data", '$.left') AS "item"
WHERE "exercises"."type" = 103;

INSERT OR IGNORE INTO "word_exercises" ("word_id", "exercise_id")
SELECT "words"."id", "exercises"."id"
FROM "exercises"
JOIN "words" ON "words"."word" = json_extract("exercises"."data", '$.word')
WHERE "exercises"."type" IN (101, 102);

INSERT OR IGNORE INTO "word_exercises" ("word_id", "exercise_id")
SELECT "words"."id", "exercises"."id"
FROM "exercises", json_each("exercises"."data", '$.left') AS "item"
JOIN "words" ON "words"."word" = "item"."value"
WHERE "exercises"."type" = 103;
