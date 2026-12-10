-- =============================================================================
-- 0002 · Negocios (Fase 6): perfil gratis, verificación por admin, plan Pro y stock.
-- Decisiones: D-023 (lectura pública por funciones), D-024 (re-verificación al mover el negocio).
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Tipos
-- -----------------------------------------------------------------------------
create type public.business_type   as enum ('veterinaria', 'tienda');
create type public.business_status as enum ('pendiente', 'verificado', 'rechazado');

-- -----------------------------------------------------------------------------
-- 2. Ayudas
-- -----------------------------------------------------------------------------
-- ¿Pro vigente? (pro_until en el futuro)
create function public.pro_active(p_pro_until timestamptz)
returns boolean
language sql
stable
set search_path = ''
as $$
    select p_pro_until is not null and p_pro_until > now()
$$;

-- Clave de foto del Worker (D-019): <tipo>/<uuid dueño>/<uuid>.<ext>. Devuelve el dueño o null.
create function public.media_key_owner(p_key text, p_kind text)
returns uuid
language sql
immutable
set search_path = ''
as $$
    select case
        when p_key ~ ('^' || p_kind || '/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/'
                      || '[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.(jpg|png|webp)$')
        then split_part(p_key, '/', 2)::uuid
    end
$$;

-- Texto opcional: colapsa espacios, recorta y convierte "" en null.
create function public.clean_text(p_text text)
returns text
language sql
immutable
set search_path = ''
as $$
    select nullif(btrim(regexp_replace(p_text, '[ \t]+', ' ', 'g')), '')
$$;

-- -----------------------------------------------------------------------------
-- 3. Negocios
-- -----------------------------------------------------------------------------
create table public.businesses (
    id               uuid primary key default gen_random_uuid(),
    -- Un negocio por cuenta de tipo 'negocio' (spec 3: el negocio usa su propio número).
    owner_id         uuid not null unique references public.profiles (id) on delete cascade,
    name             text not null check (char_length(name) between 2 and 80),
    type             public.business_type not null,
    lat              double precision not null check (lat between -90 and 90),
    lng              double precision not null check (lng between -180 and 180),

    -- Verificación (solo el admin la cambia, con admin_review_business)
    status           public.business_status not null default 'pendiente',
    rejection_reason text check (char_length(rejection_reason) <= 200),
    verified_at      timestamptz,

    -- Plan Pro (solo el admin lo cambia, con admin_set_business_pro)
    pro_until        timestamptz,

    -- Campos Pro: solo se pueden cambiar con el Pro vigente y solo se muestran con el Pro vigente.
    contact_phone    text check (contact_phone ~ '^\+591[67][0-9]{7}$'),
    description      text check (char_length(description) <= 500),
    opening_hours    text check (char_length(opening_hours) <= 200),
    accent_color     text check (accent_color in
                         ('naranja', 'verde', 'azul', 'violeta', 'rosa', 'rojo', 'turquesa', 'marron')),
    facebook_url     text check (char_length(facebook_url) <= 200
                         and facebook_url ~ '^https://(www\.|m\.|web\.)?facebook\.com/[^ ]+$'),
    instagram_url    text check (char_length(instagram_url) <= 200
                         and instagram_url ~ '^https://(www\.)?instagram\.com/[^ ]+$'),
    logo_key         text check (logo_key is null or public.media_key_owner(logo_key, 'logo') is not null),
    cover_key        text check (cover_key is null or public.media_key_owner(cover_key, 'cover') is not null),

    created_at       timestamptz not null default now(),
    updated_at       timestamptz not null default now(),

    check (status <> 'rechazado' or rejection_reason is not null)
);

create index businesses_status_idx on public.businesses (status);
create index businesses_lat_lng_idx on public.businesses (lat, lng);

comment on table public.businesses is
    'Veterinarias y tiendas. Solo aparecen en el mapa cuando el admin las verifica (spec 5.2).';

