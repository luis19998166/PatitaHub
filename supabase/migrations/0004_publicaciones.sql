-- =============================================================================
-- 0004 · Publicaciones (Fase 8): mascotas perdidas, adopción y avistamientos.
-- Requiere 0001, 0002 (clean_text, media_key_owner) y 0003 (spend_credits).
-- Spec 5.3: publicar cuesta créditos (se cobra en la misma función que crea, D-026), foto obligatoria,
-- todo punto dentro de la zona de servicio, vencen a los 30 días (D-027).
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Tipos
-- -----------------------------------------------------------------------------
create type public.post_kind as enum ('perdida', 'adopcion');

-- 'resuelta' = encontrada (perdida) o adoptada (adopción). 'vencida' no se guarda: se calcula
-- con expires_at (D-027). 'oculta' la usa la moderación (Fase 10).
create type public.post_status as enum ('activa', 'resuelta', 'oculta');

create type public.species as enum ('perro', 'gato', 'otro');

-- -----------------------------------------------------------------------------
-- 2. Publicaciones
-- -----------------------------------------------------------------------------
create table public.posts (
    id           uuid primary key default gen_random_uuid(),
    owner_id     uuid not null references public.profiles (id) on delete cascade,
    kind         public.post_kind not null,
    species      public.species not null,
    pet_name     text check (char_length(pet_name) between 1 and 40),
    description  text check (char_length(description) <= 500),
    photo_key    text not null,
    lat          double precision not null,
    lng          double precision not null,
    -- Perdida: cuándo se perdió (obligatorio). Adopción: motivo (obligatorio) y edad aproximada.
    lost_at      timestamptz,
    reason       text check (char_length(reason) between 3 and 300),
    approx_age   text check (char_length(approx_age) <= 30),
    status       public.post_status not null default 'activa',
    resolved_at  timestamptz,
    expires_at   timestamptz not null,
    created_at   timestamptz not null default now(),
    updated_at   timestamptz not null default now(),

    check (kind <> 'perdida' or (pet_name is not null and lost_at is not null and reason is null and approx_age is null)),
    check (kind <> 'adopcion' or (reason is not null and lost_at is null)),
    check (status <> 'resuelta' or resolved_at is not null)
);

create index posts_owner_idx on public.posts (owner_id, created_at desc);
create index posts_active_lat_lng_idx on public.posts (lat, lng) where status = 'activa';

comment on table public.posts is
    'Mascotas perdidas y en adopción (spec 5.3). Se crean solo con create_post, que cobra los créditos.';

-- ¿Se muestra a todos? Activa y sin vencer.
create function public.post_is_live(p_status public.post_status, p_expires_at timestamptz)
returns boolean
language sql
stable
set search_path = ''
as $$
    select p_status = 'activa' and p_expires_at > now()
$$;

create function public.posts_before_write()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
    new.pet_name    := public.clean_text(new.pet_name);
    new.description := public.clean_text(new.description);
    new.reason      := public.clean_text(new.reason);
    new.approx_age  := public.clean_text(new.approx_age);

    if not public.in_service_zone(new.lat, new.lng) then
        raise exception 'La ubicación está fuera de la zona de servicio'
            using errcode = '23514', hint = 'zona_servicio';
    end if;

    if public.media_key_owner(new.photo_key,
           case new.kind when 'perdida' then 'lost' else 'adoption' end) is distinct from new.owner_id then
        raise exception 'La foto no es válida o no es tuya' using errcode = '42501';
    end if;

    if new.lost_at is not null and new.lost_at > now() + interval '10 minutes' then
        raise exception 'La fecha de pérdida no puede ser futura' using errcode = '23514';
    end if;

    if tg_op = 'INSERT' then
        new.status      := 'activa';
        new.resolved_at := null;
        new.created_at  := now();
        new.expires_at  := now() + make_interval(days => public.config_numeric('post_expiry_days')::integer);
    else
        -- Lo que no se puede cambiar después de publicar
        new.id         := old.id;
        new.owner_id   := old.owner_id;
        new.kind       := old.kind;
        new.created_at := old.created_at;
        new.expires_at := old.expires_at;
    end if;
    new.updated_at := now();
    return new;
