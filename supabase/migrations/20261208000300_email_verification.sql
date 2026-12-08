-- Email verification: new accounts must confirm a 6-digit code before they can sign in.
-- Existing accounts are treated as already verified.
alter table public.app_users add column if not exists email_verified boolean not null default true;
alter table public.app_users alter column email_verified set default false;
alter table public.app_users add column if not exists verification_code_hash varchar(64);
alter table public.app_users add column if not exists verification_expires_at timestamptz;
alter table public.app_users add column if not exists verification_attempts integer not null default 0;
alter table public.app_users add column if not exists verification_sent_at timestamptz;
