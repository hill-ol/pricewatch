-- Items can come from more than one store platform. Every item before this was on Shopify.
alter table watched_item add column platform varchar(255) not null default 'SHOPIFY';

-- Holds a Shopify variant gid or a WooCommerce product id, so it's no longer only a variant.
alter table watched_item rename column variant_id to product_ref;