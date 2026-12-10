-- =============================================================================
-- Tests de 0001_nucleo.sql
-- Se puede correr en el SQL Editor de Supabase (todo va en una transacción con
-- ROLLBACK: no deja datos) o en local con supabase/tests/run_local.ps1.
-- Si un test falla, la ejecución se corta con el mensaje "FALLO: ...".
-- =============================================================================
begin;

-- -----------------------------------------------------------------------------
-- 1. normalize_bo_phone
-- -----------------------------------------------------------------------------
do $$
begin
    assert public.normalize_bo_phone('71234567')         = '+59171234567', 'FALLO: 8 dígitos';
    assert public.normalize_bo_phone('61234567')         = '+59161234567', 'FALLO: empieza con 6';
    assert public.normalize_bo_phone(' 7123 4567 ')      = '+59171234567', 'FALLO: con espacios';
    assert public.normalize_bo_phone('712-345-67')       = '+59171234567', 'FALLO: con guiones';
    assert public.normalize_bo_phone('+59171234567')     = '+59171234567', 'FALLO: con +591';
    assert public.normalize_bo_phone('+591 7123 4567')   = '+59171234567', 'FALLO: +591 con espacios';
    assert public.normalize_bo_phone('59171234567')      = '+59171234567', 'FALLO: 591 sin +';
    assert public.normalize_bo_phone('0059171234567')    = '+59171234567', 'FALLO: 00591';

    assert public.normalize_bo_phone('51234567')      is null, 'FALLO: no empieza con 6/7';
    assert public.normalize_bo_phone('7123456')       is null, 'FALLO: 7 dígitos';
    assert public.normalize_bo_phone('712345678')     is null, 'FALLO: 9 dígitos';
    assert public.normalize_bo_phone('+5471234567')   is null, 'FALLO: otro país';
    assert public.normalize_bo_phone('+71234567')     is null, 'FALLO: + sin 591';
    assert public.normalize_bo_phone('7123abcd')      is null, 'FALLO: letras';
    assert public.normalize_bo_phone('')              is null, 'FALLO: vacío';
    assert public.normalize_bo_phone(null)            is null, 'FALLO: null';

    assert public.phone_auth_email('+59171234567') = '59171234567@phone.patitahub.app',
        'FALLO: email técnico';
end $$;

-- -----------------------------------------------------------------------------
-- 2. Registro: el trigger crea el perfil normalizado
-- -----------------------------------------------------------------------------
insert into auth.users (id, email, raw_user_meta_data) values
    ('00000000-0000-0000-0000-00000000000a', '59171234567@phone.patitahub.app',
     '{"first_name":"\t Ana \n María ","last_name":"Pérez","phone":"7123 4567","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-00000000000b', '59161234567@phone.patitahub.app',
     '{"first_name":"Veterinaria","last_name":"Central","phone":"+591 61234567","account_type":"negocio"}'),
    ('00000000-0000-0000-0000-00000000000c', '59177777777@phone.patitahub.app',
     '{"first_name":"Admin","last_name":"PatitaHub","phone":"77777777"}');

do $$
declare
    p public.profiles;
begin
    select * into p from public.profiles where id = '00000000-0000-0000-0000-00000000000a';
    assert p.phone = '+59171234567', 'FALLO: celular no normalizado';
    assert p.first_name = 'Ana María', 'FALLO: nombre no limpiado: ' || p.first_name;
    assert p.account_type = 'usuario', 'FALLO: tipo usuario';

    select * into p from public.profiles where id = '00000000-0000-0000-0000-00000000000b';
    assert p.account_type = 'negocio', 'FALLO: tipo negocio';

    select * into p from public.profiles where id = '00000000-0000-0000-0000-00000000000c';
    assert p.account_type = 'usuario', 'FALLO: sin account_type debe ser usuario';
end $$;