create function public.businesses_before_write()
returns trigger
language plpgsql
set search_path = ''
as $$
declare
    v_phone text;
begin
    -- Limpieza
    new.name          := btrim(regexp_replace(new.name, '\s+', ' ', 'g'));
    new.description   := public.clean_text(new.description);
    new.opening_hours := public.clean_text(new.opening_hours);
    new.facebook_url  := public.clean_text(new.facebook_url);
    new.instagram_url := public.clean_text(new.instagram_url);
    new.logo_key      := public.clean_text(new.logo_key);
    new.cover_key     := public.clean_text(new.cover_key);
    new.accent_color  := public.clean_text(new.accent_color);

    if public.clean_text(new.contact_phone) is null then
        new.contact_phone := null;
    else
        v_phone := public.normalize_bo_phone(new.contact_phone);
        if v_phone is null then
            raise exception 'Teléfono inválido: debe tener 8 dígitos y empezar con 6 o 7'
                using errcode = '23514';
        end if;
        new.contact_phone := v_phone;
    end if;

    -- Zona de servicio (spec 4): se valida acá, nunca solo en la app.
    if not public.in_service_zone(new.lat, new.lng) then
        raise exception 'La ubicación está fuera de la zona de servicio'
            using errcode = '23514', hint = 'zona_servicio';
    end if;

    -- Las fotos tienen que ser del dueño del negocio.
    if new.logo_key is not null and public.media_key_owner(new.logo_key, 'logo') <> new.owner_id
       or new.cover_key is not null and public.media_key_owner(new.cover_key, 'cover') <> new.owner_id then
        raise exception 'La foto no pertenece al dueño del negocio' using errcode = '42501';
    end if;

    if tg_op = 'INSERT' then
        if not exists (
            select 1 from public.profiles p
            where p.id = new.owner_id and p.account_type = 'negocio'
        ) then
            raise exception 'Solo una cuenta de negocio puede registrar un negocio'
                using errcode = '42501';
        end if;
        -- Todo negocio nuevo arranca pendiente y sin Pro, aunque se mande otra cosa.
        new.status           := 'pendiente';
        new.rejection_reason := null;
        new.verified_at      := null;
        new.pro_until        := null;
        new.created_at       := now();
        new.updated_at       := now();
        if num_nonnulls(new.contact_phone, new.description, new.opening_hours, new.accent_color,
                        new.facebook_url, new.instagram_url, new.logo_key, new.cover_key) > 0 then
            raise exception 'Los datos Pro requieren el plan Pro vigente'
                using errcode = '42501', hint = 'requiere_pro';
        end if;
        return new;
    end if;

    -- UPDATE
    new.owner_id   := old.owner_id;
    new.created_at := old.created_at;
    new.updated_at := now();

    -- Cambiar nombre, tipo o lugar exige volver a verificar (D-024).
    if (new.name, new.type, new.lat, new.lng) is distinct from (old.name, old.type, old.lat, old.lng)
       and old.status <> 'pendiente' then
        new.status           := 'pendiente';
        new.rejection_reason := null;
        new.verified_at      := null;
    end if;

    -- Los campos Pro solo se editan con el Pro vigente (quitarlos siempre se puede).
    if not public.pro_active(new.pro_until) and (
           (new.contact_phone is distinct from old.contact_phone and new.contact_phone is not null)
        or (new.description   is distinct from old.description   and new.description   is not null)
        or (new.opening_hours is distinct from old.opening_hours and new.opening_hours is not null)
        or (new.accent_color  is distinct from old.accent_color  and new.accent_color  is not null)
        or (new.facebook_url  is distinct from old.facebook_url  and new.facebook_url  is not null)
        or (new.instagram_url is distinct from old.instagram_url and new.instagram_url is not null)
        or (new.logo_key      is distinct from old.logo_key      and new.logo_key      is not null)
        or (new.cover_key     is distinct from old.cover_key     and new.cover_key     is not null)
    ) then
        raise exception 'Los datos Pro requieren el plan Pro vigente'
            using errcode = '42501', hint = 'requiere_pro';
    end if;

    return new;