end;
$$;

create trigger posts_before_write
    before insert or update on public.posts
    for each row execute function public.posts_before_write();

alter table public.posts enable row level security;

create policy "posts: ver las propias"
    on public.posts for select
    to authenticated
    using (owner_id = (select auth.uid()));

create policy "posts: el admin ve todas"
    on public.posts for select
    to authenticated
    using ((select public.is_admin()));

-- Nadie escribe directo: crear (con cobro), cerrar y avistar van por funciones.
revoke all on public.posts from anon, authenticated;
grant select on public.posts to authenticated;

-- -----------------------------------------------------------------------------
-- 3. Avistamientos (gratis, de cualquier usuario, solo sobre perdidas vigentes)
-- -----------------------------------------------------------------------------
create table public.sightings (
    id          uuid primary key default gen_random_uuid(),
    post_id     uuid not null references public.posts (id) on delete cascade,
    author_id   uuid not null references public.profiles (id) on delete cascade,
    photo_key   text not null,
    lat         double precision not null,
    lng         double precision not null,
    seen_at     timestamptz not null,
    comment     text check (char_length(comment) <= 300),
    hidden      boolean not null default false,   -- moderación (Fase 10)
    created_at  timestamptz not null default now()
);

create index sightings_post_idx on public.sightings (post_id, seen_at desc);

comment on table public.sightings is
    'Avistamientos de una mascota perdida. El dueño de la publicación los ve en su mapa (spec 5.3).';

create function public.sightings_before_write()
returns trigger
language plpgsql
set search_path = ''
as $$
declare
    v_post public.posts;
begin
    new.comment := public.clean_text(new.comment);

    select * into v_post from public.posts where id = new.post_id;
    if not found then
        raise exception 'La publicación no existe' using errcode = 'P0002';
    end if;
    if v_post.kind <> 'perdida' or not public.post_is_live(v_post.status, v_post.expires_at) then
        raise exception 'Solo se avistan mascotas perdidas con la publicación vigente'
            using errcode = '22023', hint = 'publicacion_cerrada';
    end if;

    if not public.in_service_zone(new.lat, new.lng) then
        raise exception 'La ubicación está fuera de la zona de servicio'
            using errcode = '23514', hint = 'zona_servicio';
    end if;
    if public.media_key_owner(new.photo_key, 'sighting') is distinct from new.author_id then
        raise exception 'La foto no es válida o no es tuya' using errcode = '42501';
    end if;
    if new.seen_at > now() + interval '10 minutes' then
        raise exception 'La fecha del avistamiento no puede ser futura' using errcode = '23514';
    end if;
    if new.seen_at < v_post.lost_at - interval '1 day' then
        raise exception 'El avistamiento es anterior a la pérdida' using errcode = '23514';
    end if;

    new.created_at := now();
    return new;
end;
$$;

create trigger sightings_before_insert
    before insert on public.sightings
    for each row execute function public.sightings_before_write();

alter table public.sightings enable row level security;

create policy "sightings: el autor ve los suyos"
    on public.sightings for select
    to authenticated
    using (author_id = (select auth.uid()));

create policy "sightings: el admin ve todos"
    on public.sightings for select
    to authenticated
    using ((select public.is_admin()));

revoke all on public.sightings from anon, authenticated;
grant select on public.sightings to authenticated;

-- -----------------------------------------------------------------------------
-- 4. Funciones de la app
-- -----------------------------------------------------------------------------
-- Publica y cobra en una sola transacción: si falta saldo, no queda nada publicado (D-026).
create function public.create_post(
    p_kind        public.post_kind,
    p_species     public.species,
    p_photo_key   text,
    p_lat         double precision,
    p_lng         double precision,
    p_pet_name    text default null,
    p_description text default null,
    p_lost_at     timestamptz default null,
    p_reason      text default null,
    p_approx_age  text default null
)
returns public.posts
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_uid  uuid := auth.uid();
    v_type public.account_type;
    v_row  public.posts;
    v_cost integer;
