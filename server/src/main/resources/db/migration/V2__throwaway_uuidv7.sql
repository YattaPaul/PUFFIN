-- Throwaway migration for the evidence of PUFFIN-11 AK-7: uuidv7() exists only from PostgreSQL 18 on.
CREATE TABLE throwaway_uuidv7 (id uuid PRIMARY KEY DEFAULT uuidv7());
