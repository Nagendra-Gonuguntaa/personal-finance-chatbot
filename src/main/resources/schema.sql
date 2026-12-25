create table if not exists bill (
    id        bigint generated always as identity primary key,
    file_name varchar(255) not null,
    -- Empty means "not found on the bill". A missing detail is never guessed.
    biller    varchar(255),
    amount    decimal(12, 2),
    bill_date date,
    due_date  date
);

-- The searchable copy of a bill's text, in small pieces. Account numbers are masked before anything is stored.
create table if not exists chunk (
    bill_id   bigint        not null references bill (id) on delete cascade,
    position  int           not null,
    text      varchar       not null,
    embedding real array    not null,
    primary key (bill_id, position)
);
