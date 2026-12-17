-- =============================================================================
-- Tests de 0008_admin_resumen.sql (requiere 0001–0007). Transacción con ROLLBACK.
-- =============================================================================
begin;

insert into auth.users (id, email, raw_user_meta_data) values
    ('00000000-0000-0000-0000-0000000008c1', '59170000803@phone.patitahub.app',
     '{"first_name":"Admin","last_name":"Resumen","phone":"70000803","account_type":"usuario"}');
update public.profiles set account_type = 'admin' where id = '00000000-0000-0000-0000-0000000008c1';

-- La base remota puede tener datos: se comparan diferencias contra este punto de partida.
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000008c1","role":"authenticated"}';
select set_config('test.antes', public.admin_dashboard()::text, true);
reset role;

insert into auth.users (id, email, raw_user_meta_data) values
    ('00000000-0000-0000-0000-0000000008a1', '59170000801@phone.patitahub.app',
     '{"first_name":"Rosaura","last_name":"Quiroga","phone":"70000801","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000008b1', '59160000802@phone.patitahub.app',
     '{"first_name":"Dueño","last_name":"Tienda","phone":"60000802","account_type":"negocio"}');
insert into public.businesses (owner_id, name, type, lat, lng)
values ('00000000-0000-0000-0000-0000000008b1', 'Forrajería Zapallar', 'tienda', -17.78, -63.18);
insert into public.pets (owner_id, name, species) values ('00000000-0000-0000-0000-0000000008a1', 'Pancho', 'perro');
select public.grant_credits('00000000-0000-0000-0000-0000000008a1', 5, 'asignacion_admin', null, null);

-- 1. Un usuario común no lo ve
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000008a1","role":"authenticated"}';
do $$
begin
    perform public.admin_dashboard();
    raise exception 'FALLO: un usuario vio el resumen';
exception when insufficient_privilege then null;
end $$;

-- 2. El admin ve los totales
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000008c1","role":"authenticated"}';
do $$
declare
    a json := current_setting('test.antes')::json;
    d json := public.admin_dashboard();
begin
    assert (d->>'users')::int = (a->>'users')::int + 1, 'FALLO: usuarios';
    assert (d->>'business_accounts')::int = (a->>'business_accounts')::int + 1, 'FALLO: cuentas negocio';
    assert (d->>'new_accounts_week')::int = (a->>'new_accounts_week')::int + 2, 'FALLO: cuentas nuevas';
    assert (d->>'businesses_pending')::int = (a->>'businesses_pending')::int + 1, 'FALLO: pendientes';
    assert (d->>'businesses_verified')::int = (a->>'businesses_verified')::int, 'FALLO: verificados';
    assert (d->>'pets')::int = (a->>'pets')::int + 1, 'FALLO: mascotas';
    assert (d->>'credits_in_circulation')::int = (a->>'credits_in_circulation')::int + 5, 'FALLO: créditos';
    assert d->'recent_credits'->0->>'user_name' = 'Rosaura Quiroga'
        and (d->'recent_credits'->0->>'amount')::int = 5, 'FALLO: último movimiento';
    assert json_array_length(d->'recent_credits') <= 5, 'FALLO: tope de movimientos';
end $$;

-- 3. Anónimo no puede
reset role;
set local role anon;
do $$
begin
    perform public.admin_dashboard();
    raise exception 'FALLO: anónimo vio el resumen';
exception when insufficient_privilege then null;
end $$;

reset role;
select 'OK · 0008_admin_resumen: todos los tests pasaron' as resultado;
rollback;
