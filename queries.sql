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
