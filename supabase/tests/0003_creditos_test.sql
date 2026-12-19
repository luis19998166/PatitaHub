-- =============================================================================
-- Tests de 0003_creditos.sql (requiere 0001 y 0002). Transacción con ROLLBACK: corre en el
-- SQL Editor de Supabase o en local con run_local.ps1.
-- =============================================================================
begin;

-- Precios de antes de 0009 (D-037), para que este test siga probando lo suyo. Se deshace con el ROLLBACK.
update public.app_config set value = '1' where key = 'credit_min_topup';

-- u1 y u2 = usuarios comunes, adm = admin.
insert into auth.users (id, email, raw_user_meta_data) values
    ('00000000-0000-0000-0000-0000000003a1', '59170000301@phone.patitahub.app',
     '{"first_name":"Uno","last_name":"Usuario","phone":"70000301","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000003a2', '59170000302@phone.patitahub.app',
     '{"first_name":"Dos","last_name":"Usuario","phone":"70000302","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000003c1', '59170000303@phone.patitahub.app',
     '{"first_name":"Admin","last_name":"Creditos","phone":"70000303","account_type":"usuario"}');
update public.profiles set account_type = 'admin' where id = '00000000-0000-0000-0000-0000000003c1';

-- -----------------------------------------------------------------------------
-- 1. Saldo inicial 0; el usuario no puede tocar su saldo ni el historial
-- -----------------------------------------------------------------------------
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000003a1","role":"authenticated"}';
do $$
declare
    v integer;
begin
    select credits into v from public.profiles where id = '00000000-0000-0000-0000-0000000003a1';
    assert v = 0, 'FALLO: el saldo inicial debe ser 0';

    begin
        update public.profiles set credits = 50 where id = '00000000-0000-0000-0000-0000000003a1';
        raise exception 'FALLO: el usuario cambió su saldo';
    exception when insufficient_privilege then null;
    end;
    begin
        insert into public.credit_transactions (user_id, amount, balance_after, reason)
        values ('00000000-0000-0000-0000-0000000003a1', 50, 50, 'asignacion_admin');
        raise exception 'FALLO: el usuario escribió en el historial';
    exception when insufficient_privilege then null;
    end;
    begin
        perform public.grant_credits('00000000-0000-0000-0000-0000000003a1', 50, 'asignacion_admin');
        raise exception 'FALLO: el usuario llamó a grant_credits';
    exception when insufficient_privilege then null;
    end;
    begin
        perform public.spend_credits('00000000-0000-0000-0000-0000000003a2', 1, 'mascota_perdida');
        raise exception 'FALLO: el usuario llamó a spend_credits';
    exception when insufficient_privilege then null;
    end;
    begin
        perform public.admin_adjust_credits('00000000-0000-0000-0000-0000000003a1', 50, null);
        raise exception 'FALLO: un usuario se asignó créditos';
    exception when insufficient_privilege then null;
    end;
    begin
        perform * from public.admin_find_user('70000302');
        raise exception 'FALLO: un usuario buscó a otro por celular';
    exception when insufficient_privilege then null;
    end;
end $$;

-- -----------------------------------------------------------------------------
-- 2. El admin busca por celular y asigna / quita
-- -----------------------------------------------------------------------------
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000003c1","role":"authenticated"}';
do $$
declare
    r record;
    v integer;
    n integer;
begin
    select * into r from public.admin_find_user(' 7000 0301 ');
    assert r.id = '00000000-0000-0000-0000-0000000003a1', 'FALLO: no encontró al usuario con espacios';
    assert r.credits = 0, 'FALLO: saldo en la búsqueda';
    select * into r from public.admin_find_user('+59170000301');
    assert r.id is not null, 'FALLO: no encontró con +591';

    select count(*) into n from public.admin_find_user('79999999');
    assert n = 0, 'FALLO: un celular sin cuenta debe devolver 0 filas';
    begin
        perform * from public.admin_find_user('123');
        raise exception 'FALLO: aceptó un celular inválido';
    exception when invalid_parameter_value then null;
    end;

    v := public.admin_adjust_credits('00000000-0000-0000-0000-0000000003a1', 5, '  Pago  en efectivo ');
    assert v = 5, 'FALLO: saldo después de asignar 5';
    v := public.admin_adjust_credits('00000000-0000-0000-0000-0000000003a1', -2, 'Corrección');
    assert v = 3, 'FALLO: saldo después de quitar 2';

    begin
        perform public.admin_adjust_credits('00000000-0000-0000-0000-0000000003a1', -4, null);
        raise exception 'FALLO: dejó el saldo negativo';
    exception when raise_exception then
        null;
    end;
    begin
        perform public.admin_adjust_credits('00000000-0000-0000-0000-0000000003a1', 0, null);
        raise exception 'FALLO: aceptó 0';
    exception when invalid_parameter_value then null;
    end;
    begin
        perform public.admin_adjust_credits('00000000-0000-0000-0000-0000000003a1', 101, null);
        raise exception 'FALLO: aceptó más del máximo';
    exception when invalid_parameter_value then null;
    end;
    begin
        perform public.admin_adjust_credits('00000000-0000-0000-0000-0000000003ff', 1, null);
        raise exception 'FALLO: asignó a un usuario inexistente';
    exception when no_data_found then null;
    end;

    -- El admin ve el historial de otros
    select count(*) into n from public.credit_transactions
    where user_id = '00000000-0000-0000-0000-0000000003a1';
    assert n = 2, 'FALLO: el admin debe ver 2 movimientos, ve ' || n;
