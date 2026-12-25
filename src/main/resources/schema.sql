create table if not exists bill (
    id        bigint generated always as identity primary key,
    file_name varchar(255) not null,
    -- Empty means "not found on the bill". A missing detail is never guessed.
    biller    varchar(255),
    amount    decimal(12, 2),
    bill_date date,
    due_date  date
);
