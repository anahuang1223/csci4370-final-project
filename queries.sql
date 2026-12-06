-- ============================================================================
-- Authentication & Account Management Queries
-- ============================================================================

-- Purpose: Registers a new user account with a valid email and stores their password as BCrypt hash.
-- UI path: /register
INSERT INTO Users (email, password, username) VALUES (?, ?, ?);

-- Purpose: Retrieves user's profile by their email address for login authentication and duplication checks.
-- UI path: /login, /register
SELECT user_id, email, password, username, created_at FROM Users WHERE email = ?;

-- Purpose: Retrieves the authenticated user's profile using the server-side session user_id for security.
-- UI path: /profile, /
SELECT user_id, email, password, username, created_at FROM Users WHERE user_id = ?;

-- Purpose: Updates the authenticated user's email address and display username.
-- UI path: /profile
UPDATE Users SET email = ?, username = ? WHERE user_id = ?;

-- Purpose: Updates the authenticated user's BCrypt password hash (only after verification of current password).
-- UI path: /profile
UPDATE Users SET password = ? WHERE user_id = ?;

-- Purpose: Deletes recall matches associated with the authenticated user's owned products during account deletion process.
-- UI path: /profile
DELETE rm FROM Recall_Matches rm
INNER JOIN User_Products up ON rm.user_product_id = up.user_product_id
WHERE up.user_id = ?;

-- Purpose: Deletes all owned products belonging to the authenticated user during account deletion process.
-- UI path: /profile
DELETE FROM User_Products WHERE user_id = ?;

-- Purpose: Deletes all uploaded receipts belonging to the authenticated user during account deletion process.
-- UI path: /profile
DELETE FROM Receipts WHERE user_id = ?;

-- Purpose: Deletes the authenticated user's account record to complete account deletion process.
-- UI path: /profile
DELETE FROM Users WHERE user_id = ?;


-- ============================================================================
-- Recall Data & Search Queries
-- ============================================================================
-- Source: RecallRepository.java (JDBC PreparedStatement).
-- Question marks denote JDBC bind parameters, not standalone mysql syntax.
-- Purpose: Browse or search the shared recall catalog, one row per recall.
-- UI path: /recalls; API: GET /api/recalls
-- This template shows all optional predicates. The repository omits each
-- entire AND block when its corresponding filter is absent; with no filters
-- only WHERE 1 = 1 and ORDER BY remain. Bind parameters in appended order.
-- q: same escaped contains pattern in first four placeholders; manufacturer:
-- escaped contains pattern; productType: trimmed exact value; dates: SQL DATE.
SELECT r.recall_id, r.recall_number, r.recall_date, r.title
FROM Recalls r
WHERE 1 = 1
  AND (r.title LIKE ? ESCAPE '!'
       OR r.description LIKE ? ESCAPE '!'
       OR EXISTS (
           SELECT 1 FROM Recall_Products p
           WHERE p.recall_id = r.recall_id
             AND p.product_name LIKE ? ESCAPE '!'
       )
       OR EXISTS (
           SELECT 1 FROM Recall_Manufacturers rm
           JOIN Manufacturers m ON m.manufacturer_id = rm.manufacturer_id
           WHERE rm.recall_id = r.recall_id
             AND m.manufacturer_name LIKE ? ESCAPE '!'
       ))
  AND EXISTS (
      SELECT 1 FROM Recall_Manufacturers rm
      JOIN Manufacturers m ON m.manufacturer_id = rm.manufacturer_id
      WHERE rm.recall_id = r.recall_id
        AND m.manufacturer_name LIKE ? ESCAPE '!'
  )
  AND EXISTS (
      SELECT 1 FROM Recall_Products p
      WHERE p.recall_id = r.recall_id AND p.product_type = ?
  )
  AND r.recall_date >= ?
  AND r.recall_date <= ?
ORDER BY r.recall_date DESC, r.recall_id DESC;

-- Purpose: Retrieve the selected recall's summary and full notice metadata.
-- UI path: /recalls/:id; API: GET /api/recalls/{id}
-- All six detail statements bind the same positive CPSC recall_id as an int.
-- If the parent is absent, no child queries run (HTTP 404).
SELECT recall_id, recall_number, recall_date, title,
       description, official_url, consumer_contact
FROM Recalls WHERE recall_id = ?;

-- Purpose: Retrieve products associated with the selected recall.
-- UI path: /recalls/:id
SELECT recall_product_id, product_name, description,
       product_type, category_id, number_of_units
FROM Recall_Products WHERE recall_id = ?
ORDER BY recall_product_id;

-- Purpose: Join the recall-manufacturer association to manufacturer names.
-- UI path: /recalls/:id
SELECT m.manufacturer_id, m.manufacturer_name
FROM Recall_Manufacturers rm
JOIN Manufacturers m ON m.manufacturer_id = rm.manufacturer_id
WHERE rm.recall_id = ?
ORDER BY m.manufacturer_name, m.manufacturer_id;

-- Purpose: Retrieve hazard descriptions for the selected recall.
-- UI path: /recalls/:id
SELECT hazard_id, hazard_description
FROM Recall_Hazards WHERE recall_id = ? ORDER BY hazard_id;

-- Purpose: Retrieve remedy descriptions for the selected recall.
-- UI path: /recalls/:id
SELECT remedy_id, remedy_description
FROM Recall_Remedies WHERE recall_id = ? ORDER BY remedy_id;

-- Purpose: Retrieve exact UPC strings, preserving leading zeros.
-- UI path: /recalls/:id
SELECT upc FROM Recall_UPCs WHERE recall_id = ? ORDER BY upc;

-- Detail queries reuse one connection; collections are retrieved separately
-- to prevent multiplication of child rows. No catalog writes occur via UI.
-- Offline CPSC seed INSERTs are documented in database/seeds/data.sql and
-- datasource.txt, not represented as interactive UI modifications.
