-- =============================================================================
-- 0007 · Panel admin: lista y búsqueda de usuarios (spec 5.7, D-033)
-- =============================================================================
-- El admin ve todas las cuentas registradas con su saldo y un resumen de actividad, y las busca por
-- nombre, apellido o celular (completo o parcial) para asignarles créditos con admin_adjust_credits.

create function public.admin_list_users(p_query text default null, p_limit integer default 200)
returns table (
    id              uuid,
    first_name      text,
    last_name       text,
    phone           text,
    account_type    public.account_type,
    credits         integer,
    created_at      timestamptz,
    business_name   text,
    business_status public.business_status,
    pets            integer,
    active_posts    integer
)
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
    v_text   text := nullif(btrim(coalesce(p_query, '')), '');
    v_digits text := nullif(regexp_replace(coalesce(p_query, ''), '\D', '', 'g'), '');
begin
    if not public.is_admin() then
        raise exception 'Solo un admin puede ver los usuarios' using errcode = '42501';
    end if;
    -- "+591 7…" o "591…": se busca sin el prefijo del país.
    if v_digits is not null and length(v_digits) > 8 and v_digits like '591%' then
        v_digits := substr(v_digits, 4);
    end if;

    return query
        select p.id, p.first_name, p.last_name, p.phone, p.account_type, p.credits, p.created_at,
               b.name, b.status,
               (select count(*)::integer from public.pets pe where pe.owner_id = p.id),
               (select count(*)::integer from public.posts po
                 where po.owner_id = p.id and public.post_is_live(po.status, po.expires_at))
        from public.profiles p
        left join public.businesses b on b.owner_id = p.id
        where v_text is null
           or (p.first_name || ' ' || p.last_name) ilike '%' || v_text || '%'
           or b.name ilike '%' || v_text || '%'
           or (v_digits is not null and length(v_digits) >= 3 and p.phone like '%' || v_digits || '%')
        order by p.created_at desc
        limit least(greatest(coalesce(p_limit, 200), 1), 500);
end;
$$;

revoke execute on function public.admin_list_users(text, integer) from public, anon;
grant execute on function public.admin_list_users(text, integer) to authenticated;
