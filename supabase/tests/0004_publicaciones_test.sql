-- =============================================================================
-- Tests de 0004_publicaciones.sql (requiere 0001 a 0003). Transacción con ROLLBACK: corre en el
-- SQL Editor de Supabase o en local con run_local.ps1.
-- =============================================================================
begin;

-- Precios de antes de 0009 (D-037), para que este test siga probando lo suyo. Se deshace con el ROLLBACK.
update public.app_config set value = '1' where key = 'credit_min_topup';
update public.app_config set value = '2' where key = 'lost_pet_cost_credits';

-- u1 = dueña de las publicaciones, u2 = otro usuario, n1 = cuenta de negocio, adm = admin.
insert into auth.users (id, email, raw_user_meta_data) values
    ('00000000-0000-0000-0000-0000000004a1', '59170000401@phone.patitahub.app',
     '{"first_name":"Dueña","last_name":"Perrita","phone":"70000401","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000004a2', '59170000402@phone.patitahub.app',
     '{"first_name":"Vecino","last_name":"Atento","phone":"70000402","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000004b1', '59170000403@phone.patitahub.app',
     '{"first_name":"Vet","last_name":"Negocio","phone":"70000403","account_type":"negocio"}'),
    ('00000000-0000-0000-0000-0000000004c1', '59170000404@phone.patitahub.app',
     '{"first_name":"Admin","last_name":"Posts","phone":"70000404","account_type":"usuario"}');
update public.profiles set account_type = 'admin' where id = '00000000-0000-0000-0000-0000000004c1';

-- Claves de foto válidas (formato del Worker, D-019)
create temp table k (name text primary key, key text);
insert into k values
    ('lost_u1',     'lost/00000000-0000-0000-0000-0000000004a1/11111111-1111-1111-1111-111111111111.jpg'),
    ('adopt_u1',    'adoption/00000000-0000-0000-0000-0000000004a1/22222222-2222-2222-2222-222222222222.jpg'),
    ('lost_u2',     'lost/00000000-0000-0000-0000-0000000004a2/33333333-3333-3333-3333-333333333333.jpg'),
    ('sight_u2',    'sighting/00000000-0000-0000-0000-0000000004a2/44444444-4444-4444-4444-444444444444.jpg'),
    ('sight_u1',    'sighting/00000000-0000-0000-0000-0000000004a1/55555555-5555-5555-5555-555555555555.jpg'),
    ('lost_n1',     'lost/00000000-0000-0000-0000-0000000004b1/66666666-6666-6666-6666-666666666666.jpg');
grant select on k to authenticated, anon;

-- IDs que pasan de un bloque a otro
create temp table ids (name text primary key, id uuid);
grant select, insert, update on ids to authenticated;

-- -----------------------------------------------------------------------------
-- 1. Sin créditos no se publica, y no queda nada a medias
-- -----------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000004a1","role":"authenticated"}';
do $$
declare
    n integer;
    h text;
begin
    begin
        perform public.create_post('perdida', 'perro', (select key from k where name = 'lost_u1'),
            -17.7840, -63.1820, 'Firulais', null, now() - interval '2 hours');
        raise exception 'FALLO: publicó sin créditos';
    exception when raise_exception then
        get stacked diagnostics h = pg_exception_hint;
        assert h = 'creditos_insuficientes', 'FALLO: hint ' || coalesce(h, 'null');
    end;
    select count(*) into n from public.posts;
    assert n = 0, 'FALLO: quedó una publicación sin cobrar';
end $$;

-- El admin le carga 5 créditos (por la función real de la Fase 7)
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000004c1","role":"authenticated"}';
select public.admin_adjust_credits('00000000-0000-0000-0000-0000000004a1', 5, 'test 0004');

-- -----------------------------------------------------------------------------
-- 2. Publicar una perdida: cobra 2, vence a los 30 días, valida datos
-- -----------------------------------------------------------------------------
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000004a1","role":"authenticated"}';
do $$
declare
    p public.posts;
    v integer;
    t public.credit_transactions;
    h text;
