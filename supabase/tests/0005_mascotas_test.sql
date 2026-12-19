-- =============================================================================
-- Tests de 0005_mascotas.sql (requiere 0001 a 0004). Transacción con ROLLBACK: corre en el
-- SQL Editor de Supabase o en local con run_local.ps1.
-- =============================================================================
begin;

-- Precios de antes de 0009 (D-037), para que este test siga probando lo suyo. Se deshace con el ROLLBACK.
update public.app_config set value = '1' where key = 'credit_min_topup';

-- u1 = dueña, u2 = otro usuario, n1 = cuenta de negocio, adm = admin.
insert into auth.users (id, email, raw_user_meta_data) values
    ('00000000-0000-0000-0000-0000000005a1', '59170000501@phone.patitahub.app',
     '{"first_name":"Dueña","last_name":"Gatuna","phone":"70000501","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000005a2', '59170000502@phone.patitahub.app',
     '{"first_name":"Otro","last_name":"Usuario","phone":"70000502","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000005b1', '59170000503@phone.patitahub.app',
     '{"first_name":"Tienda","last_name":"Negocio","phone":"70000503","account_type":"negocio"}'),
    ('00000000-0000-0000-0000-0000000005c1', '59170000504@phone.patitahub.app',
     '{"first_name":"Admin","last_name":"Mascotas","phone":"70000504","account_type":"usuario"}');
update public.profiles set account_type = 'admin' where id = '00000000-0000-0000-0000-0000000005c1';

create temp table k (name text primary key, key text);
insert into k values
    ('pet_u1',  'pet/00000000-0000-0000-0000-0000000005a1/11111111-1111-1111-1111-111111111111.jpg'),
    ('pet_u2',  'pet/00000000-0000-0000-0000-0000000005a2/22222222-2222-2222-2222-222222222222.jpg'),
    ('lost_u1', 'lost/00000000-0000-0000-0000-0000000005a1/33333333-3333-3333-3333-333333333333.jpg');
grant select on k to authenticated, anon;

create temp table ids (name text primary key, id uuid);
grant select, insert, update on ids to authenticated;

-- -----------------------------------------------------------------------------
-- 1. Mascotas: crear, limpiar textos, validar foto y fecha, límite gratis de 2
-- -----------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000005a1","role":"authenticated"}';
do $$
declare
    p public.pets;
    l record;
    h text;
begin
    insert into public.pets (name, species, breed, sex, birth_date, photo_key, notes)
    values ('  Michi  ', 'gato', '  Siamés ', 'hembra', current_date - 400,
            (select key from k where name = 'pet_u1'), '   ')
    returning * into p;
    insert into ids values ('michi', p.id);
    assert p.owner_id = '00000000-0000-0000-0000-0000000005a1', 'FALLO: dueño';
    assert p.name = 'Michi' and p.breed = 'Siamés' and p.notes is null, 'FALLO: textos no limpiados';

    -- Foto ajena o de otro tipo
    begin
        insert into public.pets (name, species, photo_key) values ('X', 'perro', (select key from k where name = 'pet_u2'));
        raise exception 'FALLO: aceptó foto ajena';
    exception when insufficient_privilege then null;
    end;
    begin
        insert into public.pets (name, species, photo_key) values ('X', 'perro', (select key from k where name = 'lost_u1'));
        raise exception 'FALLO: aceptó foto de otro tipo';
    exception when insufficient_privilege then null;
    end;
    -- Nacimiento futuro
    begin
        insert into public.pets (name, species, birth_date) values ('X', 'perro', current_date + 2);
        raise exception 'FALLO: aceptó nacimiento futuro';
    exception when check_violation then null;
    end;

    insert into public.pets (name, species) values ('Toby', 'perro') returning * into p;
    insert into ids values ('toby', p.id);

    -- Tercera: supera el límite gratis
    begin
        insert into public.pets (name, species) values ('Tercera', 'otro');
        raise exception 'FALLO: pasó el límite de mascotas';
    exception when raise_exception then
        get stacked diagnostics h = pg_exception_hint;
        assert h = 'limite_mascotas', 'FALLO: hint ' || coalesce(h, 'null');
    end;

    select * into l from public.my_limits();
    assert l.pets_used = 2 and l.pets_limit = 2, 'FALLO: my_limits mascotas';
    assert l.reminders_used = 0 and l.reminders_limit = 6, 'FALLO: my_limits recordatorios';
    assert l.extra_pets_per_credit = 1 and l.extra_reminders_per_credit = 3, 'FALLO: my_limits por crédito';
