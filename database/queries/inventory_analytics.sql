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
