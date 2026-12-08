-- Re-strip the ROLE_ prefix from users.role.
--
-- V202611131000__strip_role_prefix already did this once and set the column default to the bare
-- name, but two write paths kept inserting the prefixed form afterwards: core-api's Google sign-in
-- (OAuth2AuthenticationSuccessHandler) and its demo seeder (AdminUserInitializer). Both now persist
-- through Role.storageName; this repairs the rows they already wrote.
--
-- Why it matters: authorities are built by prepending ROLE_ to the stored value, so a row holding
-- 'ROLE_CUSTOMER' produced the authority 'ROLE_ROLE_CUSTOMER' and every hasRole('CUSTOMER') check
-- on that account was refused - a customer who signed in with Gmail could not reach their own
-- parcels, so no status change was ever raised for them to be notified about. The same mismatch
-- hid dispatchers and admins from notification-service's staff recipient query.
UPDATE users
SET role = REPLACE(UPPER(role), 'ROLE_', '')
WHERE role LIKE 'ROLE_%';
