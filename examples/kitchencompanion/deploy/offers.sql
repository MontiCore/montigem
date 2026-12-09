-- Adds offers (products) to Kitchen Companion. See ../DEPLOY.md.
--
-- 1. Adjust the rows below if needed (on the VM: nano ~/kitchencompanion/offers.sql).
-- 2. Run it:  bash ~/kitchencompanion/run-sql.sh offers.sql
--
-- Columns:
--   name         : shown in the app; must be unique
--   price        : in euros, e.g. 0.25
--   in_stock     : true | false   (offers not in stock are hidden from the tally sheets)
--   product_type : DRINK | SNACK
--   img_source   : image shown for the offer. Images bundled with the frontend:
--                  assets/images/Kaffeebohnen.png, Water.png, Cola.png, Mate.png, Erdnuesse.png,
--                  Muesli_Fruchtriegel.png, InstantNudeln.png (all under assets/images/).
--                  A new image must be added to frontend/config/src/assets/images/ and deployed
--                  with a new frontend image, or be a full https:// URL.
--
-- Safe to run more than once: offers whose name already exists are skipped.
-- Existing users get their tally rows for new in-stock offers (one "tallies" and one "prevTallies"
-- entry, count 0), so the offers show up on their tally sheets right away.
-- IDs come from MontiGem's counter 'gemid' in __internal_key_value__, which is moved forward afterwards.
-- To change an existing offer's price or stock, use the admin page in the app instead.

BEGIN;

CREATE TEMP TABLE new_offers (name, price, in_stock, product_type, img_source) AS VALUES
-- name                    price  in_stock  type     image
  ('Kaffee',               0.25,  true,     'DRINK', 'assets/images/Kaffeebohnen.png'),
  ('Wasser',               0.50,  true,     'DRINK', 'assets/images/Water.png'),
  ('Cola/ Zero',           1.25,  true,     'DRINK', 'assets/images/Cola.png'),
  ('Mate',                 1.15,  true,     'DRINK', 'assets/images/Mate.png'),
  ('Erdnüsse',             1.00,  true,     'SNACK', 'assets/images/Erdnuesse.png'),
  ('Müsli-/ Fruchtriegel', 0.25,  true,     'SNACK', 'assets/images/Muesli_Fruchtriegel.png'),
  ('Instant Nudeln',       0.50,  true,     'SNACK', 'assets/images/InstantNudeln.png'),
  ('Knusperriegel',        0.40,  true,     'SNACK', 'assets/images/Knusperriegel.png'),
  ('Studentenfutter',      2.30,  true,     'SNACK', 'assets/images/Studentenfutter.png'),
  ('Reiswaffeln',          0.50,  true,     'SNACK', 'assets/images/Reiswaffeln.png')
;

-- Checks: valid types, non-negative prices, no duplicate names within the list
DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM new_offers WHERE product_type NOT IN ('DRINK', 'SNACK')) THEN
    RAISE EXCEPTION 'Invalid product_type: %', (SELECT string_agg(DISTINCT product_type, ', ') FROM new_offers
                                                 WHERE product_type NOT IN ('DRINK', 'SNACK'));
END IF;
  IF EXISTS (SELECT 1 FROM new_offers WHERE price < 0) THEN
    RAISE EXCEPTION 'Negative price for: %', (SELECT string_agg(name, ', ') FROM new_offers WHERE price < 0);
END IF;
  IF EXISTS (SELECT name FROM new_offers GROUP BY name HAVING count(*) > 1) THEN
    RAISE EXCEPTION 'Name used twice in the list: %', (SELECT string_agg(name, ', ') FROM
                     (SELECT name FROM new_offers GROUP BY name HAVING count(*) > 1) d);
END IF;
END $$;

-- IDs are handed out from the current value of the gemid counter
CREATE TEMP SEQUENCE seed_ids;
SELECT setval('seed_ids', (SELECT value_bigint FROM __internal_key_value__ WHERE k = 'gemid'), false);

CREATE TEMP TABLE inserted AS
WITH ins AS (
  INSERT INTO "offer" (id, "img_source", "name", "price", "in_stock", "product_type")
  SELECT nextval('seed_ids'), n.img_source, n.name, n.price, n.in_stock, n.product_type
  FROM new_offers n
  WHERE NOT EXISTS (SELECT 1 FROM "offer" o WHERE o."name" = n.name)
  RETURNING id, "in_stock"
) SELECT * FROM ins;

-- Tallies for existing users: one "tallies" and one "prevTallies" entry per new in-stock offer
CREATE TEMP TABLE new_tallies AS
SELECT nextval('seed_ids') AS tally_id, user_id, offer_id, kind
FROM (
         SELECT u.id AS user_id, i.id AS offer_id, k.kind
         FROM "user" u
                  CROSS JOIN inserted i
                  CROSS JOIN (VALUES ('tallies'), ('prevTallies')) AS k(kind)
         WHERE i.in_stock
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
SELECT (SELECT count(*) FROM inserted) AS offers_added,
       (SELECT count(*) FROM new_offers) - (SELECT count(*) FROM inserted) AS skipped_already_existing,
       (SELECT count(*) FROM "offer") AS offers_total,
       (SELECT count(*) FROM new_tallies) AS tallies_added;

COMMIT;
