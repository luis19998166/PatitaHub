-- =============================================================================
-- SOLO PARA TESTS LOCALES (Postgres común, sin Supabase). NO correr en Supabase.
-- Imita lo mínimo de Supabase que usan las migraciones: roles, auth.users, auth.uid()
-- y los permisos por defecto que Supabase da a anon / authenticated en public.
-- =============================================================================
create role anon nologin;
create role authenticated nologin;
create role service_role nologin bypassrls;

create schema auth;
grant usage on schema auth to anon, authenticated, service_role;

create table auth.users (
    id                 uuid primary key, -- en Supabase no tiene default
    email              text unique,
    raw_user_meta_data jsonb,
    created_at         timestamptz not null default now()
);

create function auth.uid()
returns uuid
language sql
stable
as $$
    select nullif(
        coalesce(
            nullif(current_setting('request.jwt.claim.sub', true), ''),
            nullif(current_setting('request.jwt.claims', true), '')::jsonb ->> 'sub'
        ),
        ''
    )::uuid
$$;

grant usage on schema public to anon, authenticated, service_role;
alter default privileges in schema public grant all on tables    to anon, authenticated, service_role;
alter default privileges in schema public grant all on functions to anon, authenticated, service_role;
alter default privileges in schema public grant all on sequences to anon, authenticated, service_role;
