# Relational Schema

**Users (user\_id, email, password, username, created\_at)**

* pk: user\_id  
* not null: email, password, username, created\_at  
* unique: email

**User\_Products (user\_product\_id, user\_id, product\_name, brand, model\_number, upc, added\_at)**

* pk: user\_product\_id  
* fk: (user\_id) referencing Users(user\_id)  
* not null: user\_id, product\_name, added\_at

**Receipts (receipt\_id, user\_id, file\_name, status, uploaded\_at)**

* pk: receipt\_id  
* fk: (user\_id) referencing Users(user\_id)  
* not null: user\_id, file\_name, status, uploaded\_at

**Receipt\_Products (user\_product\_id, receipt\_id)**

* pk: user\_product\_id  
* fk: (user\_product\_id) referencing User\_Products(user\_product\_id)   
* fk: (receipt\_id) referencing Receipts(receipt\_id)  
* not null: receipt\_id

**Recalls (recall\_id, recall\_number, recall\_date, title, description, official\_url, consumer\_contact)**

* pk: recall\_id  
* not null: title

**Recall\_Products (recall\_product\_id, recall\_id, product\_name, description, product\_type, category\_id, number\_of\_units)**

* pk: recall\_product\_id  
* fk: (recall\_id) referencing Recalls(recall\_id)  
* not null: recall\_id

**Manufacturers (manufacturer\_id, manufacturer\_name)**

* pk: manufacturer\_id  
* not null: manufacturer\_name  
* unique: manufacturer\_name

**Recall\_Manufacturers (recall\_id, manufacturer\_id)**

* pk: (recall\_id, manufacturer\_id)  
* fk: (recall\_id) referencing Recalls(recall\_id)  
* fk: (manufacturer\_id) referencing Manufacturers(manufacturer\_id)

**Recall\_Hazards (hazard\_id, recall\_id, hazard\_description)**

* pk: hazard\_id  
* fk: (recall\_id) referencing Recalls(recall\_id)  
* not null: recall\_id, hazard\_description

**Recall\_Remedies (remedy\_id, recall\_id, remedy\_description)**

* pk: remedy\_id  
* fk: (recall\_id) referencing Recalls(recall\_id)  
* not null: recall\_id, remedy\_description

**Recall\_UPCs (recall\_id, upc)**

* pk: (recall\_id, upc)  
* fk: (recall\_id) referencing Recalls(recall\_id)

**Recall\_Matches (match\_id, user\_product\_id, recall\_id, match\_reason, status, matched\_at)**

* pk: match\_id  
* fk: (user\_product\_id) referencing User\_Products(user\_product\_id)  
* fk: (recall\_id) referencing Recalls(recall\_id)  
* not null: user\_product\_id, recall\_id, match\_reason, status, matched\_at  
* unique: (user\_product\_id, recall\_id)

# Functional dependencies

Notes by us:  
\*Changed “product\_name” in User\_Products and Recall\_Products tables to “user\_product\_name” and “recall\_product\_name” respectively to distinguish them from each other.

\*Changed “status” in Receipts and Recall\_Matches to “receipt\_status” and “match\_status” respectively to distinguish them from each other.

\*Changed “description” in Recalls and Recall\_Products to recall\_description and recall\_product\_description respectively to distinguish them from each other.

\*Changed “upc” in User\_Products and Recall\_UPCs to “user\_product\_upc” and recall\_upc respectively to distinguish them from each other.

The FDs:  
user\_id → email, password, username, created\_at

email → user\_id, password, username, created\_at

user\_product\_id → user\_id, user\_product\_name, brand, model\_number, user\_product\_upc, added\_at

receipt\_id → user\_id, file\_name, receipt\_status, uploaded\_at

user\_product\_id → receipt\_id

recall\_id → recall\_number, recall\_date, title, recall\_description, official\_url, consumer\_contact

recall\_product\_id → recall\_id, recall\_product\_name, recall\_product\_description, product\_type, category\_id, number\_of\_units

