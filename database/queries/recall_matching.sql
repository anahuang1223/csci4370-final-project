-- ========================================
-- Recall Matching and Alerts (Member 5)
-- ========================================
-- All statements are executed with JDBC PreparedStatements; ? marks bound parameters.
-- The authenticated user's ID always comes from the session, never from the client.

-- ----------------------------------------
-- Recall check: POST /api/matches/check
-- ----------------------------------------

-- Retrieves every product the current user owns (manual and receipt-confirmed) for a recall check.
-- http://localhost:5173/alerts (Check for Recalls)
select user_product_id, product_name, brand, model_number, upc
from User_Products
where user_id = ?
order by user_product_id;

-- Finds recalls that list a product's exact UPC. UPCs are compared as strings, keeping leading zeros.
-- Optimized by idx_recall_upcs_upc on Recall_UPCs(upc): 37x faster median for a listed UPC (see perf.txt).
-- http://localhost:5173/alerts (Check for Recalls)
select distinct recall_id
from Recall_UPCs
where upc = ?
order by recall_id;

-- Retrieves candidate recalls for one product. Product names, manufacturers and UPCs are
-- aggregated per recall with GROUP_CONCAT. Which conditions are included depends on the product:
--   "recall_id in (...)"  only when the UPC lookup found recalls;
--   brand conditions      only when the product has a brand (title, description,
--                         recalled product names or manufacturers contain the brand word);
--   keyword conditions    only when there is no brand and the name has at least two keywords
--                         (every keyword must appear in the title, description or a product name);
--   model condition       only when there is no brand and the model number is specific enough
--                         (the model parts joined by %, for example ZK%100, in the title or description).
-- This template shows a product without a brand that has two name keywords and a model number;
-- a product with a brand uses the brand conditions shown in the second template instead.
-- http://localhost:5173/alerts (Check for Recalls)
select r.recall_id, r.title, r.description,
    (select group_concat(rp.product_name order by rp.recall_product_id separator ' ||| ')
     from Recall_Products rp
     where rp.recall_id = r.recall_id) as product_names,
    (select group_concat(m.manufacturer_name order by m.manufacturer_name separator ' ||| ')
     from Recall_Manufacturers rm
     join Manufacturers m on m.manufacturer_id = rm.manufacturer_id
     where rm.recall_id = r.recall_id) as manufacturer_names,
    (select group_concat(u.upc order by u.upc separator ' ||| ')
     from Recall_UPCs u
     where u.recall_id = r.recall_id) as upcs
from Recalls r
where r.recall_id in (?)
or ((r.title like ? or r.description like ?
        or exists (select 1 from Recall_Products rp
            where rp.recall_id = r.recall_id and rp.product_name like ?))
    and (r.title like ? or r.description like ?
        or exists (select 1 from Recall_Products rp
            where rp.recall_id = r.recall_id and rp.product_name like ?)))
or (r.title like ? or r.description like ?)
order by r.recall_date desc, r.recall_id desc;

-- Candidate recalls for a product with a brand (brand conditions).
-- http://localhost:5173/alerts (Check for Recalls)
select r.recall_id, r.title, r.description,
    (select group_concat(rp.product_name order by rp.recall_product_id separator ' ||| ')
     from Recall_Products rp
     where rp.recall_id = r.recall_id) as product_names,
    (select group_concat(m.manufacturer_name order by m.manufacturer_name separator ' ||| ')
     from Recall_Manufacturers rm
     join Manufacturers m on m.manufacturer_id = rm.manufacturer_id
     where rm.recall_id = r.recall_id) as manufacturer_names,
    (select group_concat(u.upc order by u.upc separator ' ||| ')
     from Recall_UPCs u
     where u.recall_id = r.recall_id) as upcs
from Recalls r
where r.recall_id in (?)
or (r.title like ? or r.description like ?
    or exists (select 1 from Recall_Products rp
        where rp.recall_id = r.recall_id and rp.product_name like ?))
or exists (select 1 from Recall_Manufacturers rm
    join Manufacturers m on m.manufacturer_id = rm.manufacturer_id
    where rm.recall_id = r.recall_id and m.manufacturer_name like ?)
order by r.recall_date desc, r.recall_id desc;

-- The next four statements run in one transaction per product.

-- Locks the owned product (the same lock used by the inventory update) and confirms it still
-- has the values that were matched, so an edited or deleted product never receives outdated matches.
-- http://localhost:5173/alerts (Check for Recalls)
select product_name, brand, model_number, upc
from User_Products
where user_product_id = ?
and user_id = ?
for update;

