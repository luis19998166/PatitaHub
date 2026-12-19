-- =============================================================================
-- Tests de 0006_reportes.sql (requiere 0001 a 0005). Transacción con ROLLBACK: corre en el
-- SQL Editor de Supabase o en local con run_local.ps1.
-- =============================================================================
begin;

-- Precios de antes de 0009 (D-037), para que este test siga probando lo suyo. Se deshace con el ROLLBACK.
update public.app_config set value = '1' where key = 'credit_min_topup';
update public.app_config set value = '2' where key = 'lost_pet_cost_credits';

-- o1 = dueña de una perdida, n1 = negocio, r1..r3 = usuarios que reportan, adm = admin.
insert into auth.users (id, email, raw_user_meta_data) values
    ('00000000-0000-0000-0000-0000000006a1', '59170000601@phone.patitahub.app',
     '{"first_name":"Dueña","last_name":"Reportada","phone":"70000601","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000006b1', '59170000602@phone.patitahub.app',
     '{"first_name":"Vete","last_name":"Reportada","phone":"70000602","account_type":"negocio"}'),
    ('00000000-0000-0000-0000-0000000006d1', '59170000603@phone.patitahub.app',
     '{"first_name":"Uno","last_name":"Reporta","phone":"70000603","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000006d2', '59170000604@phone.patitahub.app',
     '{"first_name":"Dos","last_name":"Reporta","phone":"70000604","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000006d3', '59170000605@phone.patitahub.app',
     '{"first_name":"Tres","last_name":"Reporta","phone":"70000605","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000006c1', '59170000606@phone.patitahub.app',
     '{"first_name":"Admin","last_name":"Moderador","phone":"70000606","account_type":"usuario"}');
update public.profiles set account_type = 'admin' where id = '00000000-0000-0000-0000-0000000006c1';

create temp table ids (name text primary key, id uuid);
grant select, insert, update on ids to authenticated;

-- Escenario: una perdida de o1, un avistamiento de r1 sobre ella y un negocio verificado de n1.
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006c1","role":"authenticated"}';
select public.admin_adjust_credits('00000000-0000-0000-0000-0000000006a1', 2, 'test 0006');

reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006a1","role":"authenticated"}';
insert into ids select 'post', (public.create_post('perdida', 'perro',
    'lost/00000000-0000-0000-0000-0000000006a1/11111111-1111-1111-1111-111111111111.jpg',
    -17.7840, -63.1820, 'Rocky', null, now() - interval '1 hour')).id;

reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006d1","role":"authenticated"}';
insert into ids select 'sighting', (public.create_sighting((select id from ids where name = 'post'),
    'sighting/00000000-0000-0000-0000-0000000006d1/22222222-2222-2222-2222-222222222222.jpg',
    -17.7850, -63.1830, now() - interval '10 minutes', 'Lo vi en la plaza')).id;

reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006b1","role":"authenticated"}';
insert into public.businesses (owner_id, name, type, lat, lng)
values ('00000000-0000-0000-0000-0000000006b1', 'Vete Reportada', 'veterinaria', -17.7830, -63.1810);
insert into ids select 'biz', id from public.businesses where owner_id = auth.uid();

reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006c1","role":"authenticated"}';
select public.admin_review_business((select id from ids where name = 'biz'), 'verificado', null);

-- -----------------------------------------------------------------------------
-- 1. Reglas de reporte: nadie escribe directo, no a lo propio, no a lo que no existe
-- -----------------------------------------------------------------------------
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006a1","role":"authenticated"}';
do $$
begin
    begin
        perform public.report_content('publicacion', (select id from ids where name = 'post'), 'spam');
        raise exception 'FALLO: reportó su propia publicación';
    exception when insufficient_privilege then null;
    end;
    begin
        perform public.report_content('publicacion', gen_random_uuid(), 'spam');
        raise exception 'FALLO: reportó algo inexistente';
    exception when no_data_found then null;
    end;
    begin
        insert into public.reports (target_type, target_id, reporter_id, reason)
        values ('negocio', (select id from ids where name = 'biz'), auth.uid(), 'falso');
        raise exception 'FALLO: insertó un reporte directo';
    exception when insufficient_privilege then null;
    end;
    begin
        perform public.admin_reports();
        assert (select count(*) from public.admin_reports()) = 0, 'FALLO: un usuario ve la bandeja';
    end;
    begin
        perform public.admin_resolve_reports('negocio', (select id from ids where name = 'biz'), false);
        raise exception 'FALLO: un usuario resolvió reportes';
    exception when insufficient_privilege then null;
    end;
end $$;

-- -----------------------------------------------------------------------------
-- 2. Umbral: 3 usuarios distintos ocultan la publicación; repetir no suma
-- -----------------------------------------------------------------------------
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006d1","role":"authenticated"}';
do $$
begin
    assert public.report_content('publicacion', (select id from ids where name = 'post'), 'falso', '  No es real  '),
        'FALLO: primer reporte';
    assert not public.report_content('publicacion', (select id from ids where name = 'post'), 'spam'),
        'FALLO: el mismo usuario sumó dos veces';
    assert (select detail from public.reports where reporter_id = auth.uid()) = 'No es real', 'FALLO: detalle';
    -- Ve sus reportes, no los de otros
    assert (select count(*) from public.reports) = 1, 'FALLO: ve reportes';
    -- El avistamiento lo escribió él: no puede reportarlo
    begin
        perform public.report_content('avistamiento', (select id from ids where name = 'sighting'), 'spam');
        raise exception 'FALLO: reportó su propio avistamiento';
    exception when insufficient_privilege then null;
    end;
end $$;

reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006d2","role":"authenticated"}';
do $$
begin
    perform public.report_content('publicacion', (select id from ids where name = 'post'), 'inapropiado');
    assert (select count(*) from public.posts_near(-17.7840, -63.1820, 3)
            where id = (select id from ids where name = 'post')) = 1, 'FALLO: con 2 ya se ocultó';
    perform public.report_content('avistamiento', (select id from ids where name = 'sighting'), 'falso');
    perform public.report_content('negocio', (select id from ids where name = 'biz'), 'falso');
end $$;

reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006d3","role":"authenticated"}';
do $$
begin
    perform public.report_content('publicacion', (select id from ids where name = 'post'), 'spam');
    -- Con 3 se oculta: sale del mapa y de la ficha pública
    assert (select count(*) from public.posts_near(-17.7840, -63.1820, 3)
            where id = (select id from ids where name = 'post')) = 0, 'FALLO: con 3 no se ocultó';
    assert (select count(*) from public.post_public((select id from ids where name = 'post'))) = 0,
        'FALLO: la ficha oculta sigue visible';
    -- Oculta ya no se puede reportar
    begin
        perform public.report_content('publicacion', (select id from ids where name = 'post'), 'spam');
        raise exception 'FALLO: reportó contenido oculto';
    exception when no_data_found then null;
    end;
    perform public.report_content('negocio', (select id from ids where name = 'biz'), 'spam');
end $$;

-- La dueña la ve como oculta y no la puede cerrar
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006a1","role":"authenticated"}';
do $$
begin
    assert (select status from public.posts where id = (select id from ids where name = 'post')) = 'oculta',
        'FALLO: la dueña no la ve oculta';
end $$;

-- -----------------------------------------------------------------------------
-- 3. Admin: bandeja, restaurar y ocultar definitivo
-- -----------------------------------------------------------------------------
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006c1","role":"authenticated"}';
do $$
declare
    r record;
    n integer;
begin
    select count(*) into n from public.admin_reports();
    assert n = 3, 'FALLO: la bandeja debería tener 3 contenidos, tiene ' || n;

    select * into r from public.admin_reports() limit 1;
    assert r.target_type = 'publicacion' and r.is_hidden and r.report_count = 3,
        'FALLO: primero va lo oculto más reportado';
    assert r.title = 'Rocky' and r.owner_phone = '+59170000601', 'FALLO: datos del contenido';
    assert 'No es real' = any(r.details), 'FALLO: detalles';

    select * into r from public.admin_reports() where target_type = 'negocio';
    assert not r.is_hidden and r.report_count = 2, 'FALLO: negocio con 2 reportes sigue visible';

    -- Restaurar la publicación: vuelve al mapa y cierra sus reportes
    n := public.admin_resolve_reports('publicacion', (select id from ids where name = 'post'), false);
    assert n = 3, 'FALLO: cerró ' || n || ' reportes';
    assert (select status from public.posts where id = (select id from ids where name = 'post')) = 'activa',
        'FALLO: no se restauró';
    assert (select count(*) from public.reports where resolution = 'restaurado') = 3, 'FALLO: resolución';

    -- Ocultar definitivo el avistamiento (tenía 1 reporte)
    perform public.admin_resolve_reports('avistamiento', (select id from ids where name = 'sighting'), true);
    assert (select hidden from public.sightings where id = (select id from ids where name = 'sighting')),
        'FALLO: avistamiento no oculto';

    select count(*) into n from public.admin_reports();
    assert n = 1, 'FALLO: quedan ' || n || ' en la bandeja';
end $$;

-- Tras restaurar, un usuario puede volver a reportar (revisión nueva) y la publicación se ve
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006d1","role":"authenticated"}';
do $$
begin
    assert (select count(*) from public.posts_near(-17.7840, -63.1820, 3)
            where id = (select id from ids where name = 'post')) = 1, 'FALLO: la restaurada no se ve';
    assert public.report_content('publicacion', (select id from ids where name = 'post'), 'otro'),
        'FALLO: no pudo reportar de nuevo tras la revisión';
    -- El avistamiento oculto no se ve ni en la lista del dueño
end $$;

-- -----------------------------------------------------------------------------
-- 4. Negocio oculto: sale del mapa, de la ficha y del stock
-- -----------------------------------------------------------------------------
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006c1","role":"authenticated"}';
select public.admin_resolve_reports('negocio', (select id from ids where name = 'biz'), true);

reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006d2","role":"authenticated"}';
do $$
begin
    assert (select count(*) from public.businesses_near(-17.7830, -63.1810, 3)
            where id = (select id from ids where name = 'biz')) = 0, 'FALLO: negocio oculto en el mapa';
    assert (select count(*) from public.business_public((select id from ids where name = 'biz'))) = 0,
        'FALLO: ficha de negocio oculto';
    assert (select count(*) from public.business_products_public((select id from ids where name = 'biz'))) = 0,
        'FALLO: stock de negocio oculto';
end $$;

-- El dueño del negocio no puede des-ocultarlo
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000006b1","role":"authenticated"}';
do $$
begin
    begin
        update public.businesses set hidden = false where owner_id = auth.uid();
        raise exception 'FALLO: el dueño se des-ocultó';
    exception when insufficient_privilege then null;
    end;
end $$;

-- Anónimo no accede
reset role;
set local role anon;
do $$
begin
    begin
        perform public.report_content('negocio', gen_random_uuid(), 'spam');
        raise exception 'FALLO: anónimo reportó';
    exception when insufficient_privilege then null;
    end;
end $$;

reset role;
select 'OK · 0006_reportes: todos los tests pasaron' as resultado;
rollback;