end;
$$;

create trigger businesses_before_write
    before insert or update on public.businesses
    for each row execute function public.businesses_before_write();

alter table public.businesses enable row level security;

-- Lectura directa de la tabla: solo el dueño y el admin. El resto lee por las funciones públicas
-- de la sección 6, que ocultan lo que no corresponde (D-023).
create policy "businesses: ver el propio"
    on public.businesses for select to authenticated
    using (owner_id = (select auth.uid()));

create policy "businesses: el admin ve todos"
    on public.businesses for select to authenticated
    using ((select public.is_admin()));

create policy "businesses: crear el propio"
    on public.businesses for insert to authenticated
    with check (owner_id = (select auth.uid()));

create policy "businesses: editar el propio"
    on public.businesses for update to authenticated
    using (owner_id = (select auth.uid()))
    with check (owner_id = (select auth.uid()));

create policy "businesses: borrar el propio"
    on public.businesses for delete to authenticated
    using (owner_id = (select auth.uid()));

-- Estado, motivo, verificación y Pro no se tocan desde la app: solo con las funciones de admin.
revoke all on public.businesses from anon, authenticated;
grant select, delete on public.businesses to authenticated;
grant insert (owner_id, name, type, lat, lng) on public.businesses to authenticated;
grant update (name, type, lat, lng, contact_phone, description, opening_hours, accent_color,
              facebook_url, instagram_url, logo_key, cover_key) on public.businesses to authenticated;

-- -----------------------------------------------------------------------------
-- 4. Productos (stock, solo Pro)
-- -----------------------------------------------------------------------------
create table public.products (
    id          uuid primary key default gen_random_uuid(),
    business_id uuid not null references public.businesses (id) on delete cascade,
    name        text not null check (char_length(name) between 2 and 80),
    brand       text check (char_length(brand) between 1 and 60),
    price_bs    numeric(10, 2) not null check (price_bs >= 0 and price_bs <= 100000),
    photo_key   text check (photo_key is null or public.media_key_owner(photo_key, 'product') is not null),
    available   boolean not null default true,
    created_at  timestamptz not null default now(),
    updated_at  timestamptz not null default now()
);

create index products_business_idx on public.products (business_id, name);

create function public.products_before_write()
returns trigger
language plpgsql
set search_path = ''
as $$
declare
    v_owner     uuid;
    v_pro_until timestamptz;
begin
    new.name      := btrim(regexp_replace(new.name, '\s+', ' ', 'g'));
    new.brand     := public.clean_text(new.brand);
    new.photo_key := public.clean_text(new.photo_key);

    if tg_op = 'UPDATE' then
        new.business_id := old.business_id;
        new.created_at  := old.created_at;
    else
        new.created_at := now();
    end if;
    new.updated_at := now();

    select b.owner_id, b.pro_until into v_owner, v_pro_until
    from public.businesses b where b.id = new.business_id;

    -- El stock es una función Pro (spec 5.2).
    if not public.pro_active(v_pro_until) then
        raise exception 'El stock requiere el plan Pro vigente' using errcode = '42501', hint = 'requiere_pro';
    end if;

    if new.photo_key is not null and public.media_key_owner(new.photo_key, 'product') <> v_owner then
        raise exception 'La foto no pertenece al dueño del negocio' using errcode = '42501';
    end if;
    return new;
end;
$$;

create trigger products_before_write
    before insert or update on public.products
    for each row execute function public.products_before_write();

-- ¿El negocio es del usuario de la sesión? (SECURITY DEFINER: evita depender del RLS de businesses)
create function public.owns_business(p_business_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1 from public.businesses b
        where b.id = p_business_id and b.owner_id = auth.uid()
    )
