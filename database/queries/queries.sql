-- Application SQL queries
-- Question marks represent JDBC PreparedStatement parameters.
-- URLs identify frontend pages, not API endpoints.
-- Replace :id with the selected recall ID in detail URLs.

-- ========================================
-- Authentication & Account Management
-- ========================================

-- Registers a new user account with a valid email and stores their password as BCrypt hash.
-- http://localhost:5173/register
insert into Users (email, password, username) values (?, ?, ?);

-- Retrieves user's profile by their email address for login authentication and duplication checks.
-- http://localhost:5173/login
-- http://localhost:5173/register
select user_id, email, password, username, created_at from Users where email = ?;

-- Retrieves the authenticated user's profile using the server-side session user_id for security.
-- http://localhost:5173/profile
-- http://localhost:5173/
select user_id, email, password, username, created_at from Users where user_id = ?;

-- Updates the authenticated user's email address and display username.
-- http://localhost:5173/profile
update Users set email = ?, username = ? where user_id = ?;

-- Updates the authenticated user's BCrypt password hash (only after verification of current password).
-- http://localhost:5173/profile
update Users set password = ? where user_id = ?;

-- Deletes recall matches associated with the authenticated user's owned products during account deletion process.
-- http://localhost:5173/profile
delete rm from Recall_Matches rm
inner join User_Products up on rm.user_product_id = up.user_product_id
where up.user_id = ?;

-- Deletes all owned products belonging to the authenticated user during account deletion process.
-- http://localhost:5173/profile
delete from User_Products where user_id = ?;

-- Deletes all uploaded receipts belonging to the authenticated user during account deletion process.
-- http://localhost:5173/profile
delete from Receipts where user_id = ?;

-- Deletes the authenticated user's account record to complete account deletion process.
-- http://localhost:5173/profile
delete from Users where user_id = ?;


-- ========================================
-- Product Inventory
-- ========================================

-- Retrieves all products belonging to the current user, most recent products first.
-- http://localhost:5173/inventory
select user_product_id, product_name, brand, model_number, upc, added_at
from User_Products
where user_id = ?
order by added_at desc, user_product_id desc;

-- Retrieves the current user's products matching a search term.
-- http://localhost:5173/inventory
select user_product_id, product_name, brand, model_number, upc, added_at
from User_Products
where user_id = ?
and (product_name like ? or brand like ?
or model_number like ? or upc like ?)
order by added_at desc, user_product_id desc;

-- Retrieves the current user's products of a selected brand.
-- http://localhost:5173/inventory
select user_product_id, product_name, brand, model_number, upc, added_at
from User_Products
where user_id = ?
and brand = ?
order by added_at desc, user_product_id desc;

-- Retrieves the current user's products, matching both the search term and selected brand.
-- http://localhost:5173/inventory
select user_product_id, product_name, brand, model_number, upc, added_at
from User_Products
where user_id = ?
and (product_name like ? or brand like ?
or model_number like ? or upc like ?)
and brand = ?
order by added_at desc, user_product_id desc;

-- Retrieves a specific product owned by the current user, including after creation or update.
-- http://localhost:5173/inventory
select user_product_id, product_name, brand, model_number, upc, added_at
from User_Products
where user_product_id = ?
and user_id = ?;

-- Inserts a manually added product into the current user's inventory.
-- http://localhost:5173/inventory
insert into User_Products (user_id, product_name, brand, model_number, upc)
values (?, ?, ?, ?, ?);

-- Retrieves and locks an owned product for an update.
-- http://localhost:5173/inventory
select user_product_id, product_name, brand, model_number, upc, added_at
from User_Products
where user_product_id = ?
and user_id = ?
for update;

-- Updates the editable attributes of a product.
-- http://localhost:5173/inventory
update User_Products
set product_name = ?, brand = ?, model_number = ?, upc = ?
where user_product_id = ?
and user_id = ?;

-- Deletes outdated recall matches when product attributes change, within the same update transaction.
-- http://localhost:5173/inventory
delete from Recall_Matches where user_product_id = ?;

-- Deletes a product belonging to the current user.
-- http://localhost:5173/inventory
delete from User_Products
where user_product_id = ?
and user_id = ?;



-- ========================================
-- Inventory Analytics
-- ========================================

-- Retrieves the total number of products belonging to the current user.
-- http://localhost:5173/analytics
select count(*) as total_products
from User_Products
where user_id = ?;