-- Retrieves the recalls a product is already matched with.
-- http://localhost:5173/alerts (Check for Recalls)
select recall_id
from Recall_Matches
where user_product_id = ?;

-- Deletes a match that no longer applies (stale match deletion).
-- http://localhost:5173/alerts (Check for Recalls)
delete from Recall_Matches
where user_product_id = ?
and recall_id = ?;

-- Inserts a new potential match. Status defaults to NEW and matched_at to the current time.
-- Existing matches are never re-inserted, so their status and timestamp are preserved;
-- the unique (user_product_id, recall_id) key also prevents duplicates.
-- http://localhost:5173/alerts (Check for Recalls)
insert into Recall_Matches (user_product_id, recall_id, match_reason)
values (?, ?, ?);

-- Counts all of the current user's matches, including dismissed ones.
-- http://localhost:5173/alerts (Check for Recalls summary)
select count(*) as match_count
from Recall_Matches m
join User_Products up on up.user_product_id = m.user_product_id
where up.user_id = ?;

-- ----------------------------------------
-- Alerts: GET /api/matches, GET /api/matches/{id}
-- ----------------------------------------

-- Retrieves the current user's matches by joining User_Products, Recall_Matches and Recalls,
-- with each recall's hazards and remedies, newest first.
-- Optional filters are appended: "and m.status = ?" and "and m.user_product_id = ?".
-- http://localhost:5173/alerts
select m.match_id, m.user_product_id, up.product_name, up.brand, up.model_number, up.upc,
    m.recall_id, r.title, r.recall_date, r.official_url,
    (select group_concat(h.hazard_description order by h.hazard_id separator ' ||| ')
     from Recall_Hazards h
     where h.recall_id = r.recall_id) as hazards,
    (select group_concat(rr.remedy_description order by rr.remedy_id separator ' ||| ')
     from Recall_Remedies rr
     where rr.recall_id = r.recall_id) as remedies,
    m.match_reason, m.status, m.matched_at
from Recall_Matches m
join User_Products up on up.user_product_id = m.user_product_id
join Recalls r on r.recall_id = m.recall_id
where up.user_id = ?
order by m.matched_at desc, m.match_id desc;

-- Retrieves one match, only if the current user owns its product.
-- http://localhost:5173/alerts (after a status change)
select m.match_id, m.user_product_id, up.product_name, up.brand, up.model_number, up.upc,
    m.recall_id, r.title, r.recall_date, r.official_url,
    (select group_concat(h.hazard_description order by h.hazard_id separator ' ||| ')
     from Recall_Hazards h
     where h.recall_id = r.recall_id) as hazards,
    (select group_concat(rr.remedy_description order by rr.remedy_id separator ' ||| ')
     from Recall_Remedies rr
     where rr.recall_id = r.recall_id) as remedies,
    m.match_reason, m.status, m.matched_at
from Recall_Matches m
join User_Products up on up.user_product_id = m.user_product_id
join Recalls r on r.recall_id = m.recall_id
where up.user_id = ?
and m.match_id = ?;

-- ----------------------------------------
-- Review / dismiss: PATCH /api/matches/{id}/status
-- ----------------------------------------

-- Changes a match's status with an ownership check. The allowed current statuses depend on the
-- new status: VIEWED from (NEW, VIEWED); DISMISSED from (NEW, VIEWED, DISMISSED); NEW from (NEW).
-- http://localhost:5173/alerts (Mark as reviewed, Dismiss)
update Recall_Matches m
join User_Products up on up.user_product_id = m.user_product_id
set m.status = ?
where m.match_id = ?
and up.user_id = ?
and m.status in (?, ?);

-- ----------------------------------------
-- Multiple notices: GET /api/matches/multiple-notices
-- ----------------------------------------

-- Retrieves the current user's products that match more than one distinct recall.
-- http://localhost:5173/alerts (Products with more than one recall notice)
select up.user_product_id, up.product_name, up.brand,
    count(distinct m.recall_id) as notice_count,
    sum(m.status = 'NEW') as new_count,
    max(r.recall_date) as latest_recall_date
from User_Products up
join Recall_Matches m on m.user_product_id = up.user_product_id
join Recalls r on r.recall_id = m.recall_id
where up.user_id = ?
group by up.user_product_id, up.product_name, up.brand
having count(distinct m.recall_id) > 1
order by notice_count desc, up.product_name asc;
