
# Relational Schema

**Users (user_id, email, password, username, created_at)**

* pk: user_id
* not null: email, password, username, created_at
* unique: email

**User_Products (user_product_id, user_id, product_name, brand, model_number, upc, added_at, receipt_id)**

* pk: user_product_id
* fk: (user_id) referencing Users(user_id)
* fk: (receipt_id) referencing Receipts(receipt_id)
* not null: user_id, product_name, added_at
* on delete cascade: user_id
* on delete set null: receipt_id

**Receipts (receipt_id, user_id, file_name, status, uploaded_at)**

* pk: receipt_id
* fk: (user_id) referencing Users(user_id)
* not null: user_id, file_name, status, uploaded_at

**Recalls (recall_id, recall_number, recall_date, title, description, official_url, consumer_contact)**

* pk: recall_id
* not null: title

**Recall_Products (recall_product_id, recall_id, product_name, description, product_type, category_id, number_of_units)**

* pk: recall_product_id
* fk: (recall_id) referencing Recalls(recall_id)
* not null: recall_id

**Manufacturers (manufacturer_id, manufacturer_name)**

* pk: manufacturer_id
* not null: manufacturer_name
* unique: manufacturer_name

**Recall_Manufacturers (recall_id, manufacturer_id)**

* pk: (recall_id, manufacturer_id)
* fk: (recall_id) referencing Recalls(recall_id)
* fk: (manufacturer_id) referencing Manufacturers(manufacturer_id)

**Recall_Hazards (hazard_id, recall_id, hazard_description)**

* pk: hazard_id
* fk: (recall_id) referencing Recalls(recall_id)
* not null: recall_id, hazard_description

**Recall_Remedies (remedy_id, recall_id, remedy_description)**

* pk: remedy_id
* fk: (recall_id) referencing Recalls(recall_id)
* not null: recall_id, remedy_description

**Recall_UPCs (recall_id, upc)**

* pk: (recall_id, upc)
* fk: (recall_id) referencing Recalls(recall_id)

**Recall_Matches (match_id, user_product_id, recall_id, match_reason, status, matched_at)**

* pk: match_id
* fk: (user_product_id) referencing User_Products(user_product_id)
* fk: (recall_id) referencing Recalls(recall_id)
* not null: user_product_id, recall_id, match_reason, status, matched_at
* unique: (user_product_id, recall_id)

# Functional dependencies

Notes by us:

* Changed “product_name” in User_Products and Recall_Products tables to “user_product_name” and “recall_product_name” respectively to distinguish them from each other.

* Changed “status” in Receipts and Recall_Matches to “receipt_status” and “match_status” respectively to distinguish them from each other.

* Changed “description” in Recalls and Recall_Products to recall_description and recall_product_description respectively to distinguish them from each other.

* Changed “upc” in User_Products and Recall_UPCs to “user_product_upc” and recall_upc respectively to distinguish them from each other.

The FDs:

user_id → email, password, username, created_at

email → user_id, password, username, created_at

user_product_id → user_id, user_product_name, brand, model_number, user_product_upc, added_at

receipt_id → user_id, file_name, receipt_status, uploaded_at

user_product_id → receipt_id

recall_id → recall_number, recall_date, title, recall_description, official_url, consumer_contact

recall_product_id → recall_id, recall_product_name, recall_product_description, product_type, category_id, number_of_units

manufacturer_id → manufacturer_name  
manufacturer_name → manufacturer_id

hazard_id → recall_id, hazard_description

remedy_id → recall_id, remedy_description

match_id → user_product_id, recall_id, match_reason, match_status, matched_at

user_product_id, recall_id → match_id, match_reason, match_status, matched_at

# Normalization to 3NF

(For this normalization, we consider products with associated receipts, where each product and its associated receipt belong to the same user.)

Whole Relation R = {
user_id, email, password, username, created_at, user_product_id, user_product_name, brand, model_number, user_product_upc, added_at, receipt_id, file_name, receipt_status, uploaded_at, recall_id, recall_number, recall_date, title, recall_description, official_url, consumer_contact, recall_product_id, recall_product_name, recall_product_description, product_type, category_id, number_of_units, manufacturer_id, manufacturer_name, hazard_id, hazard_description, remedy_id, remedy_description, recall_upc, match_id, match_reason, match_status, matched_at
}

1) **Minimal Basis (After splitting RHS and removing redundancies)**

user_id → email  
user_id → password  
user_id → username  
user_id → created_at

email → user_id

user_product_id → user_product_name  
user_product_id → brand  
user_product_id → model_number  
user_product_id → user_product_upc  
user_product_id → added_at

receipt_id → user_id  
receipt_id → file_name  
receipt_id → receipt_status  
receipt_id → uploaded_at

user_product_id → receipt_id

recall_id → recall_number  
recall_id → recall_date  
recall_id → title  
recall_id → recall_description  
recall_id → official_url  
recall_id → consumer_contact

recall_product_id → recall_id  
recall_product_id → recall_product_name  
recall_product_id → recall_product_description  
recall_product_id → product_type  
recall_product_id → category_id  
recall_product_id → number_of_units

