-- =============================================================================
-- 0006 · Reportes y moderación (Fase 10).
-- Requiere 0001 a 0004 (posts, sightings, businesses).
-- Spec 5.6: cualquier usuario reporta una publicación, un avistamiento o un negocio, con motivo. Con
-- `report_hide_threshold` (3) reportes de usuarios distintos el contenido se oculta solo hasta que el
-- admin lo revise (D-012). Spec 5.7: el admin restaura u oculta definitivamente (D-029).
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Tipos y tabla
-- -----------------------------------------------------------------------------
create type public.report_target as enum ('publicacion', 'avistamiento', 'negocio');

create type public.report_reason as enum ('falso', 'inapropiado', 'spam', 'ya_resuelto', 'otro');

-- 'restaurado' = el admin lo volvió a mostrar; 'oculto' = lo dejó oculto.
create type public.report_resolution as enum ('restaurado', 'oculto');

create table public.reports (
    id           bigint generated always as identity primary key,
    target_type  public.report_target not null,
    target_id    uuid not null,
    reporter_id  uuid not null references public.profiles (id) on delete cascade,
    reason       public.report_reason not null,
    detail       text check (char_length(detail) <= 300),
    created_at   timestamptz not null default now(),
    resolved_at  timestamptz,
    resolved_by  uuid references public.profiles (id) on delete set null,
    resolution   public.report_resolution,
    check ((resolved_at is null) = (resolution is null))
);

-- Cada usuario cuenta una sola vez por contenido mientras el reporte esté pendiente (D-012).
-- Después de que el admin resuelve, puede volver a reportar (cuenta para una revisión nueva).
create unique index reports_one_pending_per_user
    on public.reports (target_type, target_id, reporter_id) where resolved_at is null;

create index reports_pending_idx on public.reports (target_type, target_id) where resolved_at is null;

comment on table public.reports is
    'Reportes de contenido (spec 5.6). Se crean con report_content; los resuelve el admin.';

alter table public.reports enable row level security;

create policy "reports: ver los propios"
    on public.reports for select to authenticated
    using (reporter_id = (select auth.uid()));

create policy "reports: el admin ve todos"
    on public.reports for select to authenticated
    using ((select public.is_admin()));

revoke all on public.reports from anon, authenticated;
grant select on public.reports to authenticated;

-- -----------------------------------------------------------------------------
-- 2. Negocios ocultables por moderación (posts usa status 'oculta'; sightings ya tiene hidden)
-- -----------------------------------------------------------------------------
alter table public.businesses
    add column hidden boolean not null default false;

comment on column public.businesses.hidden is
    'Oculto por moderación (D-012). Solo lo cambian report_content y admin_resolve_reports.';