begin
    p := public.create_post('perdida', 'perro', (select key from k where name = 'lost_u1'),
        -17.7840, -63.1820, '  Firulais  ', '  Collar   rojo ', now() - interval '2 hours',
        'esto se ignora', 'esto también');
    insert into ids values ('lost', p.id);
    assert p.status = 'activa', 'FALLO: debe quedar activa';
    assert p.pet_name = 'Firulais' and p.description = 'Collar rojo', 'FALLO: textos no limpiados';
    assert p.reason is null and p.approx_age is null, 'FALLO: guardó campos de adopción en una perdida';
    assert p.expires_at between now() + interval '29 days 23 hours' and now() + interval '30 days 1 hour',
        'FALLO: vencimiento a 30 días';

    select credits into v from public.profiles where id = '00000000-0000-0000-0000-0000000004a1';
    assert v = 3, 'FALLO: debía cobrar 2 (saldo 3), saldo ' || v;
    select * into t from public.credit_transactions order by id desc limit 1;
    assert t.amount = -2 and t.reason = 'mascota_perdida' and t.reference_id = p.id,
        'FALLO: movimiento del cobro';

    -- Fallos: no cobran
    begin
        perform public.create_post('perdida', 'perro', (select key from k where name = 'lost_u2'),
            -17.7840, -63.1820, 'Ajena', null, now());
        raise exception 'FALLO: usó la foto de otra persona';
    exception when insufficient_privilege then null;
    end;
    begin
        perform public.create_post('perdida', 'perro', (select key from k where name = 'adopt_u1'),
            -17.7840, -63.1820, 'Tipo', null, now());
        raise exception 'FALLO: aceptó una foto de adopción en una perdida';
    exception when insufficient_privilege then null;
    end;
    begin
        perform public.create_post('perdida', 'gato', (select key from k where name = 'lost_u1'),
            -17.30, -63.18, 'Lejos', null, now());
        raise exception 'FALLO: publicó fuera de la zona';
    exception when check_violation then
        get stacked diagnostics h = pg_exception_hint;
        assert h = 'zona_servicio', 'FALLO: hint de zona';
    end;
    begin
        perform public.create_post('perdida', 'gato', (select key from k where name = 'lost_u1'),
            -17.7840, -63.1820, 'Futuro', null, now() + interval '1 day');
        raise exception 'FALLO: aceptó fecha de pérdida futura';
    exception when check_violation then null;
    end;
    begin
        perform public.create_post('perdida', 'gato', (select key from k where name = 'lost_u1'),
            -17.7840, -63.1820, null, null, now());
        raise exception 'FALLO: perdida sin nombre';
    exception when check_violation then null;
    end;
    begin
        perform public.create_post('perdida', 'gato', (select key from k where name = 'lost_u1'),
            -17.7840, -63.1820, 'Sin fecha', null, null);
        raise exception 'FALLO: perdida sin fecha';
    exception when check_violation then null;
    end;
    begin
        perform public.create_post('adopcion', 'gato', (select key from k where name = 'adopt_u1'),
            -17.7840, -63.1820, null, null, null, null);
        raise exception 'FALLO: adopción sin motivo';
    exception when check_violation then null;
    end;
    select credits into v from public.profiles where id = '00000000-0000-0000-0000-0000000004a1';
    assert v = 3, 'FALLO: un intento fallido cobró, saldo ' || v;

    -- Adopción válida (nombre y edad opcionales)
    p := public.create_post('adopcion', 'gato', (select key from k where name = 'adopt_u1'),
        -17.7900, -63.1700, null, null, now(), 'Nos mudamos y no podemos llevarla', '2 años');
    insert into ids values ('adopt', p.id);
    assert p.lost_at is null, 'FALLO: guardó fecha de pérdida en una adopción';
    assert p.approx_age = '2 años', 'FALLO: edad aproximada';
    select credits into v from public.profiles where id = '00000000-0000-0000-0000-0000000004a1';
    assert v = 1, 'FALLO: la adopción debía cobrar 2, saldo ' || v;

    -- Con 1 crédito ya no alcanza
    begin
        perform public.create_post('adopcion', 'perro', (select key from k where name = 'adopt_u1'),
            -17.7900, -63.1700, null, null, null, 'Otra más');
        raise exception 'FALLO: publicó con saldo 1';
    exception when raise_exception then null;
    end;

    -- No se escribe directo en la tabla
    begin
        update public.posts set status = 'resuelta', resolved_at = now() where owner_id = auth.uid();
        raise exception 'FALLO: actualizó directo';
    exception when insufficient_privilege then null;
    end;
    begin
        insert into public.posts (owner_id, kind, species, photo_key, lat, lng, pet_name, lost_at, expires_at)
        values (auth.uid(), 'perdida', 'perro', (select key from k where name = 'lost_u1'), -17.78, -63.18,
                'Gratis', now(), now() + interval '30 days');
        raise exception 'FALLO: publicó sin pagar insertando directo';
    exception when insufficient_privilege then null;
    end;
