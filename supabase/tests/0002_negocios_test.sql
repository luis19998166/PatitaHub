-- =============================================================================
-- Tests de 0002_negocios.sql (requiere 0001). Mismo formato que 0001: transacción con
-- ROLLBACK, corre en el SQL Editor de Supabase o en local con run_local.ps1.
-- =============================================================================
begin;

-- Usuarios: u = usuario común, n1 y n2 = cuentas de negocio, adm = admin.
insert into auth.users (id, email, raw_user_meta_data) values
    ('00000000-0000-0000-0000-0000000000a1', '59170000101@phone.patitahub.app',
     '{"first_name":"Ana","last_name":"Usuaria","phone":"70000101","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000000b1', '59170000102@phone.patitahub.app',
     '{"first_name":"Vet","last_name":"Uno","phone":"70000102","account_type":"negocio"}'),
    ('00000000-0000-0000-0000-0000000000b2', '59170000103@phone.patitahub.app',
     '{"first_name":"Tienda","last_name":"Dos","phone":"70000103","account_type":"negocio"}'),
    ('00000000-0000-0000-0000-0000000000c1', '59170000104@phone.patitahub.app',
     '{"first_name":"Admin","last_name":"Test","phone":"70000104","account_type":"usuario"}');
update public.profiles set account_type = 'admin' where id = '00000000-0000-0000-0000-0000000000c1';

-- -----------------------------------------------------------------------------
-- 1. El negocio n1 se registra
-- -----------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000000b1","role":"authenticated"}';

do $$
declare
    b public.businesses;
begin
    insert into public.businesses (owner_id, name, type, lat, lng)
    values ('00000000-0000-0000-0000-0000000000b1', '  Veterinaria   Central ', 'veterinaria', -17.7840, -63.1820)
    returning * into b;
    assert b.status = 'pendiente', 'FALLO: un negocio nuevo debe quedar pendiente';
    assert b.name = 'Veterinaria Central', 'FALLO: nombre no limpiado: ' || b.name;
    assert b.pro_until is null, 'FALLO: un negocio nuevo no puede tener Pro';

    -- Un negocio por cuenta
    begin
        insert into public.businesses (owner_id, name, type, lat, lng)
        values ('00000000-0000-0000-0000-0000000000b1', 'Otra sucursal', 'tienda', -17.78, -63.18);
        raise exception 'FALLO: se permitió un segundo negocio en la misma cuenta';
    exception when unique_violation then null;
    end;

    -- No puede elegir su estado ni su Pro
    begin
        insert into public.businesses (owner_id, name, type, lat, lng, status)
        values ('00000000-0000-0000-0000-0000000000b1', 'X', 'tienda', -17.78, -63.18, 'verificado');
        raise exception 'FALLO: pudo insertar con status';
    exception when insufficient_privilege then null;
    end;
    begin
        update public.businesses set status = 'verificado' where owner_id = '00000000-0000-0000-0000-0000000000b1';
        raise exception 'FALLO: pudo auto-verificarse';
    exception when insufficient_privilege then null;
    end;
    begin
        update public.businesses set pro_until = now() + interval '1 year'
        where owner_id = '00000000-0000-0000-0000-0000000000b1';
        raise exception 'FALLO: pudo activarse el Pro';
    exception when insufficient_privilege then null;
    end;

    -- Datos Pro sin Pro: rechazado
    begin
        update public.businesses set description = 'La mejor'
        where owner_id = '00000000-0000-0000-0000-0000000000b1';
        raise exception 'FALLO: guardó datos Pro sin tener Pro';
    exception when insufficient_privilege then null;
    end;

    -- Stock sin Pro: rechazado
    begin
        insert into public.products (business_id, name, price_bs) values (b.id, 'Collar', 30);
        raise exception 'FALLO: cargó stock sin Pro';
    exception when insufficient_privilege then null;
    end;

    -- No puede llamar funciones de admin
    begin
        perform public.admin_review_business(b.id, 'verificado');
        raise exception 'FALLO: un negocio usó admin_review_business';
    exception when insufficient_privilege then null;
    end;
end $$;

-- -----------------------------------------------------------------------------
-- 2. Casos rechazados al registrar
-- -----------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000000b2","role":"authenticated"}';
do $$
begin
    -- Fuera de la zona (~31 km al norte)
    begin
        insert into public.businesses (owner_id, name, type, lat, lng)
        values ('00000000-0000-0000-0000-0000000000b2', 'Tienda Lejos', 'tienda', -17.50, -63.18);
        raise exception 'FALLO: aceptó un negocio fuera de la zona';
    exception when check_violation then 
        assert sqlerrm like '%zona de servicio%', 'FALLO: rechazo por otro motivo: ' || sqlerrm;
    end;

    -- A nombre de otra cuenta (RLS)
    begin
        insert into public.businesses (owner_id, name, type, lat, lng)
        values ('00000000-0000-0000-0000-0000000000a1', 'Ajeno', 'tienda', -17.78, -63.18);
        raise exception 'FALLO: creó un negocio a nombre de otro';
    exception when insufficient_privilege then null;
    end;
