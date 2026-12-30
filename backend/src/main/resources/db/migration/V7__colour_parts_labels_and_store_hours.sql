-- Colour parts and exact shades, photo labels, blouse length and opening hours (SPEC §5.1, §6).
-- Every new column is optional, so existing rows stay valid as they are.
alter table product_variant_colour
    add column part text,
    add column shade_hex text,
    -- A list colour may now appear twice, so the position identifies the row.
    drop constraint product_variant_colour_pkey,
    drop constraint product_variant_colour_position_key,
    add constraint product_variant_colour_pkey primary key (variant_id, position),
    add constraint product_variant_colour_part_known check (part in ('BODY', 'BORDER')),
    add constraint product_variant_colour_shade_format check (shade_hex ~ '^#[0-9A-Fa-f]{6}$');

-- Together these allow a repeated colour only as one BODY and one BORDER. A colour without a part
-- is in both, so it can never be repeated. "is distinct from" matters: "<>" would skip null parts.
create unique index product_variant_colour_once_except_border
    on product_variant_colour (variant_id, term_id) where part is distinct from 'BORDER';
create unique index product_variant_colour_once_except_body
    on product_variant_colour (variant_id, term_id) where part is distinct from 'BODY';

alter table product_image
    add column label text,
    add constraint product_image_label_known
        check (label in ('FOLDED', 'BODY_BORDER', 'PALLU', 'BLOUSE', 'WORN'));

alter table product
    add column blouse_length_meters numeric(4, 2),
    add constraint product_blouse_length_positive check (blouse_length_meters > 0),
    add constraint product_blouse_length_needs_blouse_piece
        check (blouse_length_meters is null or has_blouse_piece);

alter table store_settings add column opening_hours text;
