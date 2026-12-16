-- Run once in the Supabase SQL editor.
create table if not exists payments (
  reference   text primary key,
  device      text not null,
  account     text,
  amount_kes  integer not null,
  status      text not null default 'pending', -- pending, paid, failed, abandoned, reversed, wrong_amount
  pass_until  timestamptz,
  created_at  timestamptz not null default now()
);
create index if not exists payments_device on payments (device);
create index if not exists payments_account on payments (account);
-- Only the server (service role key) may read or write payments.
alter table payments enable row level security;