-- -----------------------------------------------------------------------------
-- 3. Registro: casos rechazados
-- -----------------------------------------------------------------------------
do $$
begin
    -- Mismo número escrito distinto -> mismo email técnico -> rechazado.
    begin
        insert into auth.users (id, email, raw_user_meta_data) values
            (gen_random_uuid(), '59171234567@phone.patitahub.app',
             '{"first_name":"Otra","last_name":"Persona","phone":"+591 712-34567"}');
        raise exception 'FALLO: se permitió registrar un celular duplicado';
    exception when unique_violation then null;
    end;

    begin
        insert into auth.users (id, email, raw_user_meta_data) values
            (gen_random_uuid(), '59151234567@phone.patitahub.app',
             '{"first_name":"Ana","last_name":"Pérez","phone":"51234567"}');
        raise exception 'FALLO: se permitió un celular inválido';
    exception when check_violation then null;
    end;

    begin
        insert into auth.users (id, email, raw_user_meta_data) values
            (gen_random_uuid(), '59170000001@phone.patitahub.app',
             '{"first_name":"Ana","last_name":"Pérez","phone":"70000001","account_type":"admin"}');
        raise exception 'FALLO: se permitió registrarse como admin';
    exception when invalid_parameter_value then null;
    end;

    begin
        insert into auth.users (id, email, raw_user_meta_data) values
            (gen_random_uuid(), '59170000002@phone.patitahub.app',
             '{"first_name":"Ana","last_name":"Pérez","phone":"70000003"}');
        raise exception 'FALLO: se permitió un email que no corresponde al celular';
    exception when invalid_parameter_value then null;
    end;

    begin
        insert into auth.users (id, email, raw_user_meta_data) values
            (gen_random_uuid(), '59170000004@phone.patitahub.app',
             '{"first_name":"A","last_name":"Pérez","phone":"70000004"}');
        raise exception 'FALLO: se permitió un nombre de 1 letra';
    exception when check_violation then null;
    end;

    begin
        insert into auth.users (id, email, raw_user_meta_data) values
            (gen_random_uuid(), '59170000005@phone.patitahub.app',
             jsonb_build_object('first_name', repeat('a', 51), 'last_name', 'Pérez', 'phone', '70000005'));
        raise exception 'FALLO: se permitió un nombre de 51 letras';
    exception when check_violation then null;
    end;

    begin
        insert into auth.users (id, email, raw_user_meta_data) values
            (gen_random_uuid(), '59170000006@phone.patitahub.app', '{"last_name":"Pérez","phone":"70000006"}');
        raise exception 'FALLO: se permitió registrarse sin nombre';
    exception when not_null_violation then null;
    end;

    assert (select count(*) from public.profiles) = 3, 'FALLO: quedaron perfiles de registros fallidos';
end $$;

-- UNIQUE de profiles.phone por sí solo: un perfil existente no puede pasar a usar
-- el celular de otro (aunque se escriba distinto).
insert into auth.users (id, email, raw_user_meta_data) values
    ('00000000-0000-0000-0000-00000000000d', '59170000099@phone.patitahub.app',
     '{"first_name":"Otra","last_name":"Persona","phone":"70000099"}');

do $$
begin
    begin
        update public.profiles set phone = '+591 7123-4567'
        where id = '00000000-0000-0000-0000-00000000000d';
        raise exception 'FALLO: profiles.phone permitió un duplicado';
    exception when unique_violation then null;
    end;
end $$;

-- -----------------------------------------------------------------------------
-- 4. RLS como usuario A (usuario común)
-- -----------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-00000000000a","role":"authenticated"}';

do $$
declare
    n int;
