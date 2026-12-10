-- =============================================================================
-- 0001 · Núcleo (Fase 2): app_config, profiles, validación de celular, roles y RLS.
-- Ejecutar en Supabase: SQL Editor › New query › pegar todo › Run.
-- Documentación: docs/03_BASE_DE_DATOS.md
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Configuración (valores ajustables sin publicar otra versión de la app)
-- -----------------------------------------------------------------------------
create table public.app_config (
    key         text primary key check (key ~ '^[a-z][a-z0-9_]*$'),
    value       jsonb not null,
    description text not null default '',
    updated_at  timestamptz not null default now()
);

insert into public.app_config (key, value, description) values
    ('service_zone_center_lat', '-17.78357', 'Latitud del centro de la zona de servicio (Plaza 24 de Septiembre)'),
    ('service_zone_center_lng', '-63.18214', 'Longitud del centro de la zona de servicio (Plaza 24 de Septiembre)'),
    ('service_zone_radius_km',  '9',  'Radio de la zona de servicio en km (~8.º anillo). D-007'),
    ('search_radius_default_km','3',  'Radio de búsqueda por defecto en el mapa (km)'),
    ('search_radius_min_km',    '1',  'Radio de búsqueda mínimo (km)'),
    ('search_radius_max_km',    '15', 'Radio de búsqueda máximo (km)'),
    ('free_pet_limit',          '2',  'Mascotas gratis por usuario'),
    ('free_reminder_limit',     '6',  'Recordatorios activos gratis por usuario'),
    ('credit_extra_pets',       '1',  'Mascotas extra por cada crédito gastado. D-011'),
    ('credit_extra_reminders',  '3',  'Recordatorios extra por cada crédito gastado. D-011'),
    ('lost_pet_cost_credits',   '2',  'Créditos para publicar una mascota perdida'),
    ('adoption_cost_credits',   '2',  'Créditos para publicar una adopción'),
    ('post_expiry_days',        '30', 'Días hasta que una publicación vence'),
    ('report_hide_threshold',   '3',  'Reportes de usuarios distintos para ocultar contenido. D-012');

alter table public.app_config enable row level security;

create policy "app_config: lectura para todos"
    on public.app_config for select
    to anon, authenticated
    using (true);

-- Solo lectura desde la app; se modifica desde el SQL Editor (o funciones admin futuras).
revoke all on public.app_config from anon, authenticated;
grant select on public.app_config to anon, authenticated;

-- Lee un valor numérico de app_config. Falla si la clave no existe (evita límites "null" silenciosos).
create function public.config_numeric(p_key text)
returns numeric
language plpgsql
stable
set search_path = ''
as $$
declare
    v numeric;