$$;

alter table public.products enable row level security;

create policy "products: ver los propios"
    on public.products for select to authenticated
    using ((select public.owns_business(business_id)));

create policy "products: el admin ve todos"
    on public.products for select to authenticated
    using ((select public.is_admin()));

create policy "products: crear en el propio negocio"
    on public.products for insert to authenticated
    with check ((select public.owns_business(business_id)));

create policy "products: editar los propios"
    on public.products for update to authenticated
    using ((select public.owns_business(business_id)))
    with check ((select public.owns_business(business_id)));

-- Borrar siempre se puede (aunque se haya vencido el Pro).
create policy "products: borrar los propios"
    on public.products for delete to authenticated
    using ((select public.owns_business(business_id)));

revoke all on public.products from anon, authenticated;
grant select, delete on public.products to authenticated;
grant insert (business_id, name, brand, price_bs, photo_key, available) on public.products to authenticated;
grant update (name, brand, price_bs, photo_key, available) on public.products to authenticated;

-- -----------------------------------------------------------------------------
-- 5. Funciones del admin (spec 5.7)
-- -----------------------------------------------------------------------------
-- Verifica o rechaza un negocio. Rechazar exige motivo.
create function public.admin_review_business(
    p_business_id uuid,
    p_status      public.business_status,
    p_reason      text default null
)
returns public.businesses
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_reason text := public.clean_text(p_reason);
    v_row    public.businesses;
begin
    if not public.is_admin() then
        raise exception 'Solo un admin puede revisar negocios' using errcode = '42501';
    end if;
    if p_status = 'pendiente' then
        raise exception 'El estado debe ser verificado o rechazado' using errcode = '22023';
    end if;
    if p_status = 'rechazado' and (v_reason is null or char_length(v_reason) < 3) then
        raise exception 'Rechazar exige un motivo' using errcode = '22023', hint = 'falta_motivo';
    end if;

    update public.businesses set
        status           = p_status,
        rejection_reason = case when p_status = 'rechazado' then v_reason end,
        verified_at      = case when p_status = 'verificado' then now() end
    where id = p_business_id
    returning * into v_row;

    if v_row.id is null then
        raise exception 'Negocio no encontrado' using errcode = 'P0002';
    end if;
    return v_row;
end;
$$;

-- Activa el Pro hasta una fecha, o lo desactiva con null.
create function public.admin_set_business_pro(p_business_id uuid, p_until timestamptz)
returns public.businesses
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_row public.businesses;
begin
    if not public.is_admin() then
        raise exception 'Solo un admin puede cambiar el plan Pro' using errcode = '42501';
    end if;
    if p_until is not null and p_until <= now() then
        raise exception 'La fecha de vencimiento debe ser futura' using errcode = '22023';
    end if;

    update public.businesses set pro_until = p_until
    where id = p_business_id
    returning * into v_row;

    if v_row.id is null then
        raise exception 'Negocio no encontrado' using errcode = 'P0002';
    end if;
    return v_row;
end;
$$;