-- Las funciones públicas de 0002 pasan a excluir los ocultos (mismo cuerpo + "not b.hidden").
create or replace function public.businesses_near(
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
      and not b.hidden
      and auth.uid() is not null
      and b.lat between p_lat - r.km / 111.0 and p_lat + r.km / 111.0
      and b.lng between p_lng - r.km / (111.0 * greatest(cos(radians(p_lat)), 0.01))
                    and p_lng + r.km / (111.0 * greatest(cos(radians(p_lat)), 0.01))
      and public.distance_km(p_lat, p_lng, b.lat, b.lng) <= r.km
    order by public.distance_km(p_lat, p_lng, b.lat, b.lng)
    limit 300
$$;

create or replace function public.business_public(p_business_id uuid)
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
      and not b.hidden
      and auth.uid() is not null
$$;

create or replace function public.business_products_public(p_business_id uuid)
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
      and not b.hidden
      and public.pro_active(b.pro_until)
      and auth.uid() is not null
    order by pr.available desc, pr.name
$$;

-- -----------------------------------------------------------------------------
-- 3. Funciones internas
-- -----------------------------------------------------------------------------
-- Dueño del contenido, o null si no existe.
create function public.report_target_owner(p_target public.report_target, p_target_id uuid)
returns uuid
language sql
stable
security definer
set search_path = ''
as $$
    select case p_target
        when 'publicacion'  then (select owner_id  from public.posts      where id = p_target_id)
        when 'avistamiento' then (select author_id from public.sightings  where id = p_target_id)
        when 'negocio'      then (select owner_id  from public.businesses where id = p_target_id)
    end
$$;

-- ¿Lo ve hoy el público? Solo eso se puede reportar.
create function public.report_target_visible(p_target public.report_target, p_target_id uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select coalesce(case p_target
        when 'publicacion' then (
            select public.post_is_live(p.status, p.expires_at) from public.posts p where p.id = p_target_id)
        when 'avistamiento' then (
            select not s.hidden and public.post_is_live(p.status, p.expires_at)
            from public.sightings s join public.posts p on p.id = s.post_id where s.id = p_target_id)
        when 'negocio' then (
            select b.status = 'verificado' and not b.hidden from public.businesses b where b.id = p_target_id)
    end, false)
$$;

-- Oculta o vuelve a mostrar el contenido.
create function public.set_report_target_hidden(p_target public.report_target, p_target_id uuid, p_hidden boolean)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
    if p_target = 'publicacion' then
        update public.posts set status = case when p_hidden then 'oculta' else 'activa' end::public.post_status
        where id = p_target_id
          and status = case when p_hidden then 'activa' else 'oculta' end::public.post_status;
    elsif p_target = 'avistamiento' then
        update public.sightings set hidden = p_hidden where id = p_target_id;
    else
        update public.businesses set hidden = p_hidden where id = p_target_id;
    end if;
end;
$$;

-- -----------------------------------------------------------------------------
-- 4. Funciones de la app
-- -----------------------------------------------------------------------------
-- Reportar. Devuelve true si es un reporte nuevo, false si ya lo había reportado (sin error).
-- Con el umbral de reportes pendientes de usuarios distintos, el contenido se oculta solo.
create function public.report_content(
    p_target    public.report_target,
    p_target_id uuid,
    p_reason    public.report_reason,
    p_detail    text default null
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_uid   uuid := auth.uid();
    v_owner uuid;
    v_count integer;
begin
    if v_uid is null then
        raise exception 'Hace falta iniciar sesión' using errcode = '42501';
    end if;

    v_owner := public.report_target_owner(p_target, p_target_id);
    if v_owner is null or not public.report_target_visible(p_target, p_target_id) then
        raise exception 'Contenido no encontrado' using errcode = 'P0002';
    end if;
    if v_owner = v_uid then
        raise exception 'No podés reportar tu propio contenido' using errcode = '42501';
    end if;

    -- Serializa los reportes de un mismo contenido: dos a la vez no se saltean el umbral.
    perform pg_advisory_xact_lock(hashtextextended(p_target::text || p_target_id::text, 0));

    insert into public.reports (target_type, target_id, reporter_id, reason, detail)
    values (p_target, p_target_id, v_uid, p_reason, public.clean_text(p_detail))
    on conflict (target_type, target_id, reporter_id) where resolved_at is null do nothing;
    if not found then
        return false;
    end if;

    select count(distinct reporter_id) into v_count
    from public.reports
    where target_type = p_target and target_id = p_target_id and resolved_at is null;

    if v_count >= public.config_numeric('report_hide_threshold')::integer then
        perform public.set_report_target_hidden(p_target, p_target_id, true);
    end if;
    return true;
end;
$$;

-- Bandeja del admin: contenido con reportes pendientes, primero lo oculto y lo más reportado.
create function public.admin_reports()
returns table (
    target_type    public.report_target,
    target_id      uuid,
    title          text,
    photo_key      text,
    owner_name     text,
    owner_phone    text,
    is_hidden      boolean,
    report_count   integer,
    reasons        public.report_reason[],
    details        text[],
    last_report_at timestamptz
)
language sql
stable
security definer
set search_path = ''
as $$
    with pending as (
        select r.target_type, r.target_id,
               count(distinct r.reporter_id)::integer as n,
               array_agg(r.reason order by r.created_at desc) as reasons,
               array_remove(array_agg(r.detail order by r.created_at desc), null) as details,
               max(r.created_at) as last_at
        from public.reports r
        where r.resolved_at is null
        group by r.target_type, r.target_id
    )
    select pe.target_type, pe.target_id, c.title, c.photo_key, pr.first_name || ' ' || pr.last_name, pr.phone,
           c.hidden, pe.n, pe.reasons, pe.details, pe.last_at
    from pending pe
    cross join lateral (
        select coalesce(p.pet_name, 'Mascota en adopción') as title, p.photo_key, p.owner_id as owner_id,
               p.status = 'oculta' as hidden
        from public.posts p where pe.target_type = 'publicacion' and p.id = pe.target_id
        union all
        select 'Avistamiento de ' || coalesce(p.pet_name, 'una mascota'), s.photo_key, s.author_id, s.hidden
        from public.sightings s join public.posts p on p.id = s.post_id
        where pe.target_type = 'avistamiento' and s.id = pe.target_id
        union all
        select b.name, b.logo_key, b.owner_id, b.hidden
        from public.businesses b where pe.target_type = 'negocio' and b.id = pe.target_id
    ) c
    join public.profiles pr on pr.id = c.owner_id
    where public.is_admin()
    order by c.hidden desc, pe.n desc, pe.last_at desc
$$;

-- El admin resuelve: p_hide = true lo deja oculto; false lo restaura. Cierra los reportes pendientes.
-- Devuelve cuántos reportes cerró.
create function public.admin_resolve_reports(
    p_target    public.report_target,
    p_target_id uuid,
    p_hide      boolean
)
returns integer
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_count integer;
begin
    if not public.is_admin() then
        raise exception 'Solo el admin' using errcode = '42501';
    end if;
    if public.report_target_owner(p_target, p_target_id) is null then
        raise exception 'Contenido no encontrado' using errcode = 'P0002';
    end if;

    perform public.set_report_target_hidden(p_target, p_target_id, p_hide);

    update public.reports
    set resolved_at = now(),
        resolved_by = auth.uid(),
        resolution  = case when p_hide then 'oculto' else 'restaurado' end::public.report_resolution
    where target_type = p_target and target_id = p_target_id and resolved_at is null;
    get diagnostics v_count = row_count;
    return v_count;
end;
$$;

-- -----------------------------------------------------------------------------
-- 5. Permisos de funciones
-- -----------------------------------------------------------------------------
revoke execute on function public.report_target_owner(public.report_target, uuid) from public, anon, authenticated;
revoke execute on function public.report_target_visible(public.report_target, uuid) from public, anon, authenticated;
revoke execute on function public.set_report_target_hidden(public.report_target, uuid, boolean)
    from public, anon, authenticated;
revoke execute on function public.report_content(public.report_target, uuid, public.report_reason, text)
    from public, anon;
revoke execute on function public.admin_reports() from public, anon;
revoke execute on function public.admin_resolve_reports(public.report_target, uuid, boolean) from public, anon;

grant execute on function public.report_content(public.report_target, uuid, public.report_reason, text)
    to authenticated;
grant execute on function public.admin_reports() to authenticated;
grant execute on function public.admin_resolve_reports(public.report_target, uuid, boolean) to authenticated;
