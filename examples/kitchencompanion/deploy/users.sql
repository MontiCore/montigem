-- Adds users to Kitchen Companion. Contains real names and emails: DO NOT COMMIT OR PUSH. See ../DEPLOY.md.
--
-- 1. Replace the example rows below with the real users (on the VM: nano ~/kitchencompanion/users.sql).
--    The script refuses to run while example rows (emails @example.com) are still in it.
--    Don't commit real names and emails to the repository.
-- 2. Run it:  bash ~/kitchencompanion/run-sql.sh users.sql
--
-- Columns:
--   name, last_name : first and last name
--   nickname        : short name shown in the app; must be unique
--   balance         : starting balance in euros, normally 0.0
--   email           : must be unique
--   role            : USER | VIP | HIWI | EXTRA | ADMIN  (decides in which list the user appears)
--
-- Safe to run more than once: users whose nickname or email already exists are skipped.
-- New users get their tally rows for every existing in-stock offer (one "tallies" and one "prevTallies"
-- entry, count 0), so their tally sheets are complete right away. Offers added later get theirs from offers.sql.
-- IDs come from MontiGem's counter 'gemid' in __internal_key_value__, which is moved forward afterwards.

BEGIN;

CREATE TEMP TABLE new_users (name, last_name, nickname, balance, email, role) AS VALUES
-- name, last_name, nickname, balance, email, role   (generated from 'Namensliste Getränke.xlsx')
  ('Max'  , 'Mustermann'        , 'MMu'       , 0.0, 'mustermann@se-rwth.de'       , 'VIP')
-- add more
;

-- Checks: no example rows left, valid roles, no duplicates within the list
DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM new_users WHERE email LIKE '%@example.com') THEN
    RAISE EXCEPTION 'users.sql still contains example rows (@example.com). Replace them with the real users.';
  END IF;
  IF EXISTS (SELECT 1 FROM new_users WHERE role NOT IN ('USER', 'VIP', 'HIWI', 'EXTRA', 'ADMIN')) THEN
    RAISE EXCEPTION 'Invalid role: %', (SELECT string_agg(DISTINCT role, ', ') FROM new_users
                                         WHERE role NOT IN ('USER', 'VIP', 'HIWI', 'EXTRA', 'ADMIN'));
  END IF;
  IF EXISTS (SELECT nickname FROM new_users GROUP BY nickname HAVING count(*) > 1) THEN
    RAISE EXCEPTION 'Nickname used twice in the list: %', (SELECT string_agg(nickname, ', ') FROM
                     (SELECT nickname FROM new_users GROUP BY nickname HAVING count(*) > 1) d);
  END IF;
  IF EXISTS (SELECT email FROM new_users GROUP BY email HAVING count(*) > 1) THEN
    RAISE EXCEPTION 'Email used twice in the list: %', (SELECT string_agg(email, ', ') FROM
                     (SELECT email FROM new_users GROUP BY email HAVING count(*) > 1) d);
  END IF;
END $$;

-- IDs are handed out from the current value of the gemid counter
CREATE TEMP SEQUENCE seed_ids;
SELECT setval('seed_ids', (SELECT value_bigint FROM __internal_key_value__ WHERE k = 'gemid'), false);

CREATE TEMP TABLE inserted AS
WITH ins AS (
  INSERT INTO "user" (id, "name", "last_name", "nickname", "balance", "email", "role")
  SELECT nextval('seed_ids'), n.name, n.last_name, n.nickname, n.balance, n.email, n.role
  FROM new_users n
  WHERE NOT EXISTS (SELECT 1 FROM "user" u WHERE u."nickname" = n.nickname OR u."email" = n.email)
  RETURNING id, "nickname"
) SELECT * FROM ins;

-- Tallies for the new users: one "tallies" and one "prevTallies" entry per existing in-stock offer
CREATE TEMP TABLE new_tallies AS
SELECT nextval('seed_ids') AS tally_id, user_id, offer_id, kind
FROM (
  SELECT i.id AS user_id, o.id AS offer_id, k.kind
  FROM inserted i
  CROSS JOIN "offer" o
  CROSS JOIN (VALUES ('tallies'), ('prevTallies')) AS k(kind)
  WHERE o."in_stock"
) AS missing
ORDER BY user_id, kind, offer_id;

INSERT INTO "tally" (id, "count")
SELECT tally_id, 0 FROM new_tallies;

INSERT INTO assoc_tally_offer_tally_offer_offer (offer_tally_id, offer_id)
SELECT tally_id, offer_id FROM new_tallies;

INSERT INTO assoc_user_tallies_user_tallies_tally (tallies_user_id, tallies_id)
SELECT user_id, tally_id FROM new_tallies WHERE kind = 'tallies';

INSERT INTO assoc_user_prev_tallies_user_prev_tallies_tally (prev_tallies_user_id, prev_tallies_id)
SELECT user_id, tally_id FROM new_tallies WHERE kind = 'prevTallies';

-- Move the gemid counter past every ID used above
UPDATE __internal_key_value__
SET value_bigint = GREATEST(value_bigint, (SELECT last_value + 1 FROM seed_ids))
WHERE k = 'gemid';

-- Summary
SELECT (SELECT count(*) FROM inserted) AS users_added,
       (SELECT count(*) FROM new_users) - (SELECT count(*) FROM inserted) AS skipped_already_existing,
       (SELECT count(*) FROM "user") AS users_total,
       (SELECT count(*) FROM new_tallies) AS tallies_added;

COMMIT;
