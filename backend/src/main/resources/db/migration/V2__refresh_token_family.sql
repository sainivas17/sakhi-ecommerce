-- One family per login: every token rotated from it keeps family_id and family_started_at, so reuse
-- of an old token can end that sign-in alone and the maximum session length can be enforced.
alter table refresh_token
    add column family_id         uuid,
    add column family_started_at timestamptz,
    -- The token this one replaced. Identifies the most recently rotated token for the reuse grace.
    add column rotated_from_id   uuid references refresh_token (id);

-- Any existing token becomes a family of its own.
update refresh_token set family_id = id, family_started_at = created_at;

alter table refresh_token
    alter column family_id set not null,
    alter column family_started_at set not null;

-- A family has at most one usable token. Also serves lookups of that token.
create unique index refresh_token_one_live_per_family on refresh_token (family_id)
    where revoked_at is null;
