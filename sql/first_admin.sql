-- Sign up in the application first. In Workbench, select the proj2_lms schema,
-- then replace NULL below with your registered username, in single quotes.
-- Only an existing user is promoted, and only if there is no administrator yet.
SET @first_admin_username = NULL;
UPDATE users SET is_admin = TRUE
WHERE username = @first_admin_username
  AND @first_admin_username IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM users WHERE is_admin = TRUE) AS existing_admin);
SELECT ROW_COUNT() AS administrators_created;