end $$;

-- No puede tocar los cupos ni el dueño por la API
do $$
begin
    begin
        update public.profiles set extra_pets = 50 where id = auth.uid();
        raise exception 'FALLO: editó extra_pets';
    exception when insufficient_privilege then null;
    end;
    begin
        insert into public.pets (owner_id, name, species) values ('00000000-0000-0000-0000-0000000005a2', 'X', 'perro');
        raise exception 'FALLO: eligió el dueño';
    exception when insufficient_privilege then null;
    end;
end $$;

-- -----------------------------------------------------------------------------
-- 2. Ampliación: sin créditos falla; con créditos suma +1 mascota y +3 recordatorios
-- -----------------------------------------------------------------------------
do $$
declare
    h text;
begin
    begin
        perform public.buy_extension('mascotas');
        raise exception 'FALLO: amplió sin créditos';
    exception when raise_exception then
        get stacked diagnostics h = pg_exception_hint;
        assert h = 'creditos_insuficientes', 'FALLO: hint ' || coalesce(h, 'null');
    end;
    assert (select extra_pets from public.profiles where id = auth.uid()) = 0, 'FALLO: quedó cupo sin cobrar';
end $$;

reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000005c1","role":"authenticated"}';
select public.admin_adjust_credits('00000000-0000-0000-0000-0000000005a1', 3, 'test 0005');

reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000005a1","role":"authenticated"}';
do $$
declare
    v integer;
    l record;
begin
    v := public.buy_extension('mascotas');
    assert v = 3, 'FALLO: límite de mascotas debería ser 3, es ' || v;
    insert into public.pets (name, species) values ('Tercera', 'otro');

    v := public.buy_extension('recordatorios');
    assert v = 9, 'FALLO: límite de recordatorios debería ser 9, es ' || v;

    select * into l from public.my_limits();
    assert l.credits = 1 and l.pets_used = 3, 'FALLO: saldo o uso tras ampliar';
    assert (select count(*) from public.credit_transactions
            where user_id = auth.uid() and reason in ('ampliacion_mascotas', 'ampliacion_recordatorios')) = 2,
        'FALLO: historial de ampliaciones';

    begin
        perform public.buy_extension('otra cosa');
        raise exception 'FALLO: aceptó tipo inválido';
    exception when invalid_parameter_value then null;
    end;
    assert (select credits from public.profiles where id = auth.uid()) = 1, 'FALLO: cobró un tipo inválido';
end $$;

-- -----------------------------------------------------------------------------
-- 3. Recordatorios: límite (9 tras ampliar), hecho de una vez y repetidos
-- -----------------------------------------------------------------------------
do $$
declare
    r public.reminders;
    n integer;
    h text;
    v_michi uuid := (select id from ids where name = 'michi');
begin
    insert into public.reminders (pet_id, kind, title, due_at, repeat)
    values (v_michi, 'vacuna', '  Triple felina ', now() - interval '1 day', 'ninguna')
    returning * into r;
    insert into ids values ('once', r.id);
    assert r.owner_id = auth.uid() and r.title = 'Triple felina', 'FALLO: dueño o título';

    insert into public.reminders (pet_id, kind, due_at, repeat)
    values (v_michi, 'desparasitacion', now() - interval '10 days', 'semanal')
    returning * into r;
    insert into ids values ('weekly', r.id);

    for i in 1..7 loop
        insert into public.reminders (pet_id, kind, due_at) values (v_michi, 'bano', now() + make_interval(days => i));
    end loop;

    begin
        insert into public.reminders (pet_id, kind, due_at) values (v_michi, 'otro', now() + interval '1 day');
        raise exception 'FALLO: pasó el límite de recordatorios';
    exception when raise_exception then
        get stacked diagnostics h = pg_exception_hint;
        assert h = 'limite_recordatorios', 'FALLO: hint ' || coalesce(h, 'null');
    end;

    -- Hecho de una sola vez: sale de activos, queda en el historial
    select count(*) into n from public.complete_reminder((select id from ids where name = 'once'));
    assert n = 0, 'FALLO: uno de una vez no devuelve fila';
    assert not exists (select 1 from public.reminders where id = (select id from ids where name = 'once')),
        'FALLO: sigue activo';
    assert (select count(*) from public.reminder_log where kind = 'vacuna') = 1, 'FALLO: historial';

    -- Ahora hay lugar de nuevo
    insert into public.reminders (pet_id, kind, due_at) values (v_michi, 'otro', now() + interval '1 day');

    -- Semanal atrasado 10 días: avanza al próximo paso en el futuro (4 días)
    select * into r from public.complete_reminder((select id from ids where name = 'weekly'));
    assert r.due_at > now() and r.due_at < now() + interval '7 days', 'FALLO: próxima fecha ' || r.due_at;
    assert r.repeat = 'semanal', 'FALLO: repetición';
    assert (select count(*) from public.reminder_log) = 2, 'FALLO: historial del semanal';

