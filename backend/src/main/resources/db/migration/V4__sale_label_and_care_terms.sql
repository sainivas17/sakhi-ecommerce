-- Sale labels and care instructions become terms, so each text is managed and translated once.
alter table term
    drop constraint term_type_known,
    add constraint term_type_known
        check (type in ('CATEGORY', 'FABRIC', 'COLOUR', 'OCCASION', 'SALE_LABEL', 'CARE')),
    -- Swatches are drawn with it. V1 already keeps it off every other type.
    add constraint term_colour_has_hex
        check (type <> 'COLOUR' or (colour_hex is not null and colour_hex ~ '^#[0-9A-Fa-f]{6}$'));

alter table product add column care_id uuid references term (id);
alter table product_variant add column sale_label_id uuid references term (id);
create index product_care_id_idx on product (care_id);
create index product_variant_sale_label_id_idx on product_variant (sale_label_id);

-- Outer spaces do not make a different text, and blank text is no text.
update product
set care_instructions = nullif(regexp_replace(care_instructions, '^\s+|\s+$', '', 'g'), '')
where care_instructions is not null;
update product_variant
set sale_label = nullif(regexp_replace(sale_label, '^\s+|\s+$', '', 'g'), '')
where sale_label is not null;

-- One term per different text. Slugs follow the same rule as Slugs.java. Texts that would share a
-- slug, or have no Latin letters or digits to make one from, get part of a hash, so none is lost.
insert into term (id, type, name, slug, sort_order, created_at, updated_at)
with old_text as (
    select distinct 'CARE' as type, care_instructions as name
    from product where care_instructions is not null
    union all
    select distinct 'SALE_LABEL', sale_label
    from product_variant where sale_label is not null
), slugged as (
    select type, name,
           trim(both '-' from regexp_replace(
               lower(regexp_replace(normalize(name, NFD), '[\u0300-\u036f]', '', 'g')),
               '[^a-z0-9]+', '-', 'g')) as slug
    from old_text
), numbered as (
    select type, name, slug,
           row_number() over (partition by type, slug order by name) as same_slug_number,
           row_number() over (partition by type order by name) as sort_order
    from slugged
)
select uuidv7(), type, name,
       case
           when slug = '' then left(md5(name), 8)
           when same_slug_number > 1 then slug || '-' || left(md5(name), 8)
           else slug
       end,
       sort_order, now(), now()
from numbered;

update product set care_id = term.id
from term where term.type = 'CARE' and term.name = product.care_instructions;
update product_variant set sale_label_id = term.id
from term where term.type = 'SALE_LABEL' and term.name = product_variant.sale_label;

alter table product drop column care_instructions;
alter table product_variant drop column sale_label;

-- Null when one change covers a whole list, such as reordering terms.
alter table audit_log alter column entity_id drop not null;
