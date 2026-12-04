-- ============================================================================
-- Member 1: Authentication & Account Management Queries
-- ============================================================================

-- Purpose: Register a new user account with a normalized email and BCrypt password hash.
-- UI path: /register
INSERT INTO Users (email, password, username) VALUES (?, ?, ?);

-- Purpose: Retrieve user credentials and profile by email for login authentication and duplicate checks.
-- UI path: /login, /register
SELECT user_id, email, password, username, created_at FROM Users WHERE email = ?;

-- Purpose: Retrieve the authenticated user's profile using the server-side session user_id.
-- UI path: /profile, /
SELECT user_id, email, password, username, created_at FROM Users WHERE user_id = ?;

-- Purpose: Update the authenticated user's email address and display username.
-- UI path: /profile
UPDATE Users SET email = ?, username = ? WHERE user_id = ?;

-- Purpose: Update the authenticated user's BCrypt password hash after verifying the current password.
-- UI path: /profile
UPDATE Users SET password = ? WHERE user_id = ?;

-- Purpose: Delete recall matches associated with the authenticated user's owned products during transactional account deletion.
-- UI path: /profile
DELETE rm FROM Recall_Matches rm
INNER JOIN User_Products up ON rm.user_product_id = up.user_product_id
WHERE up.user_id = ?;

-- Purpose: Delete all owned products belonging to the authenticated user during transactional account deletion.
-- UI path: /profile
DELETE FROM User_Products WHERE user_id = ?;

-- Purpose: Delete all uploaded receipts belonging to the authenticated user during transactional account deletion.
-- UI path: /profile
DELETE FROM Receipts WHERE user_id = ?;

-- Purpose: Delete the authenticated user's account record after password reauthentication without affecting shared CPSC recall records.
-- UI path: /profile
DELETE FROM Users WHERE user_id = ?;