manufacturer\_id → manufacturer\_name  
manufacturer\_name → manufacturer\_id

hazard\_id → recall\_id, hazard\_description

remedy\_id → recall\_id, remedy\_description

match\_id → user\_product\_id, recall\_id, match\_reason, match\_status, matched\_at

user\_product\_id, recall\_id → match\_id, match\_reason, match\_status, matched\_at

# Normalization to 3NF

(For this normalization, we consider products with associated receipts, where each product and its associated receipt belong to the same user.) 

Whole Relation R \= {  
user\_id, email, password, username, created\_at, user\_product\_id, user\_product\_name, brand, model\_number, user\_product\_upc, added\_at, receipt\_id, file\_name, receipt\_status, uploaded\_at, recall\_id, recall\_number, recall\_date, title, recall\_description, official\_url, consumer\_contact, recall\_product\_id, recall\_product\_name, recall\_product\_description, product\_type, category\_id, number\_of\_units, manufacturer\_id, manufacturer\_name, hazard\_id, hazard\_description, remedy\_id, remedy\_description, recall\_upc, match\_id, match\_reason, match\_status, matched\_at  
}

1) **Minimal Basis (After splitting RHS and removing redundancies)**

user\_id → email  
user\_id → password  
user\_id → username  
user\_id → created\_at

email → user\_id

user\_product\_id → user\_product\_name  
user\_product\_id → brand  
user\_product\_id → model\_number  
user\_product\_id → user\_product\_upc  
user\_product\_id → added\_at

receipt\_id → user\_id  
receipt\_id → file\_name  
receipt\_id → receipt\_status  
receipt\_id → uploaded\_at

user\_product\_id → receipt\_id

recall\_id → recall\_number  
recall\_id → recall\_date  
recall\_id → title  
recall\_id → recall\_description  
recall\_id → official\_url  
recall\_id → consumer\_contact

recall\_product\_id → recall\_id  
recall\_product\_id → recall\_product\_name  
recall\_product\_id → recall\_product\_description  
recall\_product\_id → product\_type  
recall\_product\_id → category\_id  
recall\_product\_id → number\_of\_units

manufacturer\_id → manufacturer\_name  
manufacturer\_name → manufacturer\_id

hazard\_id → recall\_id  
hazard\_id → hazard\_description

remedy\_id → recall\_id  
remedy\_id → remedy\_description

match\_id → user\_product\_id  
match\_id → recall\_id  
match\_id → match\_reason  
match\_id → match\_status  
match\_id → matched\_at

user\_product\_id, recall\_id → match\_id

2) **Combining LHS**

user\_id → email, password, username, created\_at  
email → user\_id  
user\_product\_id → user\_product\_name, brand, model\_number, user\_product\_upc, added\_at, receipt\_id  
receipt\_id → user\_id, file\_name, receipt\_status, uploaded\_at  
recall\_id → recall\_number, recall\_date, title, recall\_description, official\_url, consumer\_contact  
recall\_product\_id → recall\_id, recall\_product\_name, recall\_product\_description, product\_type, category\_id, number\_of\_units  
manufacturer\_id → manufacturer\_name  
manufacturer\_name → manufacturer\_id  
hazard\_id → recall\_id, hazard\_description  
remedy\_id → recall\_id, remedy\_description  
match\_id → user\_product\_id, recall\_id, match\_reason, match\_status, matched\_at  
user\_product\_id, recall\_id → match\_id