end $$;

-- -----------------------------------------------------------------------------
-- 3. El historial queda bien y cada uno ve solo el suyo
-- -----------------------------------------------------------------------------
reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000003a1","role":"authenticated"}';
do $$
declare
    t public.credit_transactions;
    n integer;
begin
    select * into t from public.credit_transactions order by id limit 1;
    assert t.amount = 5 and t.balance_after = 5 and t.reason = 'asignacion_admin',
        'FALLO: primer movimiento';
    assert t.note = 'Pago en efectivo', 'FALLO: nota no limpiada: ' || coalesce(t.note, 'null');
    assert t.created_by = '00000000-0000-0000-0000-0000000003c1', 'FALLO: falta quién asignó';

    select * into t from public.credit_transactions order by id desc limit 1;
    assert t.amount = -2 and t.balance_after = 3 and t.reason = 'ajuste_admin', 'FALLO: ajuste';

    select count(*) into n from public.credit_transactions;
    assert n = 2, 'FALLO: debe ver solo sus 2 movimientos, ve ' || n;
end $$;

reset role;
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000003a2","role":"authenticated"}';
do $$
declare
    n integer;
begin
    select count(*) into n from public.credit_transactions;
    assert n = 0, 'FALLO: u2 ve movimientos ajenos';
end $$;

-- -----------------------------------------------------------------------------
-- 4. Cobro (lo usarán las funciones de publicar): todo o nada
-- -----------------------------------------------------------------------------
reset role;
do $$
declare
    v integer;
    n integer;
    ref uuid := '00000000-0000-0000-0000-00000000aaaa';
begin
    v := public.spend_credits('00000000-0000-0000-0000-0000000003a1', 2, 'mascota_perdida', ref);
    assert v = 1, 'FALLO: saldo después de cobrar 2';
    assert (select reference_id from public.credit_transactions
            where user_id = '00000000-0000-0000-0000-0000000003a1' order by id desc limit 1) = ref,
        'FALLO: falta la referencia';

    -- Saldo insuficiente: error con hint y sin cambios
    begin
        perform public.spend_credits('00000000-0000-0000-0000-0000000003a1', 2, 'adopcion');
        raise exception 'FALLO: cobró sin saldo';
    exception when raise_exception then
        declare h text;
        begin
            get stacked diagnostics h = pg_exception_hint;
            assert h = 'creditos_insuficientes', 'FALLO: hint ' || coalesce(h, 'null');
        end;
    end;
    select credits into v from public.profiles where id = '00000000-0000-0000-0000-0000000003a1';
    assert v = 1, 'FALLO: el saldo cambió tras un cobro fallido';
    select count(*) into n from public.credit_transactions
    where user_id = '00000000-0000-0000-0000-0000000003a1';
    assert n = 3, 'FALLO: quedó un movimiento de un cobro fallido';

    -- Saldo exacto: llega a 0
    v := public.spend_credits('00000000-0000-0000-0000-0000000003a1', 1, 'ampliacion_mascotas');
    assert v = 0, 'FALLO: cobro con saldo exacto';

    -- Si la operación que cobra falla después, el cobro se deshace (misma transacción)
    perform public.grant_credits('00000000-0000-0000-0000-0000000003a2', 2, 'asignacion_admin');
    begin
        perform public.spend_credits('00000000-0000-0000-0000-0000000003a2', 2, 'adopcion');
        raise exception 'simula que falló crear la publicación' using errcode = 'XX001';
    exception when sqlstate 'XX001' then null;
    end;
    select credits into v from public.profiles where id = '00000000-0000-0000-0000-0000000003a2';
    assert v = 2, 'FALLO: el cobro no se deshizo, saldo ' || v;

    begin
        perform public.spend_credits('00000000-0000-0000-0000-0000000003a2', 0, 'adopcion');
        raise exception 'FALLO: cobró 0';
    exception when invalid_parameter_value then null;
    end;
end $$;

-- -----------------------------------------------------------------------------
-- 5. Anónimo: nada
-- -----------------------------------------------------------------------------
reset role;
set local role anon;
set local request.jwt.claims = '{"role":"anon"}';
do $$
begin
    begin
        perform 1 from public.credit_transactions;
        raise exception 'FALLO: anon leyó el historial';
    exception when insufficient_privilege then null;
    end;
    begin
        perform public.admin_adjust_credits('00000000-0000-0000-0000-0000000003a1', 1, null);
        raise exception 'FALLO: anon llamó a admin_adjust_credits';
    exception when insufficient_privilege then null;
    end;
end $$;

reset role;
select 'OK · 0003_creditos: todos los tests pasaron' as resultado;
rollback;