end $$;

-- next_due_at es interna (la usa complete_reminder, security definer): se prueba como dueño.
reset role;
do $$
begin
    assert public.next_due_at('2026-01-31 10:00+00', 'mensual') > now(), 'FALLO: mensual al futuro';
    assert public.next_due_at(now() - interval '2 days', 'ninguna') is null, 'FALLO: sin repetición';
end $$;
set local role authenticated;

-- -----------------------------------------------------------------------------
-- 4. Aislamiento: otro usuario no ve ni toca nada; el negocio no tiene mascotas
-- -----------------------------------------------------------------------------
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000005a2","role":"authenticated"}';
do $$
declare
    n integer;
    v_michi uuid := (select id from ids where name = 'michi');
begin
    select count(*) into n from public.pets;
    assert n = 0, 'FALLO: ve mascotas ajenas';
    select count(*) into n from public.reminders;
    assert n = 0, 'FALLO: ve recordatorios ajenos';
    select count(*) into n from public.reminder_log;
    assert n = 0, 'FALLO: ve historial ajeno';

    update public.pets set name = 'Hackeado' where id = v_michi;
    delete from public.pets where id = v_michi;
    begin
        insert into public.reminders (pet_id, kind, due_at) values (v_michi, 'otro', now());
        raise exception 'FALLO: recordatorio en mascota ajena';
    exception when insufficient_privilege then null;
    end;
    begin
        perform public.complete_reminder((select id from ids where name = 'weekly'));
        raise exception 'FALLO: completó recordatorio ajeno';
    exception when no_data_found then null;
    end;
end $$;

-- Mover un recordatorio propio a una mascota ajena
do $$
declare
    p public.pets;
begin
    insert into public.pets (name, species) values ('Propia', 'perro') returning * into p;
    insert into ids values ('u2pet', p.id);
end $$;

reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000005a1","role":"authenticated"}';
do $$
begin
    begin
        update public.reminders set pet_id = (select id from ids where name = 'u2pet')
        where id = (select id from ids where name = 'weekly');
        raise exception 'FALLO: movió el recordatorio a una mascota ajena';
    exception when insufficient_privilege then null;
    end;
end $$;

reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000005b1","role":"authenticated"}';
do $$
begin
    begin
        insert into public.pets (name, species) values ('X', 'perro');
        raise exception 'FALLO: el negocio creó una mascota';
    exception when insufficient_privilege then null;
    end;
    begin
        perform public.buy_extension('mascotas');
        raise exception 'FALLO: el negocio amplió';
    exception when insufficient_privilege then null;
    end;
end $$;

-- Lo de u1 sigue intacto
reset role;
do $$
begin
    assert (select name from public.pets where id = (select id from ids where name = 'michi')) = 'Michi',
        'FALLO: otro usuario cambió la mascota';
end $$;

-- Borrar la mascota borra sus recordatorios y su historial
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000005a1","role":"authenticated"}';
do $$
begin
    delete from public.pets where id = (select id from ids where name = 'michi');
    assert not exists (select 1 from public.reminders), 'FALLO: quedaron recordatorios';
    assert not exists (select 1 from public.reminder_log), 'FALLO: quedó historial';
end $$;

reset role;
select 'OK · 0005_mascotas: todos los tests pasaron' as resultado;
rollback;
