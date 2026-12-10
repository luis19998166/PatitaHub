-- =============================================================================
-- Tests de 0007_admin_usuarios.sql (requiere 0001–0006). Transacción con ROLLBACK.
-- =============================================================================
begin;

insert into auth.users (id, email, raw_user_meta_data) values
    ('00000000-0000-0000-0000-0000000007a1', '59170000701@phone.patitahub.app',
     '{"first_name":"Rosaura","last_name":"Quiroga","phone":"70000701","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000007b1', '59160000702@phone.patitahub.app',
     '{"first_name":"Dueño","last_name":"Tienda","phone":"60000702","account_type":"negocio"}'),
    ('00000000-0000-0000-0000-0000000007c1', '59170000703@phone.patitahub.app',
     '{"first_name":"Admin","last_name":"Lista","phone":"70000703","account_type":"usuario"}');
update public.profiles set account_type = 'admin' where id = '00000000-0000-0000-0000-0000000007c1';
insert into public.businesses (owner_id, name, type, lat, lng)
values ('00000000-0000-0000-0000-0000000007b1', 'Forrajería Zapallar', 'tienda', -17.78, -63.18);
select public.grant_credits('00000000-0000-0000-0000-0000000007a1', 5, 'asignacion_admin', null, null);

-- 1. Un usuario común no puede listar
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000007a1","role":"authenticated"}';
do $$
begin
    perform * from public.admin_list_users();
    raise exception 'FALLO: un usuario listó las cuentas';
exception when insufficient_privilege then null;
end $$;

-- 2. El admin lista y busca
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000007c1","role":"authenticated"}';
do $$
declare
    r record;
begin
    assert (select count(*) from public.admin_list_users() where id::text like '00000000-0000-0000-0000-0000000007%') = 3,
        'FALLO: el admin no ve todas las cuentas';

    select * into r from public.admin_list_users('rosaura') where id = '00000000-0000-0000-0000-0000000007a1';
    assert r.credits = 5 and r.account_type = 'usuario' and r.pets = 0 and r.active_posts = 0, 'FALLO: datos de la cuenta';
    assert (select count(*) from public.admin_list_users('QUIROGA')) >= 1, 'FALLO: búsqueda por apellido sin mayúsculas';
    assert (select count(*) from public.admin_list_users('rosaura quiroga')) >= 1, 'FALLO: búsqueda por nombre completo';

    -- Celular parcial, completo y con prefijo
    assert exists (select 1 from public.admin_list_users('00701') where id = '00000000-0000-0000-0000-0000000007a1'),
        'FALLO: búsqueda por celular parcial';
    assert exists (select 1 from public.admin_list_users('+591 7000 0701') where id = '00000000-0000-0000-0000-0000000007a1'),
        'FALLO: búsqueda con +591';

    -- Por nombre del negocio, con su estado
    select * into r from public.admin_list_users('zapallar');
    assert r.id = '00000000-0000-0000-0000-0000000007b1' and r.business_name = 'Forrajería Zapallar'
        and r.business_status = 'pendiente', 'FALLO: búsqueda por negocio';

    assert not exists (select 1 from public.admin_list_users('nadie-se-llama-asi')), 'FALLO: búsqueda sin resultados';
    assert (select count(*) from public.admin_list_users(null, 1)) = 1, 'FALLO: límite';
end $$;

-- 3. Anónimo no puede
reset role;
set local role anon;
do $$
begin
    perform * from public.admin_list_users();
    raise exception 'FALLO: anónimo listó las cuentas';
exception when insufficient_privilege then null;
end $$;

reset role;
select 'OK · 0007_admin_usuarios: todos los tests pasaron' as resultado;
rollback;
