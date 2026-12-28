-- Catalogue, admin and settings tables (SPEC §5.1, §5.2, §6).
-- reservation, sale and event arrive with the slices that build them.

-- Lets search match part of a name or code. Ships with Postgres.
create extension if not exists pg_trgm;

create table admin_user (
    id            uuid primary key,
    email         text        not null,
    password_hash text        not null,
    name          text        not null,
    role          text        not null,
    is_active     boolean     not null default true,
    last_login_at timestamptz,
    created_at    timestamptz not null,
    updated_at    timestamptz not null,
    constraint admin_user_email_key unique (email),
    constraint admin_user_email_lowercase check (email = lower(email)),
    constraint admin_user_role_known check (role in ('OWNER', 'STAFF'))
);

create table refresh_token (
    id            uuid primary key,
    admin_user_id uuid        not null references admin_user (id),
    token_hash    text        not null,
    expires_at    timestamptz not null,
    revoked_at    timestamptz,
    user_agent    text,
    created_at    timestamptz not null,
    updated_at    timestamptz not null,
    constraint refresh_token_token_hash_key unique (token_hash)
);

create index refresh_token_admin_user_id_idx on refresh_token (admin_user_id);

-- Every filter value: categories, fabrics, colours and occasions.
create table term (
    id         uuid primary key,
    type       text        not null,
    name       text        not null,
    slug       text        not null,
    sort_order int         not null default 0,
    is_active  boolean     not null default true,
    colour_hex text,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint term_type_slug_key unique (type, slug),
    constraint term_type_known check (type in ('CATEGORY', 'FABRIC', 'COLOUR', 'OCCASION')),
    constraint term_colour_hex_only_for_colour check (colour_hex is null or type = 'COLOUR')
);

-- One design. Price and stock live on product_variant.
create table product (
    id                uuid primary key,
    code              text        not null,
    slug              text        not null,
    name              text        not null,
    description       text,
    category_id       uuid references term (id),
    fabric_id         uuid references term (id),
    length_meters     numeric(4, 2),
    has_blouse_piece  boolean     not null default false,
    care_instructions text,
    visibility        text        not null default 'DRAFT',
    is_featured       boolean     not null default false,
    published_at      timestamptz,
    sold_out_at       timestamptz,
    internal_notes    text,
    version           bigint      not null default 0,
    created_at        timestamptz not null,
    updated_at        timestamptz not null,
    constraint product_code_key unique (code),
    constraint product_slug_key unique (slug),
    constraint product_visibility_known check (visibility in ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
);

create index product_visibility_published_at_idx on product (visibility, published_at desc);
create index product_category_id_idx on product (category_id);
create index product_fabric_id_idx on product (fabric_id);
create index product_search_idx on product using gin (name gin_trgm_ops, code gin_trgm_ops);

-- One colour of a design. Availability is derived from the two counters, so it has no column.
create table product_variant (
    id               uuid primary key,
    product_id       uuid        not null references product (id),
    colour_id        uuid        not null references term (id),
    code             text        not null,
    mrp_paise        bigint      not null,
    sale_price_paise bigint,
    sale_label       text,
    sale_starts_at   timestamptz,
    sale_ends_at     timestamptz,
    stock_on_hand    int         not null default 0,
    stock_reserved   int         not null default 0,
    is_active        boolean     not null default true,
    sort_order       int         not null default 0,
    version          bigint      not null default 0,
    created_at       timestamptz not null,
    updated_at       timestamptz not null,
    constraint product_variant_code_key unique (code),
    constraint product_variant_product_colour_key unique (product_id, colour_id),
    constraint product_variant_mrp_positive check (mrp_paise > 0),
    constraint product_variant_sale_price_below_mrp
        check (sale_price_paise is null or (sale_price_paise > 0 and sale_price_paise < mrp_paise)),
    constraint product_variant_reserved_within_stock
        check (stock_reserved >= 0 and stock_reserved <= stock_on_hand)
);

create index product_variant_colour_id_idx on product_variant (colour_id);
create index product_variant_mrp_paise_idx on product_variant (mrp_paise);

-- Occasions of a product. Rows are only added and removed, so the defaults fill the timestamps.
create table product_term (
    product_id uuid        not null references product (id),
    term_id    uuid        not null references term (id),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    primary key (product_id, term_id)
);

create index product_term_term_id_idx on product_term (term_id);

create table product_image (
    id           uuid primary key,
    variant_id   uuid        not null references product_variant (id),
    storage_key  text        not null,
    width        int         not null,
    height       int         not null,
    bytes        bigint      not null,
    content_type text        not null,
    alt_text     text        not null,
    sort_order   int         not null default 0,
    is_primary   boolean     not null default false,
    created_at   timestamptz not null,
    updated_at   timestamptz not null
);

create index product_image_variant_id_idx on product_image (variant_id);
create unique index product_image_one_primary_per_variant on product_image (variant_id) where is_primary;

create table store_settings (
    id                                uuid primary key,
    -- Always true and unique, so a second row is impossible.
    singleton                         boolean     not null default true,
    store_name                        text        not null,
    whatsapp_number                   text,
    contact_phone                     text,
    address                           text,
    hold_hours                        int         not null default 48,
    pending_expiry_hours              int         not null default 72,
    sold_visible_days                 int         not null default 7,
    max_active_reservations_per_phone int         not null default 3,
    created_at                        timestamptz not null,
    updated_at                        timestamptz not null,
    constraint store_settings_single_row unique (singleton),
    constraint store_settings_singleton_true check (singleton)
);

insert into store_settings (id, store_name, created_at, updated_at)
values (gen_random_uuid(), 'Saree Store', now(), now());

create table audit_log (
    id            uuid primary key,
    -- Null when the system made the change.
    admin_user_id uuid references admin_user (id),
    action        text        not null,
    entity_type   text        not null,
    entity_id     uuid        not null,
    before        jsonb,
    after         jsonb,
    created_at    timestamptz not null,
    updated_at    timestamptz not null
);
