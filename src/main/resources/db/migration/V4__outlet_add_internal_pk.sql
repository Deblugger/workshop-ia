-- Add a new internal PK column to outlet, keep outlet_id as external identifier

-- 1. Add the new id column
ALTER TABLE outlet ADD COLUMN id UUID DEFAULT gen_random_uuid();
UPDATE outlet SET id = gen_random_uuid() WHERE id IS NULL;
ALTER TABLE outlet ALTER COLUMN id SET NOT NULL;

-- 2. Add a new column in referencing tables to point to the new PK
ALTER TABLE app_user ADD COLUMN outlet_ref UUID;
ALTER TABLE job ADD COLUMN outlet_ref UUID;
ALTER TABLE job_activity ADD COLUMN outlet_ref UUID;

-- 3. Populate new ref columns from existing outlet_id FKs
UPDATE app_user au SET outlet_ref = (SELECT o.id FROM outlet o WHERE o.outlet_id = au.outlet_id);
UPDATE job j SET outlet_ref = (SELECT o.id FROM outlet o WHERE o.outlet_id = j.outlet_id);

-- 4. Drop existing FK constraints
ALTER TABLE app_user DROP CONSTRAINT IF EXISTS app_user_outlet_id_fkey;
ALTER TABLE job DROP CONSTRAINT IF EXISTS job_outlet_id_fkey;

-- 5. Drop old FK columns from referencing tables
ALTER TABLE app_user DROP COLUMN outlet_id;
ALTER TABLE job DROP COLUMN outlet_id;

-- 6. Rename new ref columns to outlet_id
ALTER TABLE app_user RENAME COLUMN outlet_ref TO outlet_id;
ALTER TABLE job RENAME COLUMN outlet_ref TO outlet_id;

-- 7. Swap PK on outlet table
ALTER TABLE outlet DROP CONSTRAINT outlet_pkey;
ALTER TABLE outlet ADD PRIMARY KEY (id);
ALTER TABLE outlet ADD CONSTRAINT outlet_outlet_id_unique UNIQUE (outlet_id);

-- 8. Add new FK constraints referencing the new PK
ALTER TABLE app_user ADD CONSTRAINT app_user_outlet_id_fkey FOREIGN KEY (outlet_id) REFERENCES outlet (id);
ALTER TABLE job ADD CONSTRAINT job_outlet_id_fkey FOREIGN KEY (outlet_id) REFERENCES outlet (id);
