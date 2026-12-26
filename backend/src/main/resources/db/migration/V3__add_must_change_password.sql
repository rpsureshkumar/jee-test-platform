-- Accounts created or reset by the admin carry a temporary password that must be replaced at first sign-in.
alter table accounts add column must_change_password boolean not null default false;
