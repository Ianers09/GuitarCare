-- Profile pictures: URL of an image uploaded through GuitarCare (Cloudinary or local storage).
alter table public.app_users add column if not exists avatar_url varchar(1000);