-- -----------------------------------------------------------------------------
-- 6. Lectura pública (D-023): solo negocios verificados; los datos Pro, solo con el Pro vigente.
-- -----------------------------------------------------------------------------
-- Negocios verificados dentro del radio (para el mapa). El radio se recorta a los límites de app_config.
create function public.businesses_near(
    p_lat       double precision,
    p_lng       double precision,
    p_radius_km double precision
)
returns table (
    id           uuid,
    name         text,
    type         public.business_type,
    lat          double precision,
    lng          double precision,
    is_pro       boolean,
    accent_color text,
    logo_key     text
)
language sql
stable
security definer
set search_path = ''
as $$
    with r as (
        select least(greatest(p_radius_km, public.config_numeric('search_radius_min_km')::double precision),
                     public.config_numeric('search_radius_max_km')::double precision) as km
    )
    select b.id, b.name, b.type, b.lat, b.lng,
           public.pro_active(b.pro_until),
           case when public.pro_active(b.pro_until) then b.accent_color end,
           case when public.pro_active(b.pro_until) then b.logo_key end
    from public.businesses b, r
    where b.status = 'verificado'
      and auth.uid() is not null
      -- Prefiltro por caja (usa el índice) y después la distancia exacta.
      and b.lat between p_lat - r.km / 111.0 and p_lat + r.km / 111.0
      and b.lng between p_lng - r.km / (111.0 * greatest(cos(radians(p_lat)), 0.01))
                    and p_lng + r.km / (111.0 * greatest(cos(radians(p_lat)), 0.01))
      and public.distance_km(p_lat, p_lng, b.lat, b.lng) <= r.km
    order by public.distance_km(p_lat, p_lng, b.lat, b.lng)
    limit 300
$$;

-- Ficha pública de un negocio verificado. Sin Pro vigente, los campos Pro vuelven en null.
create function public.business_public(p_business_id uuid)
returns table (
    id            uuid,
    name          text,
    type          public.business_type,
    lat           double precision,
    lng           double precision,
    is_pro        boolean,
    contact_phone text,
    description   text,
    opening_hours text,
    accent_color  text,
    facebook_url  text,
    instagram_url text,
    logo_key      text,
    cover_key     text
)
language sql
stable
security definer
set search_path = ''
as $$
    select b.id, b.name, b.type, b.lat, b.lng, p.pro,
           case when p.pro then b.contact_phone end,
           case when p.pro then b.description end,
           case when p.pro then b.opening_hours end,
           case when p.pro then b.accent_color end,
           case when p.pro then b.facebook_url end,
           case when p.pro then b.instagram_url end,
           case when p.pro then b.logo_key end,
           case when p.pro then b.cover_key end
    from public.businesses b
    cross join lateral (select public.pro_active(b.pro_until) as pro) p
    where b.id = p_business_id
      and b.status = 'verificado'
      and auth.uid() is not null
$$;

-- Stock público: solo de negocios verificados con Pro vigente.
create function public.business_products_public(p_business_id uuid)
returns table (
    id        uuid,
    name      text,
    brand     text,
    price_bs  numeric,
    photo_key text,
    available boolean
)
language sql
stable
security definer
set search_path = ''
as $$
    select pr.id, pr.name, pr.brand, pr.price_bs, pr.photo_key, pr.available
    from public.products pr
    join public.businesses b on b.id = pr.business_id
    where pr.business_id = p_business_id
      and b.status = 'verificado'
      and public.pro_active(b.pro_until)
      and auth.uid() is not null
    order by pr.available desc, pr.name
$$;

-- -----------------------------------------------------------------------------
-- 7. Permisos de funciones
-- -----------------------------------------------------------------------------
revoke execute on function public.businesses_before_write() from public, anon, authenticated;
revoke execute on function public.products_before_write() from public, anon, authenticated;
revoke execute on function public.owns_business(uuid) from public, anon;
revoke execute on function public.admin_review_business(uuid, public.business_status, text) from public, anon;
revoke execute on function public.admin_set_business_pro(uuid, timestamptz) from public, anon;
revoke execute on function public.businesses_near(double precision, double precision, double precision) from public, anon;
revoke execute on function public.business_public(uuid) from public, anon;
revoke execute on function public.business_products_public(uuid) from public, anon;

grant execute on function public.owns_business(uuid) to authenticated;
grant execute on function public.admin_review_business(uuid, public.business_status, text) to authenticated;
grant execute on function public.admin_set_business_pro(uuid, timestamptz) to authenticated;
grant execute on function public.businesses_near(double precision, double precision, double precision) to authenticated;
grant execute on function public.business_public(uuid) to authenticated;
grant execute on function public.business_products_public(uuid) to authenticated;