begin
    select account_type into v_type from public.profiles where id = v_uid;
    if v_type is null then
        raise exception 'Hace falta iniciar sesión' using errcode = '42501';
    end if;
    if v_type = 'negocio' then
        raise exception 'Las cuentas de negocio no publican mascotas' using errcode = '42501';
    end if;

    insert into public.posts
        (owner_id, kind, species, photo_key, lat, lng, pet_name, description, lost_at, reason, approx_age)
    values
        (v_uid, p_kind, p_species, p_photo_key, p_lat, p_lng, p_pet_name, p_description,
         case when p_kind = 'perdida' then p_lost_at end,
         case when p_kind = 'adopcion' then p_reason end,
         case when p_kind = 'adopcion' then p_approx_age end)
    returning * into v_row;

    v_cost := public.config_numeric(
        case p_kind when 'perdida' then 'lost_pet_cost_credits' else 'adoption_cost_credits' end)::integer;
    if v_cost > 0 then
        perform public.spend_credits(
            v_uid, v_cost,
            case p_kind when 'perdida' then 'mascota_perdida' else 'adopcion' end::public.credit_reason,
            v_row.id);
    end if;
    return v_row;
end;
$$;

-- El dueño la marca encontrada / adoptada. Solo desde 'activa' (una vencida también se puede cerrar).
create function public.resolve_post(p_post_id uuid)
returns public.posts
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_row public.posts;
begin
    update public.posts set status = 'resuelta', resolved_at = now()
    where id = p_post_id and owner_id = auth.uid() and status = 'activa'
    returning * into v_row;
    if not found then
        if exists (select 1 from public.posts where id = p_post_id and owner_id = auth.uid()) then
            raise exception 'La publicación ya está cerrada' using errcode = '22023', hint = 'publicacion_cerrada';
        end if;
        raise exception 'Publicación no encontrada' using errcode = 'P0002';
    end if;
    return v_row;
end;
$$;

create function public.create_sighting(
    p_post_id   uuid,
    p_photo_key text,
    p_lat       double precision,
    p_lng       double precision,
    p_seen_at   timestamptz,
    p_comment   text default null
)
returns public.sightings
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_row public.sightings;
begin
    if auth.uid() is null then
        raise exception 'Hace falta iniciar sesión' using errcode = '42501';
    end if;
    insert into public.sightings (post_id, author_id, photo_key, lat, lng, seen_at, comment)
    values (p_post_id, auth.uid(), p_photo_key, p_lat, p_lng, p_seen_at, p_comment)
    returning * into v_row;
    return v_row;
end;
$$;