manufacturer_id → manufacturer_name  
manufacturer_name → manufacturer_id

hazard_id → recall_id  
hazard_id → hazard_description

remedy_id → recall_id  
remedy_id → remedy_description

match_id → user_product_id  
match_id → recall_id  
match_id → match_reason  
match_id → match_status  
match_id → matched_at

user_product_id, recall_id → match_id

2) **Combining LHS**

user_id → email, password, username, created_at  
email → user_id  
user_product_id → user_product_name, brand, model_number, user_product_upc, added_at, receipt_id  
receipt_id → user_id, file_name, receipt_status, uploaded_at  
recall_id → recall_number, recall_date, title, recall_description, official_url, consumer_contact  
recall_product_id → recall_id, recall_product_name, recall_product_description, product_type, category_id, number_of_units  
manufacturer_id → manufacturer_name  
manufacturer_name → manufacturer_id  
hazard_id → recall_id, hazard_description  
remedy_id → recall_id, remedy_description  
match_id → user_product_id, recall_id, match_reason, match_status, matched_at  
user_product_id, recall_id → match_id

3) **Creating relations for each**

* R1 = (user_id, email, password, username, created_at)
* R2 = (email, user_id)
* R3 = (user_product_id, user_product_name, brand, model_number, user_product_upc, added_at, receipt_id)
* R4 = (receipt_id, user_id, file_name, receipt_status, uploaded_at)
* R5 = (recall_id, recall_number, recall_date, title, recall_description, official_url, consumer_contact)
* R6 = (recall_product_id, recall_id, recall_product_name, recall_product_description, product_type, category_id, number_of_units)
* R7 = (manufacturer_id, manufacturer_name)
* R8 = (manufacturer_name, manufacturer_id)
* R9 = (hazard_id, recall_id, hazard_description)
* R10 = (remedy_id, recall_id, remedy_description)
* R11 = (match_id, user_product_id, recall_id, match_reason, match_status, matched_at)
* R12 = (user_product_id, recall_id, match_id)

4) Removing relations R2, R8, and R12 from the previous result since they are subsets of R1, R7, and R11 respectively.

* R1 = (user_id, email, password, username, created_at)
* R3 = (user_product_id, user_product_name, brand, model_number, user_product_upc, added_at, receipt_id)
* R4 = (receipt_id, user_id, file_name, receipt_status, uploaded_at)
* R5 = (recall_id, recall_number, recall_date, title, recall_description, official_url, consumer_contact)
* R6 = (recall_product_id, recall_id, recall_product_name, recall_product_description, product_type, category_id, number_of_units)
* R7 = (manufacturer_id, manufacturer_name)
* R9 = (hazard_id, recall_id, hazard_description)
* R10 = (remedy_id, recall_id, remedy_description)
* R11 = (match_id, user_product_id, recall_id, match_reason, match_status, matched_at)

5) We have added another relation (R12) since none of the current relations contain a candidate key for the whole relation R. The attributes recall_product_id, hazard_id, remedy_id, and recall_upc cannot be determined by the FDs. So, we’ve added those attributes in R12. We also include user_product_id to determine the remaining user product, receipt, user, and match attributes. We include manufacturer_id to determine manufacturer_name (or vice versa). The closure of these 6 attributes contains all the attributes of R.

* **R1 (Users)** = (user_id, email, password, username, created_at)
* **R3 (User_Products)** = (user_product_id, user_product_name, brand, model_number, user_product_upc, added_at, receipt_id)
* **R4 (Receipts)** = (receipt_id, user_id, file_name, receipt_status, uploaded_at)
* **R5 (Recalls)** = (recall_id, recall_number, recall_date, title, recall_description, official_url, consumer_contact)
* **R6 (Recall_Products)** = (recall_product_id, recall_id, recall_product_name, recall_product_description, product_type, category_id, number_of_units)
* **R7 (Manufacturers)** = (manufacturer_id, manufacturer_name)
* **R9 (Hazards)** = (hazard_id, recall_id, hazard_description)
* **R10 (Remedies)** = (remedy_id, recall_id, remedy_description)
* **R11 (Recall_Matches)** = (match_id, user_product_id, recall_id, match_reason, match_status, matched_at)
* **R12** = (recall_product_id, manufacturer_id, hazard_id, remedy_id, recall_upc, user_product_id)

The relations produced by 3NF normalization are different from those in the ER model.

Both the ER model and the 3NF normalization represent the 1:N relationship between Receipts and User_Products using receipt_id in User_Products. In the ER-derived schema, receipt_id is nullable to accommodate manually added products.

Recall_Manufacturers represents a many-to-many relationship between recalls and manufacturers. Recall_UPCs represents a weak entity identified by its owning recall and UPC value through a 1:N identifying relationship. Neither relation was produced separately by the functional dependency-based synthesis.

The 3NF synthesis has also produced a new relation R12 containing a candidate key. This relation contains attributes from several independent relationships that are represented separately in the ER model.

We have decided to follow the ER model in order to keep the independent relationships required in our application. It retains user_id in the User_Products table to identify product ownership independently of receipts and accommodates products that don’t have an associated receipt.