3) **Creating relations for each**  
* R1= (user\_id, email, password, username, created\_at)  
* R2 \= (email, user\_id)  
* R3 \= (user\_product\_id, user\_product\_name, brand, model\_number, user\_product\_upc, added\_at, receipt\_id)  
* R4 \= (receipt\_id, user\_id, file\_name, receipt\_status, uploaded\_at)  
* R5 \= (recall\_id, recall\_number, recall\_date, title, recall\_description, official\_url, consumer\_contact)  
* R6 \= (recall\_product\_id, recall\_id, recall\_product\_name, recall\_product\_description, product\_type, category\_id, number\_of\_units)  
* R7 \= (manufacturer\_id, manufacturer\_name)  
* R8 \= (manufacturer\_name, manufacturer\_id)  
* R9 \= (hazard\_id, recall\_id, hazard\_description)  
* R10 \= (remedy\_id, recall\_id, remedy\_description)  
* R11 \= (match\_id, user\_product\_id, recall\_id, match\_reason, match\_status, matched\_at)  
* R12 \= (user\_product\_id, recall\_id, match\_id)  
4) Removing relations R2, R8, and R12 from the previous result since they are subsets of R1, R7, and R11 respectively.  
* R1= (user\_id, email, password, username, created\_at)  
* R3 \= (user\_product\_id, user\_product\_name, brand, model\_number, user\_product\_upc, added\_at, receipt\_id)  
* R4 \= (receipt\_id, user\_id, file\_name, receipt\_status, uploaded\_at)  
* R5 \= (recall\_id, recall\_number, recall\_date, title, recall\_description, official\_url, consumer\_contact)  
* R6 \= (recall\_product\_id, recall\_id, recall\_product\_name, recall\_product\_description, product\_type, category\_id, number\_of\_units)  
* R7 \= (manufacturer\_id, manufacturer\_name)  
* R9 \= (hazard\_id, recall\_id, hazard\_description)  
* R10 \= (remedy\_id, recall\_id, remedy\_description)  
* R11 \= (match\_id, user\_product\_id, recall\_id, match\_reason, match\_status, matched\_at)

5) We have added another relation (R12) since none of the current relations contain a candidate key for the whole relation R. The attributes recall\_product\_id, hazard\_id, remedy\_id, and recall\_upc cannot be determined by the FDs. So, we’ve added those attributes in R12. We also include user\_product\_id to determine the remaining user product, receipt, user, and match attributes. We include manufacturer\_id to determine manufacturer\_name (or vice versa). The closure of these 6 attributes contains all the attributes of R.  
* **R1 (Users)** \= (user\_id, email, password, username, created\_at)  
* **R3 (User\_Products)** \= (user\_product\_id, user\_product\_name, brand, model\_number, user\_product\_upc, added\_at, receipt\_id)  
* **R4 (Receipts)** \= (receipt\_id, user\_id, file\_name, receipt\_status, uploaded\_at)  
* **R5 (Recalls)** \= (recall\_id, recall\_number, recall\_date, title, recall\_description, official\_url, consumer\_contact)  
* **R6 (Recall\_Products)** \= (recall\_product\_id, recall\_id, recall\_product\_name, recall\_product\_description, product\_type, category\_id, number\_of\_units)  
* **R7 (Manufacturers)** \= (manufacturer\_id, manufacturer\_name)  
* **R9 (Hazards)** \= (hazard\_id, recall\_id, hazard\_description)  
* **R10 (Remedies)** \= (remedy\_id, recall\_id, remedy\_description)  
* **R11 (Recall\_Matches)** \= (match\_id, user\_product\_id, recall\_id, match\_reason, match\_status, matched\_at)  
* **R12** \= (recall\_product\_id, manufacturer\_id, hazard\_id, remedy\_id, recall\_upc, user\_product\_id)

The relations produced by 3NF normalization are different from those in the ER model. 

The ER model represents the 1:N relationship between Receipts and Products using a separate Receipt\_Products relation, whereas the 3NF normalization produces a User\_Products relation that includes a receipt\_id due to the functional dependency: user\_product\_id → receipt\_id. 

The ER model also has two relations: Recall\_Manufacturers and Recall\_UPCs, which represent many-to-many relationships that were not present in the functional dependencies used in the synthesis.

The 3NF synthesis has also produced a new relation R12 containing a candidate key. This relation contains attributes from several independent relationships that are represented separately in the ER model.

We have decided to follow the ER model in order to keep the many-to-many relationships required in our application. It retains user\_id in the User\_Products table, and it accommodates products that don’t have an associated receipt.  