-- Publicaciones vigentes en el radio (mapa y lista "Encuentra").
create function public.posts_near(
    p_lat       double precision,
    p_lng       double precision,
    p_radius_km double precision,
    p_kind      public.post_kind default null
)
returns table (
    id         uuid,
    kind       public.post_kind,
    species    public.species,
    pet_name   text,
    photo_key  text,
    lat        double precision,
    lng        double precision,
    lost_at    timestamptz,
    created_at timestamptz,
    distance_km double precision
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
    select p.id, p.kind, p.species, p.pet_name, p.photo_key, p.lat, p.lng, p.lost_at, p.created_at,
           public.distance_km(p_lat, p_lng, p.lat, p.lng)
    from public.posts p, r
    where auth.uid() is not null
      and p.status = 'activa' and p.expires_at > now()
      and (p_kind is null or p.kind = p_kind)
      and p.lat between p_lat - r.km / 111.0 and p_lat + r.km / 111.0
      and p.lng between p_lng - r.km / (111.0 * greatest(cos(radians(p_lat)), 0.01))
                    and p_lng + r.km / (111.0 * greatest(cos(radians(p_lat)), 0.01))
      and public.distance_km(p_lat, p_lng, p.lat, p.lng) <= r.km
    order by p.created_at desc
    limit 300
$$;

-- Ficha de una publicación. Vigente: la ve cualquier usuario con sesión. Cerrada, vencida u oculta:
-- solo el dueño y el admin. Incluye el contacto del dueño (spec 5.3: WhatsApp / llamada).
create function public.post_public(p_post_id uuid)
returns table (
    id           uuid,
    kind         public.post_kind,
    species      public.species,
    pet_name     text,
    description  text,
    photo_key    text,
    lat          double precision,
    lng          double precision,
    lost_at      timestamptz,
    reason       text,
    approx_age   text,
    status       text,               -- activa | resuelta | vencida | oculta
    created_at   timestamptz,
    expires_at   timestamptz,
    resolved_at  timestamptz,
    owner_name   text,
    owner_phone  text,
    is_mine      boolean
)
language sql
stable
security definer
set search_path = ''
as $$
    select p.id, p.kind, p.species, p.pet_name, p.description, p.photo_key, p.lat, p.lng, p.lost_at,
           p.reason, p.approx_age,
           case when p.status = 'activa' and p.expires_at <= now() then 'vencida' else p.status::text end,
           p.created_at, p.expires_at, p.resolved_at,
           pr.first_name, pr.phone, p.owner_id = auth.uid()
    from public.posts p
    join public.profiles pr on pr.id = p.owner_id
    where p.id = p_post_id
      and auth.uid() is not null
      and (public.post_is_live(p.status, p.expires_at) or p.owner_id = auth.uid() or public.is_admin())
$$;

-- Avistamientos de una publicación: el dueño (y el admin) ve todos, con el contacto de quien avisó;
-- cualquier otro ve solo los suyos.
create function public.post_sightings(p_post_id uuid)
returns table (
    id           uuid,
    photo_key    text,
    lat          double precision,
    lng          double precision,
    seen_at      timestamptz,
    comment      text,
    author_name  text,
    author_phone text,
    is_mine      boolean,
    created_at   timestamptz
)
language sql
stable
security definer
set search_path = ''
as $$
    select s.id, s.photo_key, s.lat, s.lng, s.seen_at, s.comment,
           pr.first_name, pr.phone, s.author_id = auth.uid(), s.created_at
    from public.sightings s
    join public.posts p on p.id = s.post_id
    join public.profiles pr on pr.id = s.author_id
    where s.post_id = p_post_id
      and auth.uid() is not null
      and not s.hidden
      and (p.owner_id = auth.uid() or s.author_id = auth.uid() or public.is_admin())
    order by s.seen_at desc
$$;

-- -----------------------------------------------------------------------------
-- 5. Permisos de funciones
-- -----------------------------------------------------------------------------
revoke execute on function public.posts_before_write() from public, anon, authenticated;
revoke execute on function public.sightings_before_write() from public, anon, authenticated;

revoke execute on function public.create_post(public.post_kind, public.species, text, double precision,
    double precision, text, text, timestamptz, text, text) from public, anon;
revoke execute on function public.resolve_post(uuid) from public, anon;
revoke execute on function public.create_sighting(uuid, text, double precision, double precision,
    timestamptz, text) from public, anon;
revoke execute on function public.posts_near(double precision, double precision, double precision,
    public.post_kind) from public, anon;
revoke execute on function public.post_public(uuid) from public, anon;
revoke execute on function public.post_sightings(uuid) from public, anon;

grant execute on function public.create_post(public.post_kind, public.species, text, double precision,
    double precision, text, text, timestamptz, text, text) to authenticated;
grant execute on function public.resolve_post(uuid) to authenticated;
grant execute on function public.create_sighting(uuid, text, double precision, double precision,
    timestamptz, text) to authenticated;
grant execute on function public.posts_near(double precision, double precision, double precision,
    public.post_kind) to authenticated;
grant execute on function public.post_public(uuid) to authenticated;
grant execute on function public.post_sightings(uuid) to authenticated;
