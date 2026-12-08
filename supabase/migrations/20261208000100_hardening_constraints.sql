-- Project Hardening: data integrity for the GuitarCare core tables.
-- Idempotent: safe to run more than once.

-- 1. Remove orphan rows so foreign keys can be created.
delete from public.maintenance_records r where not exists (select 1 from public.guitars g where g.id = r.guitar_id)
    or not exists (select 1 from public.app_users u where u.id = r.user_id);
delete from public.maintenance_schedules s where not exists (select 1 from public.guitars g where g.id = s.guitar_id)
    or not exists (select 1 from public.app_users u where u.id = s.user_id);
delete from public.guitars g where not exists (select 1 from public.app_users u where u.id = g.user_id);

-- 2. Roles (checked by Spring Security on every core endpoint).
alter table public.app_users add column if not exists role varchar(20) not null default 'USER';
alter table public.app_users drop constraint if exists ck_app_users_role;
alter table public.app_users add constraint ck_app_users_role check (role in ('USER', 'ADMIN'));

-- 3. Foreign keys with cascading deletes (deleting a guitar removes its history and schedules).
alter table public.guitars drop constraint if exists fk_guitars_user;
alter table public.guitars add constraint fk_guitars_user foreign key (user_id) references public.app_users(id) on delete cascade;
alter table public.maintenance_records drop constraint if exists fk_records_user;
alter table public.maintenance_records add constraint fk_records_user foreign key (user_id) references public.app_users(id) on delete cascade;
alter table public.maintenance_records drop constraint if exists fk_records_guitar;
alter table public.maintenance_records add constraint fk_records_guitar foreign key (guitar_id) references public.guitars(id) on delete cascade;
alter table public.maintenance_schedules drop constraint if exists fk_schedules_user;
alter table public.maintenance_schedules add constraint fk_schedules_user foreign key (user_id) references public.app_users(id) on delete cascade;
alter table public.maintenance_schedules drop constraint if exists fk_schedules_guitar;
alter table public.maintenance_schedules add constraint fk_schedules_guitar foreign key (guitar_id) references public.guitars(id) on delete cascade;
alter table public.password_reset_tokens drop constraint if exists fk_reset_tokens_user;
alter table public.password_reset_tokens add constraint fk_reset_tokens_user foreign key (user_id) references public.app_users(id) on delete cascade;

-- 4. Value constraints that mirror the backend validation.
alter table public.guitars drop constraint if exists ck_guitars_type;
alter table public.guitars add constraint ck_guitars_type check (type in ('Electric', 'Acoustic', 'Classical', 'Bass', 'Other'));
alter table public.maintenance_schedules drop constraint if exists ck_schedules_status;
alter table public.maintenance_schedules add constraint ck_schedules_status check (status in ('UPCOMING', 'COMPLETED', 'CANCELLED'));

-- 5. No double booking: one upcoming schedule per guitar + activity + date; one record per guitar + activity + date.
create unique index if not exists ux_schedules_no_double_booking
    on public.maintenance_schedules (guitar_id, lower(activity_type), due_date) where status = 'UPCOMING';
create unique index if not exists ux_records_no_duplicates
    on public.maintenance_records (guitar_id, lower(activity_type), activity_date);

-- 6. Indexes for paginated, owner-scoped queries.
create index if not exists idx_guitars_user_created on public.guitars (user_id, created_at);
create index if not exists idx_records_user_guitar_date on public.maintenance_records (user_id, guitar_id, activity_date);
create index if not exists idx_schedules_user_status_due on public.maintenance_schedules (user_id, status, due_date);

-- 7. Google Calendar integration.
alter table public.maintenance_schedules add column if not exists google_event_id varchar(255);
alter table public.maintenance_schedules add column if not exists google_event_link varchar(1000);
create table if not exists public.google_calendar_connections (
    user_id uuid primary key references public.app_users(id) on delete cascade,
    refresh_token varchar(512) not null,
    access_token varchar(4096),
    access_token_expires_at timestamptz,
    connected_at timestamptz not null default now()
);

-- Tables are only reached through the Spring Boot API, never the browser Data API.
alter table public.guitars enable row level security;
alter table public.maintenance_records enable row level security;
alter table public.maintenance_schedules enable row level security;
alter table public.google_calendar_connections enable row level security;
