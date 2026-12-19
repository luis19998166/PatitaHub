-- =============================================================================
-- Tests de 0009_precios_creditos.sql (requiere 0001–0008). Transacción con ROLLBACK.
-- =============================================================================
begin;

insert into auth.users (id, email, raw_user_meta_data) values
    ('00000000-0000-0000-0000-0000000009c1', '59170000903@phone.patitahub.app',
     '{"first_name":"Admin","last_name":"Precios","phone":"70000903","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000009a1', '59170000901@phone.patitahub.app',
     '{"first_name":"Usuaria","last_name":"Precios","phone":"70000901","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000009b1', '59160000902@phone.patitahub.app',
     '{"first_name":"Dueño","last_name":"Veterinaria","phone":"60000902","account_type":"negocio"}'),
    ('00000000-0000-0000-0000-0000000009b2', '59160000904@phone.patitahub.app',
     '{"first_name":"Dueña","last_name":"Pendiente","phone":"60000904","account_type":"negocio"}');
update public.profiles set account_type = 'admin' where id = '00000000-0000-0000-0000-0000000009c1';

insert into public.businesses (owner_id, name, type, lat, lng) values
    ('00000000-0000-0000-0000-0000000009b1', 'Veterinaria Precios', 'veterinaria', -17.78, -63.18),
    ('00000000-0000-0000-0000-0000000009b2', 'Tienda Pendiente', 'tienda', -17.78, -63.18);
update public.businesses set status = 'verificado', verified_at = now()
where owner_id = '00000000-0000-0000-0000-0000000009b1';

-- 1. Configuración nueva
do $$
begin
    assert public.config_numeric('lost_pet_cost_credits') = 3, 'FALLO: perdida debe costar 3';
    assert public.config_numeric('adoption_cost_credits') = 2, 'FALLO: adopción debe seguir en 2';
    assert public.config_numeric('pro_cost_credits') = 50, 'FALLO: Pro debe costar 50';
    assert public.config_numeric('pro_period_days') = 30, 'FALLO: Pro dura 30 días';
    assert public.config_numeric('credit_min_topup') = 10, 'FALLO: recarga mínima 10';
end $$;

-- 2. Recarga mínima del admin
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000009c1","role":"authenticated"}';
do $$
declare
    v integer;
    h text;
begin
    begin
        perform public.admin_adjust_credits('00000000-0000-0000-0000-0000000009a1', 9, null);
        raise exception 'FALLO: aceptó una recarga menor a 10';
    exception when invalid_parameter_value then
        get stacked diagnostics h = pg_exception_hint;
        assert h = 'recarga_minima', 'FALLO: hint de recarga mínima';
    end;
    v := public.admin_adjust_credits('00000000-0000-0000-0000-0000000009a1', 10, 'Recarga');
    assert v = 10, 'FALLO: recarga de 10';
    -- Quitar (corrección) no tiene mínimo
    v := public.admin_adjust_credits('00000000-0000-0000-0000-0000000009a1', -1, 'Corrección');
    assert v = 9, 'FALLO: corrección de 1';

    v := public.admin_adjust_credits('00000000-0000-0000-0000-0000000009b1', 100, 'Pago Pro x2');
    assert v = 100, 'FALLO: recarga del negocio';
    v := public.admin_adjust_credits('00000000-0000-0000-0000-0000000009b2', 50, null);
end $$;

-- 3. Un usuario común no puede comprar Pro (no tiene negocio)
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000009a1","role":"authenticated"}';
do $$
begin
    perform public.buy_business_pro();
    raise exception 'FALLO: un usuario sin negocio compró Pro';
exception when no_data_found then null;
end $$;

-- 4. Un negocio pendiente no puede comprar Pro y no se le cobra
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000009b2","role":"authenticated"}';
do $$
declare
    h text;
begin
    begin
        perform public.buy_business_pro();
        raise exception 'FALLO: un negocio pendiente compró Pro';
    exception when insufficient_privilege then
        get stacked diagnostics h = pg_exception_hint;
        assert h = 'negocio_no_verificado', 'FALLO: hint de negocio no verificado';
    end;
    assert (select credits from public.profiles where id = auth.uid()) = 50, 'FALLO: cobró sin activar';
end $$;

-- 5. Negocio verificado: compra, renueva sumando días y se queda sin saldo
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000009b1","role":"authenticated"}';
do $$
declare
    u1 timestamptz;
    u2 timestamptz;
    t  public.credit_transactions;
begin
    u1 := public.buy_business_pro();
    assert u1 between now() + interval '29 days 23 hours' and now() + interval '30 days 1 hour',
        'FALLO: el primer Pro debe durar 30 días';
    assert (select pro_until from public.businesses where owner_id = auth.uid()) = u1, 'FALLO: no guardó pro_until';
    assert (select credits from public.profiles where id = auth.uid()) = 50, 'FALLO: debía cobrar 50';
    select * into t from public.credit_transactions where user_id = auth.uid() order by id desc limit 1;
    assert t.amount = -50 and t.reason = 'plan_pro'
        and t.reference_id = (select id from public.businesses where owner_id = auth.uid()),
        'FALLO: movimiento del cobro Pro';

    -- Renovar antes de que venza suma 30 días a la fecha vigente
    u2 := public.buy_business_pro();
    assert u2 = u1 + interval '30 days', 'FALLO: renovar debe sumar 30 días al vencimiento vigente';
    assert (select credits from public.profiles where id = auth.uid()) = 0, 'FALLO: saldo tras renovar';

    -- Sin saldo: no cobra ni cambia la fecha
    begin
        perform public.buy_business_pro();
        raise exception 'FALLO: compró Pro sin créditos';
    exception when raise_exception then null;
    end;
    assert (select pro_until from public.businesses where owner_id = auth.uid()) = u2, 'FALLO: cambió la fecha sin cobrar';
end $$;

-- 6. Pro vencido: la compra cuenta desde hoy
reset role;
update public.businesses set pro_until = now() - interval '10 days'
where owner_id = '00000000-0000-0000-0000-0000000009b1';
select public.grant_credits('00000000-0000-0000-0000-0000000009b1', 50, 'asignacion_admin');
set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000009b1","role":"authenticated"}';
do $$
declare
    u timestamptz := public.buy_business_pro();
begin
    assert u between now() + interval '29 days 23 hours' and now() + interval '30 days 1 hour',
        'FALLO: con el Pro vencido debe contar desde hoy';
end $$;

-- 7. Anónimo no puede comprar
reset role;
set local role anon;
do $$
begin
    perform public.buy_business_pro();
    raise exception 'FALLO: anon compró Pro';
exception when insufficient_privilege then null;
end $$;

reset role;
rollback;
