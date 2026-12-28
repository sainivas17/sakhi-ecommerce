-- Sample catalogue for local development. Only the `local` profile reads this folder.
-- Safe to run again: rows that already exist are left alone.
-- The image files do not exist until slice 2.1, so pictures are broken until then.

insert into term (id, type, name, slug, sort_order, colour_hex, created_at, updated_at)
select uuidv7(), type, name, slug, sort_order, colour_hex, now(), now()
from (values
    ('CATEGORY', 'Silk', 'silk', 1, null),
    ('CATEGORY', 'Cotton', 'cotton', 2, null),
    ('CATEGORY', 'Designer', 'designer', 3, null),
    ('FABRIC', 'Kanchipuram silk', 'kanchipuram-silk', 1, null),
    ('FABRIC', 'Handloom cotton', 'handloom-cotton', 2, null),
    ('FABRIC', 'Georgette', 'georgette', 3, null),
    ('COLOUR', 'Red', 'red', 1, '#B3202A'),
    ('COLOUR', 'Blue', 'blue', 2, '#1F4E9C'),
    ('COLOUR', 'Green', 'green', 3, '#1E7A46'),
    ('COLOUR', 'Red and gold', 'red-and-gold', 4, '#A8382B'),
    ('COLOUR', 'Gold', 'gold', 5, '#C9A227'),
    ('OCCASION', 'Wedding', 'wedding', 1, null),
    ('OCCASION', 'Festive', 'festive', 2, null),
    ('OCCASION', 'Everyday', 'everyday', 3, null),
    ('SALE_LABEL', 'Festive offer', 'festive-offer', 1, null),
    ('CARE', 'Dry clean only.', 'dry-clean-only', 1, null),
    ('CARE', 'Hand wash in cold water.', 'hand-wash-in-cold-water', 2, null)
) as seed (type, name, slug, sort_order, colour_hex)
on conflict do nothing;

insert into product (id, code, slug, name, description, category_id, fabric_id, length_meters,
                     has_blouse_piece, care_id, visibility, is_featured, published_at,
                     sold_out_at, created_at, updated_at)
select uuidv7(), seed.code, seed.slug, seed.name, seed.description, category.id, fabric.id,
       seed.length_meters, true, care.id, seed.visibility, seed.is_featured,
       case when seed.visibility = 'PUBLISHED' then now() end,
       case when seed.is_sold_out then now() end, now(), now()
from (values
    ('SR-9001', 'kanchipuram-temple-border-sr-9001', 'Kanchipuram Temple Border',
     'Pure silk with a woven temple border.', 'silk', 'kanchipuram-silk', 6.20, 'dry-clean-only',
     'PUBLISHED', true, false),
    ('SR-9002', 'handloom-check-sr-9002', 'Handloom Check',
     'Light cotton for every day.', 'cotton', 'handloom-cotton', 5.50, 'hand-wash-in-cold-water',
     'PUBLISHED', false, false),
    ('SR-9003', 'bridal-zari-sr-9003', 'Bridal Zari',
     'A single piece with heavy zari work.', 'silk', 'kanchipuram-silk', 6.30, 'dry-clean-only',
     'PUBLISHED', false, true),
    ('SR-9004', 'evening-georgette-sr-9004', 'Evening Georgette',
     'Still being photographed.', 'designer', 'georgette', 5.50, 'dry-clean-only',
     'DRAFT', false, false)
) as seed (code, slug, name, description, category, fabric, length_meters, care, visibility,
           is_featured, is_sold_out)
join term category on category.type = 'CATEGORY' and category.slug = seed.category
join term fabric on fabric.type = 'FABRIC' and fabric.slug = seed.fabric
join term care on care.type = 'CARE' and care.slug = seed.care
on conflict do nothing;

-- Covers: several colours, a variant with two colours, different prices, a running sale, all pieces
-- held, and sold out.
-- The held pieces have no reservations behind them until slice 6.1 adds that table and its seed.
insert into product_variant (id, product_id, colour_key, code, mrp_paise, sale_price_paise,
                             sale_label_id, stock_on_hand, stock_reserved, sort_order, created_at,
                             updated_at)
select uuidv7(), product.id, seed.colour_key, seed.code, seed.mrp, seed.sale_price,
       sale_label.id, seed.on_hand, seed.reserved, seed.sort_order, now(), now()
from (values
    ('SR-9001', 'red', 'SR-9001-RED', 1850000, 1600000, 'festive-offer', 5, 1, 1),
    ('SR-9001', 'blue', 'SR-9001-BLUE', 1850000, null, null, 2, 2, 2),
    ('SR-9001', 'green', 'SR-9001-GREEN', 1950000, null, null, 0, 0, 3),
    ('SR-9001', 'red_gold', 'SR-9001-RED-GOLD', 2100000, null, null, 1, 0, 4),
    ('SR-9002', 'blue', 'SR-9002-BLUE', 245000, null, null, 8, 0, 1),
    ('SR-9002', 'green', 'SR-9002-GREEN', 245000, null, null, 3, 0, 2),
    ('SR-9003', 'red-and-gold', 'SR-9003-RED-AND-GOLD', 4200000, null, null, 0, 0, 1),
    ('SR-9004', 'green', 'SR-9004-GREEN', 620000, null, null, 1, 0, 1)
) as seed (product, colour_key, code, mrp, sale_price, sale_label, on_hand, reserved, sort_order)
join product on product.code = seed.product
left join term sale_label on sale_label.type = 'SALE_LABEL' and sale_label.slug = seed.sale_label
on conflict do nothing;

-- The key holds the colour slugs in order.
insert into product_variant_colour (variant_id, term_id, position)
select variant.id, colour.id, part.position
from product_variant variant
join product on product.id = variant.product_id
cross join lateral unnest(string_to_array(variant.colour_key, '_'))
    with ordinality as part (slug, position)
join term colour on colour.type = 'COLOUR' and colour.slug = part.slug
where product.code in ('SR-9001', 'SR-9002', 'SR-9003', 'SR-9004')
on conflict do nothing;

insert into product_term (product_id, term_id)
select product.id, term.id
from (values
    ('SR-9001', 'wedding'),
    ('SR-9001', 'festive'),
    ('SR-9002', 'everyday'),
    ('SR-9003', 'wedding')
) as seed (product, occasion)
join product on product.code = seed.product
join term on term.type = 'OCCASION' and term.slug = seed.occasion
on conflict do nothing;

-- One primary image for every seeded colour of a published product.
insert into product_image (id, variant_id, storage_key, width, height, bytes, content_type, alt_text,
                           sort_order, is_primary, created_at, updated_at)
select uuidv7(), variant.id, 'seed/' || lower(variant.code) || '.jpg', 1200, 1600, 250000,
       'image/jpeg', product.name || ' saree in ' || replace(variant.colour_key, '_', ' and '), 0, true, now(), now()
from product_variant variant
join product on product.id = variant.product_id
where product.code in ('SR-9001', 'SR-9002', 'SR-9003')
on conflict do nothing;