begin
    select count(*) into n from public.profiles;
    assert n = 1, 'FALLO: el usuario ve ' || n || ' perfiles (debe ver solo el suyo)';

    assert not public.is_admin(), 'FALLO: usuario común detectado como admin';

    update public.profiles set first_name = 'Anita' where id = '00000000-0000-0000-0000-00000000000a';
    get diagnostics n = row_count;
    assert n = 1, 'FALLO: no pudo editar su propio nombre';

    update public.profiles set first_name = 'Hackeado' where id = '00000000-0000-0000-0000-00000000000b';
    get diagnostics n = row_count;
    assert n = 0, 'FALLO: editó el perfil de otro usuario';

    begin
        update public.profiles set phone = '+59170000009' where id = '00000000-0000-0000-0000-00000000000a';
        raise exception 'FALLO: pudo cambiar su celular';
    exception when insufficient_privilege then null;
    end;

    begin
        update public.profiles set account_type = 'admin' where id = '00000000-0000-0000-0000-00000000000a';
        raise exception 'FALLO: pudo hacerse admin';
    exception when insufficient_privilege then null;
    end;

    begin
        insert into public.profiles (id, first_name, last_name, phone)
        values (gen_random_uuid(), 'Falso', 'Perfil', '70000010');
        raise exception 'FALLO: pudo insertar un perfil';
    exception when insufficient_privilege then null;
    end;

    begin
        delete from public.profiles where id = '00000000-0000-0000-0000-00000000000a';
        raise exception 'FALLO: pudo borrar un perfil';
    exception when insufficient_privilege then null;
    end;

    select count(*) into n from public.app_config;
    assert n > 0, 'FALLO: no puede leer app_config';

    begin
        update public.app_config set value = '0' where key = 'lost_pet_cost_credits';
        raise exception 'FALLO: pudo modificar app_config';
    exception when insufficient_privilege then null;
    end;
end $$;

reset role;

-- -----------------------------------------------------------------------------
-- 5. RLS como anónimo
-- -----------------------------------------------------------------------------
set local role anon;
set local request.jwt.claims = '{"role":"anon"}';

do $$
declare
    n int;
begin
    begin
        select count(*) into n from public.profiles;
        raise exception 'FALLO: un anónimo puede leer perfiles';
    exception when insufficient_privilege then null;
    end;

    select count(*) into n from public.app_config;
    assert n > 0, 'FALLO: un anónimo no puede leer app_config';
end $$;

reset role;

-- -----------------------------------------------------------------------------
-- 6. Admin (asignado a mano)
-- -----------------------------------------------------------------------------
update public.profiles set account_type = 'admin' where id = '00000000-0000-0000-0000-00000000000c';

set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-00000000000c","role":"authenticated"}';

do $$
declare
    n int;
begin
    assert public.is_admin(), 'FALLO: is_admin() no reconoce al admin';
    select count(*) into n from public.profiles;
    assert n = 4, 'FALLO: el admin ve ' || n || ' perfiles (debe ver los 4)';
end $$;

reset role;

-- -----------------------------------------------------------------------------
-- 7. Configuración y zona de servicio
-- -----------------------------------------------------------------------------
do $$
begin
    assert public.config_numeric('free_pet_limit') = 2, 'FALLO: free_pet_limit';
    assert public.config_numeric('service_zone_radius_km') = 9, 'FALLO: radio de zona';

    begin
        perform public.config_numeric('no_existe');
        raise exception 'FALLO: config_numeric aceptó una clave inexistente';
    exception when no_data_found then null;
    end;

    assert abs(public.distance_km(-17.78357, -63.18214, -17.71163, -63.18214) - 8.0) < 0.05,
        'FALLO: distancia de ~8 km';

    assert public.in_service_zone(-17.78357, -63.18214),     'FALLO: el centro está en la zona';
    assert public.in_service_zone(-17.71163, -63.18214),     'FALLO: 8 km al norte está en la zona';
    assert not public.in_service_zone(-17.96, -63.18214),    'FALLO: ~20 km al sur está fuera';
    assert not public.in_service_zone(-16.5, -68.15),        'FALLO: La Paz está fuera';
    assert not public.in_service_zone(null, -63.18),         'FALLO: null debe ser false';
    assert not public.in_service_zone(-117.0, -63.18),       'FALLO: latitud imposible';
end $$;

select 'OK · 0001_nucleo: todos los tests pasaron' as resultado;
rollback;