end $$;

-- -----------------------------------------------------------------------------
-- 3. Una cuenta de negocio no publica
-- -----------------------------------------------------------------------------
reset role;
select public.grant_credits('00000000-0000-0000-0000-0000000004b1', 5, 'asignacion_admin');
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000004b1","role":"authenticated"}';
do $$
begin
    begin
        perform public.create_post('perdida', 'perro', (select key from k where name = 'lost_n1'),
            -17.7840, -63.1820, 'Negocio', null, now());
        raise exception 'FALLO: un negocio publicó';
    exception when insufficient_privilege then null;
    end;
end $$;

-- -----------------------------------------------------------------------------
-- 4. Otro usuario ve las vigentes, la ficha con contacto y avista
-- -----------------------------------------------------------------------------
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000004a2","role":"authenticated"}';
do $$
declare
    n integer;
    r record;
    s public.sightings;
    h text;
    v_lost uuid := (select id from ids where name = 'lost');
    v_adopt uuid := (select id from ids where name = 'adopt');
begin
    select count(*) into n from public.posts_near(-17.78357, -63.18214, 3);
    assert n = 2, 'FALLO: debía ver 2 vigentes, ve ' || n;
    select count(*) into n from public.posts_near(-17.78357, -63.18214, 3, 'perdida');
    assert n = 1, 'FALLO: filtro por tipo';
    select count(*) into n from public.posts_near(-17.60, -63.18, 1);
    assert n = 0, 'FALLO: lejos no debía ver nada';

    select * into r from public.post_public(v_lost);
    assert r.pet_name = 'Firulais' and r.status = 'activa', 'FALLO: ficha';
    assert r.owner_phone = '+59170000401' and r.owner_name = 'Dueña', 'FALLO: contacto del dueño';
    assert not r.is_mine, 'FALLO: is_mine';

    -- Las tablas no se leen directo (RLS)
    select count(*) into n from public.posts;
    assert n = 0, 'FALLO: leyó publicaciones ajenas de la tabla';

    s := public.create_sighting(v_lost, (select key from k where name = 'sight_u2'),
        -17.7800, -63.1850, now() - interval '30 minutes', '  Iba   hacia el parque ');
    assert s.comment = 'Iba hacia el parque', 'FALLO: comentario no limpiado';

    begin
        perform public.create_sighting(v_adopt, (select key from k where name = 'sight_u2'),
            -17.7800, -63.1850, now(), null);
        raise exception 'FALLO: avistó una adopción';
    exception when invalid_parameter_value then
        get stacked diagnostics h = pg_exception_hint;
        assert h = 'publicacion_cerrada', 'FALLO: hint avistar adopción';
    end;
    begin
        perform public.create_sighting(v_lost, (select key from k where name = 'sight_u1'),
            -17.7800, -63.1850, now(), null);
        raise exception 'FALLO: usó una foto ajena en el avistamiento';
    exception when insufficient_privilege then null;
    end;
    begin
        perform public.create_sighting(v_lost, (select key from k where name = 'sight_u2'),
            -17.7800, -63.1850, now() + interval '1 day', null);
        raise exception 'FALLO: avistamiento con fecha futura';
    exception when check_violation then null;
    end;
    begin
        perform public.create_sighting(v_lost, (select key from k where name = 'sight_u2'),
            -17.30, -63.18, now(), null);
        raise exception 'FALLO: avistamiento fuera de zona';
    exception when check_violation then null;
    end;
    begin
        perform public.resolve_post(v_lost);
        raise exception 'FALLO: cerró una publicación ajena';
    exception when no_data_found then null;
    end;

    select count(*) into n from public.post_sightings(v_lost);
    assert n = 1, 'FALLO: el autor debe ver su avistamiento';
end $$;

-- La cuenta de negocio también avista, pero no ve los avistamientos de otros
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000004b1","role":"authenticated"}';
do $$
declare
    n integer;
begin
    select count(*) into n from public.post_sightings((select id from ids where name = 'lost'));
    assert n = 0, 'FALLO: un tercero vio avistamientos ajenos';
end $$;

