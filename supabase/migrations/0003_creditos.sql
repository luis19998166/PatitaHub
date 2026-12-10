-- =============================================================================
-- 0003 · Créditos (Fase 7): saldo, historial, cobro en la BD y asignación por el admin.
-- Requiere 0001 y 0002 (clean_text). Spec 5.5: el saldo solo lo cambian funciones de la BD; la app nunca
-- suma ni descuenta por su cuenta. Cada movimiento queda en credit_transactions.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Saldo: columna en profiles (nunca negativa)
-- -----------------------------------------------------------------------------
-- La API no puede escribirla: profiles solo tiene UPDATE en (first_name, last_name).
alter table public.profiles
    add column credits integer not null default 0 check (credits >= 0);

comment on column public.profiles.credits is
    'Saldo de créditos. Solo lo cambian grant_credits / spend_credits (D-026).';

-- -----------------------------------------------------------------------------
-- 2. Historial
-- -----------------------------------------------------------------------------
create type public.credit_reason as enum (
    'asignacion_admin',          -- el admin suma créditos
    'ajuste_admin',              -- el admin quita créditos (corrección)
    'mascota_perdida',           -- Fase 8
    'adopcion',                  -- Fase 8
    'ampliacion_mascotas',       -- Fase 9 (D-011)
    'ampliacion_recordatorios'   -- Fase 9 (D-011)
);

create table public.credit_transactions (
    id            bigint generated always as identity primary key,
    user_id       uuid not null references public.profiles (id) on delete cascade,
    amount        integer not null check (amount <> 0),   -- + suma, − gasta
    balance_after integer not null check (balance_after >= 0),
    reason        public.credit_reason not null,
    reference_id  uuid,                                    -- publicación / mascota relacionada
    note          text check (char_length(note) <= 200),
    created_by    uuid references public.profiles (id) on delete set null,
    created_at    timestamptz not null default now()
);

create index credit_transactions_user_idx on public.credit_transactions (user_id, created_at desc, id desc);

comment on table public.credit_transactions is
    'Historial de créditos (spec 5.5). Solo lo escriben grant_credits / spend_credits.';

alter table public.credit_transactions enable row level security;

create policy "credit_transactions: ver los propios"
    on public.credit_transactions for select
    to authenticated
    using (user_id = (select auth.uid()));

create policy "credit_transactions: el admin ve todos"
    on public.credit_transactions for select
    to authenticated
    using ((select public.is_admin()));

revoke all on public.credit_transactions from anon, authenticated;
grant select on public.credit_transactions to authenticated;

-- -----------------------------------------------------------------------------
-- 3. Funciones internas de movimiento (NO se llaman desde la API)
-- -----------------------------------------------------------------------------
-- Suma créditos y deja el movimiento. Devuelve el saldo nuevo.
create function public.grant_credits(
    p_user      uuid,
    p_amount    integer,
    p_reason    public.credit_reason,
    p_note      text default null,
    p_by        uuid default null
)
returns integer
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_balance integer;
begin
    if p_amount is null or p_amount <= 0 then
        raise exception 'La cantidad a sumar debe ser positiva' using errcode = '22023';
    end if;

    update public.profiles set credits = credits + p_amount
    where id = p_user
    returning credits into v_balance;
    if not found then
        raise exception 'Usuario no encontrado' using errcode = 'P0002';
    end if;

    insert into public.credit_transactions (user_id, amount, balance_after, reason, note, created_by)
    values (p_user, p_amount, v_balance, p_reason, public.clean_text(p_note), p_by);
    return v_balance;
end;
$$;

-- Cobra créditos (todo o nada). La usan las funciones que crean publicaciones o ampliaciones,
-- dentro de su misma transacción: si algo falla después, el cobro se deshace.
-- El UPDATE con "credits >= p_amount" es atómico: dos cobros a la vez no dejan saldo negativo.
create function public.spend_credits(
    p_user      uuid,
    p_amount    integer,
    p_reason    public.credit_reason,
    p_reference uuid default null,
    p_note      text default null,
    p_by        uuid default null
)
returns integer
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_balance integer;
begin
    if p_amount is null or p_amount <= 0 then
        raise exception 'La cantidad a cobrar debe ser positiva' using errcode = '22023';
    end if;

    update public.profiles set credits = credits - p_amount
    where id = p_user and credits >= p_amount
    returning credits into v_balance;
    if not found then
        if not exists (select 1 from public.profiles where id = p_user) then
            raise exception 'Usuario no encontrado' using errcode = 'P0002';
        end if;
        raise exception 'Créditos insuficientes: hacen falta %', p_amount
            using errcode = 'P0001', hint = 'creditos_insuficientes';
    end if;

    insert into public.credit_transactions
        (user_id, amount, balance_after, reason, reference_id, note, created_by)
    values (p_user, -p_amount, v_balance, p_reason, p_reference, public.clean_text(p_note), p_by);
    return v_balance;
end;
$$;

-- -----------------------------------------------------------------------------
-- 4. Admin: buscar usuario por celular y ajustar su saldo
-- -----------------------------------------------------------------------------
create function public.admin_find_user(p_phone text)
returns table (
    id           uuid,
    first_name   text,
    last_name    text,
    phone        text,
    account_type public.account_type,
    credits      integer
)
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
    v_phone text := public.normalize_bo_phone(p_phone);
begin
    if not public.is_admin() then
        raise exception 'Solo un admin puede buscar usuarios' using errcode = '42501';
    end if;
    if v_phone is null then
        raise exception 'Celular inválido: debe tener 8 dígitos y empezar con 6 o 7'
            using errcode = '22023';
    end if;
    return query
        select p.id, p.first_name, p.last_name, p.phone, p.account_type, p.credits
        from public.profiles p
        where p.phone = v_phone;
end;
$$;

-- Suma (p_amount > 0) o quita (p_amount < 0) créditos. Quitar más de lo que tiene falla.
-- Devuelve el saldo nuevo.
create function public.admin_adjust_credits(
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
begin
    if not public.is_admin() then
        raise exception 'Solo un admin puede asignar créditos' using errcode = '42501';
    end if;
    if p_amount is null or p_amount = 0 or abs(p_amount) > v_max then
        raise exception 'La cantidad debe estar entre 1 y % (o su negativo)', v_max
            using errcode = '22023';
    end if;

    if p_amount > 0 then
        return public.grant_credits(p_user, p_amount, 'asignacion_admin', p_note, auth.uid());
    end if;
    return public.spend_credits(p_user, -p_amount, 'ajuste_admin', null, p_note, auth.uid());
end;
$$;

insert into public.app_config (key, value, description) values
    ('admin_credit_adjust_max', '100', 'Máximo de créditos que el admin suma o quita en un solo movimiento');

-- -----------------------------------------------------------------------------
-- 5. Permisos de funciones
-- -----------------------------------------------------------------------------
-- grant_credits y spend_credits solo las llaman otras funciones SECURITY DEFINER.
revoke execute on function public.grant_credits(uuid, integer, public.credit_reason, text, uuid)
    from public, anon, authenticated;
revoke execute on function public.spend_credits(uuid, integer, public.credit_reason, uuid, text, uuid)
    from public, anon, authenticated;

revoke execute on function public.admin_find_user(text) from public, anon;
revoke execute on function public.admin_adjust_credits(uuid, integer, text) from public, anon;
grant execute on function public.admin_find_user(text) to authenticated;
grant execute on function public.admin_adjust_credits(uuid, integer, text) to authenticated;