begin
    select (c.value #>> '{}')::numeric into v from public.app_config c where c.key = p_key;
    if not found then
        raise exception 'Falta la clave de configuración: %', p_key using errcode = 'P0002';
    end if;
    return v;
end;
$$;

-- -----------------------------------------------------------------------------
-- 2. Celular boliviano
-- -----------------------------------------------------------------------------
-- Normaliza a +5916XXXXXXX / +5917XXXXXXX. Devuelve null si no es válido.
-- Acepta espacios, guiones, puntos, paréntesis y prefijo +591 / 591 / 00591.
-- La app tiene la misma lógica en core/validation/PhoneNumber.kt (mantener iguales).
create function public.normalize_bo_phone(p_raw text)
returns text
language plpgsql
immutable
set search_path = ''
as $$
declare
    v_trim   text := btrim(p_raw);
    v_digits text;
begin
    if v_trim is null or v_trim !~ '^\+?[0-9 ().-]+$' then
        return null;
    end if;

    v_digits := regexp_replace(v_trim, '[^0-9]', '', 'g');

    if length(v_digits) = 13 and left(v_digits, 5) = '00591' then
        v_digits := substr(v_digits, 6);
    elsif length(v_digits) = 11 and left(v_digits, 3) = '591' then
        v_digits := substr(v_digits, 4);
    elsif left(v_trim, 1) = '+' then
        return null; -- "+" con un código de país que no es 591
    end if;

    if v_digits ~ '^[67][0-9]{7}$' then
        return '+591' || v_digits;
    end if;
    return null;
end;
$$;

-- Email técnico interno de Supabase Auth para un celular normalizado (D-004).
-- '+59171234567' -> '59171234567@phone.patitahub.app'
create function public.phone_auth_email(p_phone text)
returns text
language sql
immutable
set search_path = ''
as $$
    select substr(p_phone, 2) || '@phone.patitahub.app'
$$;

-- -----------------------------------------------------------------------------
-- 3. Perfiles
-- -----------------------------------------------------------------------------
create type public.account_type as enum ('usuario', 'negocio', 'admin');

create table public.profiles (
    id           uuid primary key references auth.users (id) on delete cascade,
    account_type public.account_type not null default 'usuario',
    first_name   text not null check (char_length(first_name) between 2 and 50),
    last_name    text not null check (char_length(last_name) between 2 and 50),
    -- Un número = una cuenta. El trigger normaliza antes del CHECK y del UNIQUE.
    phone        text not null unique check (phone ~ '^\+591[67][0-9]{7}$'),
    created_at   timestamptz not null default now(),
    updated_at   timestamptz not null default now()
);

comment on table public.profiles is 'Un perfil por usuario de Supabase Auth. Se crea solo, al registrarse.';

-- Limpia nombres, normaliza el celular y mantiene updated_at.
create function public.profiles_before_write()
returns trigger
language plpgsql
set search_path = ''
as $$
declare
    v_phone text;
begin
    -- Colapsa cualquier espacio en blanco (tabs, saltos) a uno solo y recorta los extremos.
    new.first_name := btrim(regexp_replace(new.first_name, '\s+', ' ', 'g'));
    new.last_name  := btrim(regexp_replace(new.last_name, '\s+', ' ', 'g'));

    v_phone := public.normalize_bo_phone(new.phone);
    if v_phone is null then
        raise exception 'Celular inválido: debe tener 8 dígitos y empezar con 6 o 7'
            using errcode = '23514';
    end if;
    new.phone := v_phone;

    if tg_op = 'UPDATE' then
        new.created_at := old.created_at;
        new.updated_at := now();
    end if;
    return new;
end;
$$;

create trigger profiles_before_write
    before insert or update on public.profiles
    for each row execute function public.profiles_before_write();

-- Crea el perfil en el mismo INSERT de Supabase Auth (todo o nada: si el perfil es
-- inválido o el celular ya existe, el registro completo falla).
-- La app envía en options.data: first_name, last_name, phone, account_type.
create function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_meta  jsonb := coalesce(new.raw_user_meta_data, '{}'::jsonb);
    v_type  text  := coalesce(nullif(v_meta ->> 'account_type', ''), 'usuario');
    v_phone text  := public.normalize_bo_phone(v_meta ->> 'phone');
begin
    -- 'admin' nunca se elige al registrarse: se asigna a mano en la BD.
    if v_type not in ('usuario', 'negocio') then
        raise exception 'Tipo de cuenta no permitido al registrarse: %', v_type
            using errcode = '22023';
    end if;

    if v_phone is null then
        raise exception 'Celular inválido: debe tener 8 dígitos y empezar con 6 o 7'
            using errcode = '23514';
    end if;

    -- El email técnico debe corresponder al celular: así el UNIQUE de Auth y el de
    -- profiles.phone protegen lo mismo y nadie registra un número ajeno con otro email.
    if lower(new.email) is distinct from public.phone_auth_email(v_phone) then
        raise exception 'El email técnico no corresponde al celular'
            using errcode = '22023';
    end if;

    insert into public.profiles (id, account_type, first_name, last_name, phone)
    values (new.id, v_type::public.account_type, v_meta ->> 'first_name', v_meta ->> 'last_name', v_phone);

    return new;
end;
$$;

create trigger on_auth_user_created
    after insert on auth.users
    for each row execute function public.handle_new_user();

-- ¿El usuario de la sesión es admin? SECURITY DEFINER para usarla en políticas sin recursión de RLS.
create function public.is_admin()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1 from public.profiles p
        where p.id = auth.uid() and p.account_type = 'admin'
    )
$$;

-- -----------------------------------------------------------------------------
-- 4. RLS y permisos de profiles
-- -----------------------------------------------------------------------------
alter table public.profiles enable row level security;

create policy "profiles: ver el propio"
    on public.profiles for select
    to authenticated
    using (id = (select auth.uid()));

create policy "profiles: el admin ve todos"
    on public.profiles for select
    to authenticated
    using ((select public.is_admin()));

create policy "profiles: editar el propio"
    on public.profiles for update
    to authenticated
    using (id = (select auth.uid()))
    with check (id = (select auth.uid()));

-- Sin INSERT/DELETE desde la app (los hace el trigger / el borrado de Auth).
-- Solo nombre y apellido son editables: celular y tipo de cuenta no.
revoke all on public.profiles from anon, authenticated;
grant select on public.profiles to authenticated;
grant update (first_name, last_name) on public.profiles to authenticated;

-- -----------------------------------------------------------------------------
-- 5. Zona de servicio (D-007). Círculo configurable; se puede cambiar por un polígono.
-- -----------------------------------------------------------------------------
-- Distancia en km entre dos puntos (haversine, radio medio terrestre).
create function public.distance_km(
    p_lat1 double precision, p_lng1 double precision,
    p_lat2 double precision, p_lng2 double precision
)
returns double precision
language sql
immutable
set search_path = ''
as $$
    select 2 * 6371.0088 * asin(sqrt(
        power(sin(radians(p_lat2 - p_lat1) / 2), 2)
        + cos(radians(p_lat1)) * cos(radians(p_lat2)) * power(sin(radians(p_lng2 - p_lng1) / 2), 2)
    ))
$$;

create function public.in_service_zone(p_lat double precision, p_lng double precision)
returns boolean
language sql
stable
set search_path = ''
as $$
    select coalesce(
        p_lat between -90 and 90
        and p_lng between -180 and 180
        and public.distance_km(
                public.config_numeric('service_zone_center_lat')::double precision,
                public.config_numeric('service_zone_center_lng')::double precision,
                p_lat, p_lng
            ) <= public.config_numeric('service_zone_radius_km')::double precision,
        false
    )
$$;

-- -----------------------------------------------------------------------------
-- 6. Permisos de funciones
-- -----------------------------------------------------------------------------
-- Las funciones de trigger no se llaman desde la API.
revoke execute on function public.handle_new_user() from public, anon, authenticated;
revoke execute on function public.profiles_before_write() from public, anon, authenticated;
revoke execute on function public.is_admin() from public, anon;
grant execute on function public.is_admin() to authenticated;
