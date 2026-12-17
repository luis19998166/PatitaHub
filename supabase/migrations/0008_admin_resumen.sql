-- =============================================================================
-- 0008 · Panel admin: resumen (spec 5.7, D-036)
-- =============================================================================
-- Un solo viaje a la base para la portada del panel: lo que hay que revisar, los totales y los
-- últimos movimientos de créditos (quién, cuánto y por qué).

create function public.admin_dashboard()
returns json
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
    if not public.is_admin() then
        raise exception 'Solo un admin puede ver el resumen' using errcode = '42501';
    end if;

    return json_build_object(
        'users', (select count(*) from public.profiles where account_type = 'usuario'),
        'business_accounts', (select count(*) from public.profiles where account_type = 'negocio'),
        'new_accounts_week', (select count(*) from public.profiles
                               where account_type <> 'admin' and created_at > now() - interval '7 days'),
        'businesses_pending', (select count(*) from public.businesses where status = 'pendiente'),
        'businesses_verified', (select count(*) from public.businesses where status = 'verificado'),
        'pro_active', (select count(*) from public.businesses where public.pro_active(pro_until)),
        'pro_expiring', (select count(*) from public.businesses
                          where public.pro_active(pro_until) and pro_until < now() + interval '7 days'),
        'lost_active', (select count(*) from public.posts
                         where kind = 'perdida' and public.post_is_live(status, expires_at)),
        'adoption_active', (select count(*) from public.posts
                             where kind = 'adopcion' and public.post_is_live(status, expires_at)),
        'pets', (select count(*) from public.pets),
        'reports_pending', (select count(distinct (target_type, target_id)) from public.reports
                             where resolved_at is null),
        'credits_in_circulation', (select coalesce(sum(credits), 0) from public.profiles),
        'recent_credits', (
            select coalesce(json_agg(m), '[]'::json) from (
                select t.id, p.first_name || ' ' || p.last_name as user_name, t.amount, t.reason, t.created_at
                from public.credit_transactions t
                join public.profiles p on p.id = t.user_id
                order by t.created_at desc, t.id desc
                limit 5
            ) m
        )
    );
end;
$$;

revoke execute on function public.admin_dashboard() from public, anon;
grant execute on function public.admin_dashboard() to authenticated;
