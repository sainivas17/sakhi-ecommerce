-- A variant has 1 to 5 colours in order instead of exactly one (SPEC §5.1, §6).
-- Rows are only added and removed, so the defaults fill the timestamps.
create table product_variant_colour (
    variant_id uuid        not null references product_variant (id),
    term_id    uuid        not null references term (id),
    -- 1 is the main colour.
    position   int         not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    primary key (variant_id, term_id),
    constraint product_variant_colour_position_key unique (variant_id, position),
    constraint product_variant_colour_position_range check (position between 1 and 5)
);

create index product_variant_colour_term_id_idx on product_variant_colour (term_id);

insert into product_variant_colour (variant_id, term_id, position)
select id, colour_id, 1 from product_variant;

alter table product_variant add column colour_key text;
update product_variant set colour_key = term.slug
from term where term.id = product_variant.colour_id;

alter table product_variant
    drop constraint product_variant_product_colour_key,
    drop column colour_id,
    alter column colour_key set not null,
    add constraint product_variant_product_colour_key unique (product_id, colour_key);

-- Numbers for generated product codes such as SR-0142.
create sequence product_code_seq;
