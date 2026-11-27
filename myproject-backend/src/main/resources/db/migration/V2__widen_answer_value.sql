-- answer_value was VARCHAR(255): a long TEXT answer, or the comma-separated option ids of a
-- MULTIPLE_CHOICE question with many options, could overflow it and fail the INSERT at the DB
-- level. Widen to TEXT so legitimate answers fit; the application caps free-text length.
ALTER TABLE answers MODIFY answer_value TEXT NOT NULL;