-- Counts the current user's products that have at least one recall match.
-- http://localhost:5173/analytics
select count(distinct up.user_product_id) as matched_products
from User_Products up
join Recall_Matches rm on up.user_product_id = rm.user_product_id
where up.user_id = ?;

-- Counts all recall matches associated with the current user's products.
-- http://localhost:5173/analytics
select count(*) as total_matches
from User_Products up
join Recall_Matches rm on up.user_product_id = rm.user_product_id
where up.user_id = ?;

-- Counts recall matches with the "NEW" status associated with the current user's products.
-- http://localhost:5173/analytics
select count(*) as new_alerts
from User_Products up
join Recall_Matches rm on up.user_product_id = rm.user_product_id
where up.user_id = ?
and rm.status = 'NEW';

-- Counts the current user's products (grouped by brand), ordered by count and brand name.
-- http://localhost:5173/analytics
select brand, count(*) as product_count
from User_Products
where user_id = ?
group by brand
order by product_count desc, brand asc;


-- ========================================
-- Recall Data & Search
-- ========================================

-- Source: RecallRepository.java (JDBC PreparedStatement).
-- Question marks denote JDBC bind parameters, not standalone mysql syntax.
-- Browse or search the shared recall catalog, one row per recall.
-- This template shows all optional predicates. The repository omits each
-- entire AND block when its corresponding filter is absent; with no filters
-- only WHERE 1 = 1 and ORDER BY remain. Bind parameters in appended order.
-- q: same escaped contains pattern in first four placeholders; manufacturer:
-- escaped contains pattern; productType: trimmed exact value; dates: SQL DATE.
-- http://localhost:5173/recalls
select r.recall_id, r.recall_number, r.recall_date, r.title
from Recalls r
where 1 = 1
  and (r.title like ? escape '!'
       or r.description like ? escape '!'
       or exists (
           select 1 from Recall_Products p
           where p.recall_id = r.recall_id
             and p.product_name like ? escape '!'
       )
       or exists (
           select 1 from Recall_Manufacturers rm
           join Manufacturers m on m.manufacturer_id = rm.manufacturer_id
           where rm.recall_id = r.recall_id
             and m.manufacturer_name like ? escape '!'
       ))
  and exists (
      select 1 from Recall_Manufacturers rm
      join Manufacturers m on m.manufacturer_id = rm.manufacturer_id
      where rm.recall_id = r.recall_id
        and m.manufacturer_name like ? escape '!'
  )
  and exists (
      select 1 from Recall_Products p
      where p.recall_id = r.recall_id and p.product_type = ?
  )
  and r.recall_date >= ?
  and r.recall_date <= ?
order by r.recall_date desc, r.recall_id desc;

-- Retrieve the selected recall's summary and full notice metadata.
-- All six detail statements bind the same positive CPSC recall_id as an int.
-- If the parent is absent, no child queries run (HTTP 404).
-- http://localhost:5173/recalls/:id
select recall_id, recall_number, recall_date, title,
       description, official_url, consumer_contact
from Recalls where recall_id = ?;

-- Retrieve products associated with the selected recall.
-- http://localhost:5173/recalls/:id
select recall_product_id, product_name, description,
       product_type, category_id, number_of_units
from Recall_Products where recall_id = ?
order by recall_product_id;

-- Join the recall-manufacturer association to manufacturer names.
-- http://localhost:5173/recalls/:id
select m.manufacturer_id, m.manufacturer_name
from Recall_Manufacturers rm
join Manufacturers m on m.manufacturer_id = rm.manufacturer_id
where rm.recall_id = ?
order by m.manufacturer_name, m.manufacturer_id;

-- Retrieve hazard descriptions for the selected recall.
-- http://localhost:5173/recalls/:id
select hazard_id, hazard_description
from Recall_Hazards where recall_id = ? order by hazard_id;

-- Retrieve remedy descriptions for the selected recall.
-- http://localhost:5173/recalls/:id
select remedy_id, remedy_description
from Recall_Remedies where recall_id = ? order by remedy_id;

-- Retrieve exact UPC strings, preserving leading zeros.
-- http://localhost:5173/recalls/:id
select upc from Recall_UPCs where recall_id = ? order by upc;

-- Detail queries reuse one connection; collections are retrieved separately
-- to prevent multiplication of child rows. No catalog writes occur via UI.
-- Offline CPSC seed INSERTs are documented in database/seeds/data.sql and
-- datasource.txt, not represented as interactive UI modifications.


-- ========================================
-- AI Receipt Scanner & Receipt History
-- ========================================

