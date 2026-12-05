-- Ana: AI Receipt Scanner and Receipt History

-- Purpose: Create a receipt with the default PENDING status.
-- UI path: /receipts/scan
insert into Receipts (user_id, file_name)
values (?, ?);

-- Purpose: Update a pending receipt to PROCESSED or FAILED.
-- UI path: /receipts/scan
update Receipts
set status = ?
where receipt_id = ?
and user_id = ?
and status = 'PENDING';

-- Purpose: Retrieve the authenticated user's receipt history.
-- UI path: /receipts
select receipt_id, file_name, status, uploaded_at
from Receipts
where user_id = ?
order by uploaded_at desc, receipt_id desc;

-- Purpose: Filter the authenticated user's receipt history by status.
-- UI path: /receipts
select receipt_id, file_name, status, uploaded_at
from Receipts
where user_id = ?
and status = ?
order by uploaded_at desc, receipt_id desc;

-- Purpose: Retrieve an owned receipt and its processing status.
-- UI paths: /receipts/scan, /receipts
select receipt_id, file_name, status, uploaded_at
from Receipts
where receipt_id = ?
and user_id = ?;

-- Purpose: Lock an owned receipt during confirmation to prevent duplicate approval.
-- UI path: /receipts/scan
select receipt_id, file_name, status, uploaded_at
from Receipts
where receipt_id = ?
and user_id = ?
for update;

-- Purpose: Save a confirmed product to the user's inventory with its receipt association.
-- UI path: /receipts/scan
insert into User_Products
    (user_id, product_name, brand, model_number, upc, receipt_id)
values (?, ?, ?, ?, ?, ?);

-- Purpose: Mark a processed receipt as APPROVED after saving its products.
-- UI path: /receipts/scan
update Receipts
set status = 'APPROVED'
where receipt_id = ?
and user_id = ?
and status = 'PROCESSED';

-- Purpose: Retrieve products associated with an owned receipt using a join.
-- UI paths: /receipts/scan, /receipts
select p.user_product_id, p.product_name,
       p.brand, p.model_number, p.upc, p.added_at
from User_Products p
join Receipts r on p.receipt_id = r.receipt_id
where r.receipt_id = ?
and r.user_id = ?
and p.user_id = r.user_id
order by p.user_product_id;