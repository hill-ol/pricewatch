-- The first price ever seen, so the app can show how far an item has moved since watching began.
alter table watched_item add column first_price numeric(38, 2);

-- Existing items start from their earliest check (the price_check_item_time index serves this).
update watched_item w
set first_price = (
    select pc.price
    from price_check pc
    where pc.watched_item_id = w.id
    order by pc.checked_at
    limit 1
);
