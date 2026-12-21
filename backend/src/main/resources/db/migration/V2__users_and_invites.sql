-- Accounts and invite links. Items get an owner; items from before accounts have none until
-- the admin's first sign-in claims them, so owner_id stays optional for now.

create sequence app_user_seq start with 1 increment by 50;
create sequence invite_seq start with 1 increment by 50;

-- "user" is a reserved word in Postgres, hence app_user.
create table app_user (
    id              bigint        not null primary key,
    -- Who the sign-in provider says this is. The email can change; the subject never does.
    provider        varchar(32)   not null,
    subject         varchar(255)  not null,
    email           varchar(320)  not null,
    name            varchar(255),
    picture_url     varchar(2048),
    created_at      timestamp(6) with time zone not null,
    last_sign_in_at timestamp(6) with time zone not null,
    unique (provider, subject)
);

create table invite (
    id         bigint       not null primary key,
    version    bigint       not null default 0,
    -- SHA-256 of the link's token, in hex. The token itself is never stored.
    token_hash varchar(64)  not null unique,
    -- When set, only this Google account can use the invite.
    email      varchar(320),
    created_by bigint       not null references app_user (id),
    created_at timestamp(6) with time zone not null,
    expires_at timestamp(6) with time zone not null,
    used_by    bigint       references app_user (id),
    used_at    timestamp(6) with time zone
);

alter table watched_item add column owner_id bigint references app_user (id);

-- Every page load lists one person's items.
create index watched_item_owner on watched_item (owner_id);
