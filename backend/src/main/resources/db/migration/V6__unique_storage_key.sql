-- One row per stored file, so confirming the same upload twice cannot add a photo twice (SPEC §7.3).
alter table product_image
    add constraint product_image_storage_key_key unique (storage_key);