-- Create a receipt with the default PENDING status.
-- http://localhost:5173/receipts/scan
insert into Receipts (user_id, file_name)
values (?, ?);

-- Update a pending receipt to PROCESSED or FAILED.
-- http://localhost:5173/receipts/scan
update Receipts
set status = ?
where receipt_id = ?
and user_id = ?
and status = 'PENDING';

-- Retrieve the authenticated user's receipt history.
-- http://localhost:5173/receipts
select receipt_id, file_name, status, uploaded_at
from Receipts
where user_id = ?
order by uploaded_at desc, receipt_id desc;

-- Filter the authenticated user's receipt history by status.
-- http://localhost:5173/receipts
select receipt_id, file_name, status, uploaded_at
from Receipts
where user_id = ?
and status = ?
order by uploaded_at desc, receipt_id desc;

-- Retrieve an owned receipt and its processing status.
-- http://localhost:5173/receipts/scan
-- http://localhost:5173/receipts
select receipt_id, file_name, status, uploaded_at
from Receipts
where receipt_id = ?
and user_id = ?;

-- Lock an owned receipt during confirmation to prevent duplicate approval.
-- http://localhost:5173/receipts/scan
select receipt_id, file_name, status, uploaded_at
from Receipts
where receipt_id = ?
and user_id = ?
for update;

-- Save a confirmed product to the user's inventory with its receipt association.
-- http://localhost:5173/receipts/scan
insert into User_Products
    (user_id, product_name, brand, model_number, upc, receipt_id)
values (?, ?, ?, ?, ?, ?);

-- Mark a processed receipt as APPROVED after saving its products.
-- http://localhost:5173/receipts/scan
update Receipts
set status = 'APPROVED'
where receipt_id = ?
and user_id = ?
and status = 'PROCESSED';

-- Retrieve products associated with an owned receipt using a join.
-- http://localhost:5173/receipts/scan
-- http://localhost:5173/receipts
select p.user_product_id, p.product_name,
       p.brand, p.model_number, p.upc, p.added_at
from User_Products p
join Receipts r on p.receipt_id = r.receipt_id
where r.receipt_id = ?
and r.user_id = ?
and p.user_id = r.user_id
order by p.user_product_id;


-- ========================================
-- Recall Matching & Alerts
-- ========================================
-- All statements are executed with JDBC PreparedStatements; ? marks bound parameters.

-- ----------------------------------------
-- Recall check: POST /api/matches/check
-- ----------------------------------------

-- Retrieves every product the current user owns (manual and receipt-confirmed) for a recall check.
-- UI action: Check for Recalls.
-- http://localhost:5173/alerts
select user_product_id, product_name, brand, model_number, upc
from User_Products
where user_id = ?
order by user_product_id;

-- Finds recalls that list a product's exact UPC. UPCs are compared as strings, keeping leading zeros.
-- UI action: Check for Recalls.
-- http://localhost:5173/alerts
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
-- UI action: Check for Recalls.
-- http://localhost:5173/alerts
select product_name, brand, model_number, upc
from User_Products
where user_product_id = ?
and user_id = ?
for update;

-- Retrieves the recalls a product is already matched with.
-- UI action: Check for Recalls.
-- http://localhost:5173/alerts
select recall_id
from Recall_Matches
where user_product_id = ?;

-- Deletes a match that no longer applies (stale match deletion).
-- UI action: Check for Recalls.
-- http://localhost:5173/alerts
delete from Recall_Matches
where user_product_id = ?
and recall_id = ?;

-- Inserts a new potential match. Status defaults to NEW and matched_at to the current time.
-- Existing matches are never re-inserted, so their status and timestamp are preserved;
-- UI action: Check for Recalls.
-- http://localhost:5173/alerts
insert into Recall_Matches (user_product_id, recall_id, match_reason)
values (?, ?, ?);

-- Counts all of the current user's matches, including dismissed ones.
-- UI context: Check for Recalls summary.
-- http://localhost:5173/alerts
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
-- UI context: After a status change.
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
and m.match_id = ?;

-- ----------------------------------------
-- Review / dismiss: PATCH /api/matches/{id}/status
-- ----------------------------------------

-- Changes a match's status with an ownership check. The allowed current statuses depend on the
-- new status: VIEWED from (NEW, VIEWED); DISMISSED from (NEW, VIEWED, DISMISSED); NEW from (NEW).
-- UI actions: Mark as reviewed, Dismiss.
-- http://localhost:5173/alerts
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
-- UI section: Products with more than one recall notice.
-- http://localhost:5173/alerts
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