end $$;

set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000000a1","role":"authenticated"}';
do $$
declare
    n int;
begin
    -- Una cuenta de usuario no puede tener negocio
    begin
        insert into public.businesses (owner_id, name, type, lat, lng)
        values ('00000000-0000-0000-0000-0000000000a1', 'Mi tienda', 'tienda', -17.78, -63.18);
        raise exception 'FALLO: un usuario común registró un negocio';
    exception when insufficient_privilege then null;
    end;

    -- No ve negocios ajenos en la tabla, ni pendientes en el mapa
    select count(*) into n from public.businesses;
    assert n = 0, 'FALLO: el usuario ve ' || n || ' negocios en la tabla';
    select count(*) into n from public.businesses_near(-17.78357, -63.18214, 3);
    assert n = 0, 'FALLO: un negocio pendiente aparece en el mapa';
end $$;

-- -----------------------------------------------------------------------------
-- 3. El admin verifica y activa el Pro
-- -----------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000000c1","role":"authenticated"}';
do $$
declare
    v_id uuid;
    b    public.businesses;
begin
    select id into v_id from public.businesses where owner_id = '00000000-0000-0000-0000-0000000000b1';
    assert v_id is not null, 'FALLO: el admin no ve el negocio pendiente';

    begin
        perform public.admin_review_business(v_id, 'rechazado', '  ');
        raise exception 'FALLO: rechazó sin motivo';
    exception when invalid_parameter_value then null;
    end;

    b := public.admin_review_business(v_id, 'rechazado', 'No encontramos el local');
    assert b.status = 'rechazado' and b.rejection_reason = 'No encontramos el local', 'FALLO: rechazo';

    b := public.admin_review_business(v_id, 'verificado');
    assert b.status = 'verificado' and b.rejection_reason is null and b.verified_at is not null,
        'FALLO: verificación';

    begin
        perform public.admin_set_business_pro(v_id, now() - interval '1 day');
        raise exception 'FALLO: aceptó un Pro con fecha pasada';
    exception when invalid_parameter_value then null;
    end;

    b := public.admin_set_business_pro(v_id, now() + interval '30 days');
    assert public.pro_active(b.pro_until), 'FALLO: Pro no activado';
end $$;

-- -----------------------------------------------------------------------------
-- 4. Con Pro, n1 personaliza y carga stock
-- -----------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000000b1","role":"authenticated"}';
do $$
declare
    b public.businesses;
begin
    update public.businesses set
        contact_phone = '7000 0105',
        description   = ' Atención 24 h ',
        accent_color  = 'verde',
        facebook_url  = 'https://facebook.com/vetcentral',
        logo_key      = 'logo/00000000-0000-0000-0000-0000000000b1/11111111-1111-1111-1111-111111111111.jpg'
    where owner_id = '00000000-0000-0000-0000-0000000000b1'
    returning * into b;
    assert b.contact_phone = '+59170000105', 'FALLO: teléfono no normalizado';
    assert b.description = 'Atención 24 h', 'FALLO: descripción no limpiada';
    assert b.status = 'verificado', 'FALLO: editar datos Pro no debe pedir re-verificación';

    begin
        update public.businesses set accent_color = 'fucsia' where id = b.id;
        raise exception 'FALLO: aceptó un color fuera de la paleta';
    exception when check_violation then null;
    end;
    begin
        update public.businesses set facebook_url = 'https://evil.com/x' where id = b.id;
        raise exception 'FALLO: aceptó un enlace que no es de Facebook';
    exception when check_violation then null;
    end;
    begin
        update public.businesses
        set cover_key = 'cover/00000000-0000-0000-0000-0000000000b2/11111111-1111-1111-1111-111111111111.jpg'
        where id = b.id;
        raise exception 'FALLO: aceptó una foto de otro usuario';
    exception when insufficient_privilege then null;
    end;
    begin
        update public.businesses set contact_phone = '123' where id = b.id;
        raise exception 'FALLO: aceptó un teléfono inválido';
    exception when check_violation then null;
    end;

    insert into public.products (business_id, name, brand, price_bs)
    values (b.id, 'Alimento  Adulto 3 kg', 'DogChow', 85.50);
    insert into public.products (business_id, name, price_bs, available)
    values (b.id, 'Collar', 30, false);

    begin
        insert into public.products (business_id, name, price_bs) values (b.id, 'Gratis', -1);
        raise exception 'FALLO: aceptó un precio negativo';
    exception when check_violation then null;
    end;
end $$;

-- n2 no puede tocar el stock de n1
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000000b2","role":"authenticated"}';
do $$
declare
    v_id uuid;
    n    int;
begin
    select id into v_id from public.businesses_near(-17.78357, -63.18214, 3) limit 1;
    begin
        insert into public.products (business_id, name, price_bs) values (v_id, 'Intruso', 1);
        raise exception 'FALLO: cargó stock en un negocio ajeno';
    exception when insufficient_privilege then null;
    end;
    update public.products set price_bs = 0;
    get diagnostics n = row_count;
    assert n = 0, 'FALLO: editó productos ajenos';
    delete from public.products;
    get diagnostics n = row_count;
    assert n = 0, 'FALLO: borró productos ajenos';
