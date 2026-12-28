-- Postgres does not index foreign keys by itself. Without these, deleting an old refresh token or an
-- admin scans the whole referencing table.
create index refresh_token_rotated_from_id_idx on refresh_token (rotated_from_id);
create index audit_log_admin_user_id_idx on audit_log (admin_user_id);

-- The history of one record, in order.
create index audit_log_entity_idx on audit_log (entity_type, entity_id, created_at);
