DELETE FROM "cards" WHERE "exercise_id" IN (SELECT "id" FROM "exercises" WHERE "author_id" IS NOT NULL);
DELETE FROM "exercises" WHERE "author_id" IS NOT NULL;
ALTER TABLE "exercises" DROP COLUMN "author_id";
