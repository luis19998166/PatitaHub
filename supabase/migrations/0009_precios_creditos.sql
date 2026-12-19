-- =============================================================================
-- 0009 · Precios en créditos (D-037). 1 crédito = Bs 1; recarga mínima de 10 créditos.
--   · Mascota perdida: 3 créditos (adopción sigue en 2, para promoverla).
--   · Plan Pro de un negocio: 50 créditos por 30 días, lo compra el propio negocio con su saldo.
--   · El admin carga como mínimo 10 créditos por movimiento (quitar, para corregir, no tiene mínimo).
-- Requiere 0001–0003 y 0002 (businesses).
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Configuración
-- -----------------------------------------------------------------------------
update public.app_config set value = '3' where key = 'lost_pet_cost_credits';

insert into public.app_config (key, value, description) values
    ('pro_cost_credits',  '50', 'Créditos que cuesta un período del plan Pro de un negocio'),
    ('pro_period_days',   '30', 'Días de plan Pro que da cada compra'),
    ('credit_min_topup',  '10', 'Mínimo de créditos que el admin carga en una recarga')
on conflict (key) do update set value = excluded.value, description = excluded.description;

-- -----------------------------------------------------------------------------
-- 2. Nuevo motivo de movimiento
-- -----------------------------------------------------------------------------
-- Solo se usa dentro de cuerpos plpgsql, que no se validan al crearse: puede ir en la misma transacción.
alter type public.credit_reason add value if not exists 'plan_pro';

-- -----------------------------------------------------------------------------
-- 3. Recarga mínima en el ajuste del admin
-- -----------------------------------------------------------------------------
create or replace function public.admin_adjust_credits(
    p_user   uuid,
    p_amount integer,
    p_note   text default null
)
returns integer
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_max integer := public.config_numeric('admin_credit_adjust_max')::integer;
    v_min integer := public.config_numeric('credit_min_topup')::integer;
begin
    if not public.is_admin() then
        raise exception 'Solo un admin puede asignar créditos' using errcode = '42501';
    end if;
    if p_amount is null or p_amount = 0 or abs(p_amount) > v_max then
        raise exception 'La cantidad debe estar entre 1 y % (o su negativo)', v_max
            using errcode = '22023';
    end if;
    if p_amount > 0 and p_amount < v_min then
        raise exception 'La recarga mínima es de % créditos', v_min
            using errcode = '22023', hint = 'recarga_minima';
    end if;

    if p_amount > 0 then
        return public.grant_credits(p_user, p_amount, 'asignacion_admin', p_note, auth.uid());
    end if;
    return public.spend_credits(p_user, -p_amount, 'ajuste_admin', null, p_note, auth.uid());
end;
$$;

-- -----------------------------------------------------------------------------
-- 4. Compra del plan Pro con créditos (la hace el dueño del negocio)
-- -----------------------------------------------------------------------------
-- Cobra pro_cost_credits y suma pro_period_days al vencimiento (desde hoy si ya venció, o desde la
-- fecha vigente si todavía está activo: renovar antes no hace perder días). Solo negocios verificados.
-- Devuelve la nueva fecha de vencimiento. Cobro y extensión van en la misma transacción.
create function public.buy_business_pro()
returns timestamptz
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_uid   uuid := auth.uid();
    v_biz   public.businesses;
    v_cost  integer := public.config_numeric('pro_cost_credits')::integer;
    v_days  integer := public.config_numeric('pro_period_days')::integer;
    v_until timestamptz;
begin
    if v_uid is null then
        raise exception 'Hace falta iniciar sesión' using errcode = '42501';
    end if;

    select * into v_biz from public.businesses where owner_id = v_uid for update;
    if v_biz.id is null then
        raise exception 'Primero registrá tu negocio' using errcode = 'P0002';
    end if;
    if v_biz.status <> 'verificado' then
        raise exception 'El plan Pro se activa cuando el negocio está verificado'
            using errcode = '42501', hint = 'negocio_no_verificado';
    end if;

    perform public.spend_credits(v_uid, v_cost, 'plan_pro', v_biz.id, null, v_uid);

    v_until := greatest(coalesce(v_biz.pro_until, now()), now()) + make_interval(days => v_days);
    update public.businesses set pro_until = v_until where id = v_biz.id;
    return v_until;
end;
$$;

revoke execute on function public.buy_business_pro() from public, anon;
grant execute on function public.buy_business_pro() to authenticated;

-- Precio del Pro para la app (lectura pública, como el resto de app_config).
comment on function public.buy_business_pro() is
    'El dueño compra pro_period_days de plan Pro por pro_cost_credits créditos (D-037).';