end $$;

-- -----------------------------------------------------------------------------
-- 5. Lo que ve un usuario común
-- -----------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000000a1","role":"authenticated"}';
do $$
declare
    v_id uuid;
    r    record;
    n    int;
begin
    select count(*) into n from public.businesses_near(-17.78357, -63.18214, 3);
    assert n = 1, 'FALLO: el negocio verificado no aparece en el mapa (' || n || ')';

    -- Radio recortado al mínimo de 1 km: el negocio está a ~0,07 km
    select count(*) into n from public.businesses_near(-17.78357, -63.18214, 0.01);
    assert n = 1, 'FALLO: el radio no se recortó al mínimo';
    -- Lejos: a ~31 km no aparece aunque se pida un radio enorme (máx. 15 km)
    select count(*) into n from public.businesses_near(-17.50, -63.18, 500);
    assert n = 0, 'FALLO: el radio no se recortó al máximo';

    select id into v_id from public.businesses_near(-17.78357, -63.18214, 3);
    select * into r from public.business_public(v_id);
    assert r.is_pro and r.contact_phone = '+59170000105' and r.accent_color = 'verde',
        'FALLO: la ficha Pro no muestra sus datos';

    select count(*) into n from public.business_products_public(v_id);
    assert n = 2, 'FALLO: el stock público tiene ' || n || ' productos';

    -- Pero no lee la tabla de productos directamente
    select count(*) into n from public.products;
    assert n = 0, 'FALLO: el usuario lee la tabla de productos';
end $$;

-- -----------------------------------------------------------------------------
-- 6. Mover el negocio exige re-verificación (D-024)
-- -----------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000000b1","role":"authenticated"}';
do $$
declare
    b public.businesses;
begin
    update public.businesses set lat = -17.7900
    where owner_id = '00000000-0000-0000-0000-0000000000b1'
    returning * into b;
    assert b.status = 'pendiente' and b.verified_at is null, 'FALLO: mover el negocio no lo volvió a pendiente';
end $$;

set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000000a1","role":"authenticated"}';
do $$
declare
    n int;
begin
    select count(*) into n from public.businesses_near(-17.78357, -63.18214, 3);
    assert n = 0, 'FALLO: un negocio movido sigue en el mapa sin re-verificar';
end $$;

-- -----------------------------------------------------------------------------
-- 7. Sin Pro: los datos Pro se ocultan y el stock se bloquea
-- -----------------------------------------------------------------------------
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000000c1","role":"authenticated"}';
do $$
declare
    v_id uuid;
begin
    select id into v_id from public.businesses where owner_id = '00000000-0000-0000-0000-0000000000b1';
    perform public.admin_review_business(v_id, 'verificado');
    perform public.admin_set_business_pro(v_id, null);
end $$;

set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000000a1","role":"authenticated"}';
do $$
declare
    v_id uuid;
    r    record;
    n    int;
begin
    select id into v_id from public.businesses_near(-17.78357, -63.18214, 3);
    select * into r from public.business_public(v_id);
    assert not r.is_pro and r.contact_phone is null and r.description is null and r.logo_key is null,
        'FALLO: sin Pro se muestran datos Pro';
    select count(*) into n from public.business_products_public(v_id);
    assert n = 0, 'FALLO: sin Pro se muestra el stock';
end $$;

set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000000b1","role":"authenticated"}';
do $$
declare
    v_id uuid;
    n    int;
begin
    select id into v_id from public.businesses where owner_id = '00000000-0000-0000-0000-0000000000b1';
    begin
        insert into public.products (business_id, name, price_bs) values (v_id, 'Nuevo', 10);
        raise exception 'FALLO: cargó stock con el Pro vencido';
    exception when insufficient_privilege then null;
    end;
    begin
        update public.businesses set description = 'Otra' where id = v_id;
        raise exception 'FALLO: editó datos Pro con el Pro vencido';
    exception when insufficient_privilege then null;
    end;
    -- Quitar datos Pro y borrar productos sí se puede
    update public.businesses set description = null where id = v_id;
    delete from public.products where business_id = v_id;
    get diagnostics n = row_count;
    assert n = 2, 'FALLO: no pudo borrar su stock sin Pro';
end $$;

-- -----------------------------------------------------------------------------
-- 8. Anónimo: nada
-- -----------------------------------------------------------------------------
reset role;
set local role anon;
set local request.jwt.claims = '{"role":"anon"}';
do $$
begin
    begin
        perform public.businesses_near(-17.78357, -63.18214, 3);
        raise exception 'FALLO: anon consultó el mapa';
    exception when insufficient_privilege then null;
    end;
    begin
        perform 1 from public.businesses;
        raise exception 'FALLO: anon leyó la tabla de negocios';
    exception when insufficient_privilege then null;
    end;
end $$;

reset role;
select 'OK · 0002_negocios: todos los tests pasaron' as resultado;
rollback;