-- -----------------------------------------------------------------------------
-- 5. La dueña ve los avistamientos con contacto y la marca encontrada
-- -----------------------------------------------------------------------------
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000004a1","role":"authenticated"}';
do $$
declare
    r record;
    n integer;
    p public.posts;
    h text;
    v_lost uuid := (select id from ids where name = 'lost');
begin
    select * into r from public.post_sightings(v_lost);
    assert r.author_phone = '+59170000402' and r.author_name = 'Vecino', 'FALLO: contacto de quien avistó';

    select count(*) into n from public.posts;
    assert n = 2, 'FALLO: la dueña debe ver sus 2 publicaciones en la tabla';

    p := public.resolve_post(v_lost);
    assert p.status = 'resuelta' and p.resolved_at is not null, 'FALLO: marcar encontrada';
    begin
        perform public.resolve_post(v_lost);
        raise exception 'FALLO: la cerró dos veces';
    exception when invalid_parameter_value then
        get stacked diagnostics h = pg_exception_hint;
        assert h = 'publicacion_cerrada', 'FALLO: hint de cerrada';
    end;

    select * into r from public.post_public(v_lost);
    assert r.status = 'resuelta' and r.is_mine, 'FALLO: la dueña debe ver su publicación cerrada';
end $$;

-- Cerrada: sale del mapa, nadie más la ve y no se avista
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000004a2","role":"authenticated"}';
do $$
declare
    n integer;
    v_lost uuid := (select id from ids where name = 'lost');
begin
    select count(*) into n from public.posts_near(-17.78357, -63.18214, 3, 'perdida');
    assert n = 0, 'FALLO: una encontrada sigue en el mapa';
    select count(*) into n from public.post_public(v_lost);
    assert n = 0, 'FALLO: otro usuario ve una publicación cerrada';
    begin
        perform public.create_sighting(v_lost, (select key from k where name = 'sight_u2'),
            -17.7800, -63.1850, now(), null);
        raise exception 'FALLO: avistó una publicación cerrada';
    exception when invalid_parameter_value then null;
    end;
end $$;

-- -----------------------------------------------------------------------------
-- 6. Vencimiento a los 30 días (se simula moviendo expires_at)
-- -----------------------------------------------------------------------------
reset role;
alter table public.posts disable trigger posts_before_write;
update public.posts set expires_at = now() - interval '1 minute' where id = (select id from ids where name = 'adopt');
alter table public.posts enable trigger posts_before_write;

set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000004a2","role":"authenticated"}';
do $$
declare
    n integer;
begin
    select count(*) into n from public.posts_near(-17.78357, -63.18214, 15);
    assert n = 0, 'FALLO: una vencida sigue en el mapa';
    select count(*) into n from public.post_public((select id from ids where name = 'adopt'));
    assert n = 0, 'FALLO: otro usuario ve una vencida';
end $$;

reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000004a1","role":"authenticated"}';
do $$
declare
    r record;
    p public.posts;
begin
    select * into r from public.post_public((select id from ids where name = 'adopt'));
    assert r.status = 'vencida', 'FALLO: la dueña debe verla como vencida, ve ' || coalesce(r.status, 'null');
    -- Una vencida se puede marcar adoptada
    p := public.resolve_post((select id from ids where name = 'adopt'));
    assert p.status = 'resuelta', 'FALLO: cerrar una vencida';
end $$;

-- El admin ve todo
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000004c1","role":"authenticated"}';
do $$
declare
    n integer;
begin
    select count(*) into n from public.posts where owner_id = '00000000-0000-0000-0000-0000000004a1';
    assert n = 2, 'FALLO: el admin debe ver todas las publicaciones';
    select count(*) into n from public.post_sightings((select id from ids where name = 'lost'));
    assert n = 1, 'FALLO: el admin debe ver los avistamientos';
end $$;

-- -----------------------------------------------------------------------------
-- 7. Anónimo: nada
-- -----------------------------------------------------------------------------
reset role;
set local role anon;
set local request.jwt.claims = '{"role":"anon"}';
do $$
begin
    begin
        perform public.posts_near(-17.78357, -63.18214, 3);
        raise exception 'FALLO: anon consultó publicaciones';
    exception when insufficient_privilege then null;
    end;
    begin
        perform 1 from public.posts;
        raise exception 'FALLO: anon leyó la tabla';
    exception when insufficient_privilege then null;
    end;
end $$;

reset role;
select 'OK · 0004_publicaciones: todos los tests pasaron' as resultado;
rollback;
