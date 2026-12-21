-- The schema as it was on H2, before Flyway. Never edit this file once it has run:
-- every later change goes in a new V2__, V3__ ... file.

-- Hibernate hands out ids 50 at a time, so each sequence must step by 50.
create sequence watched_item_seq start with 1 increment by 50;
create sequence price_check_seq start with 1 increment by 50;
create sequence promo_code_seq start with 1 increment by 50;
create sequence inbox_message_seq start with 1 increment by 50;

create table watched_item (
    id              bigint         not null primary key,
    version         bigint         not null default 0,
    name            varchar(255),
    store_domain    varchar(255),
    variant_id      varchar(255),
    product_url     varchar(255),
    target_price    numeric(38, 2),
    last_price      numeric(38, 2),
    alerted         boolean        not null,
    best_code       varchar(255),
    best_code_price numeric(38, 2)
);

create table price_check (
    id              bigint         not null primary key,
    watched_item_id bigint         not null references watched_item (id),
    price           numeric(38, 2) not null,
    checked_at      timestamp(6) with time zone not null
);

-- Price history is always read per item, in time order.
create index price_check_item_time on price_check (watched_item_id, checked_at);

create table promo_code (
    id               bigint         not null primary key,
    watched_item_id  bigint         not null references watched_item (id),
    code             varchar(64),
    -- status and source hold Java enum names. No check constraint, so adding a value needs no migration.
    status           varchar(255),
    source           varchar(255) default 'MANUAL',
    discounted_price numeric(38, 2),
    added_at         timestamp(6) with time zone,
    checked_at       timestamp(6) with time zone,
    unique (watched_item_id, code)
);

create table inbox_message (
    id           bigint        not null primary key,
    message_id   varchar(512)  unique,
    store_domain varchar(255),
    subject      varchar(512),
    confirm_link varchar(2048),
    codes_found  integer       not null,
    received_at  timestamp(6) with time zone
);

-- The item page asks for a store's latest email.
create index inbox_message_store_time on inbox_message (store_domain, received_at);
