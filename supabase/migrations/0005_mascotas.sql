-- =============================================================================
-- 0005 · Mis mascotas (Fase 9): fichas de mascota, recordatorios, historial y ampliaciones.
-- Requiere 0001, 0002 (clean_text, media_key_owner), 0003 (spend_credits) y 0004 (species).
-- Spec 5.4: límite gratis de 2 mascotas y 6 recordatorios activos; 1 crédito = +1 mascota o
-- +3 recordatorios, permanente (D-011). Los límites se controlan en la BD (D-028).
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Cupos comprados (permanentes). Solo los cambia buy_extension.
--    El usuario no puede editarlos: profiles solo da UPDATE de first_name / last_name.
-- -----------------------------------------------------------------------------
alter table public.profiles
    add column extra_pets      integer not null default 0 check (extra_pets >= 0),
    add column extra_reminders integer not null default 0 check (extra_reminders >= 0);

comment on column public.profiles.extra_pets is 'Mascotas extra compradas con créditos (D-011).';
comment on column public.profiles.extra_reminders is 'Recordatorios activos extra comprados con créditos (D-011).';

create function public.pet_limit(p_user uuid)
returns integer
language sql
stable
security definer
set search_path = ''
as $$
    select public.config_numeric('free_pet_limit')::integer + coalesce(
        (select extra_pets from public.profiles where id = p_user), 0)
$$;

create function public.reminder_limit(p_user uuid)
returns integer
language sql
stable
security definer
set search_path = ''
as $$
    select public.config_numeric('free_reminder_limit')::integer + coalesce(
        (select extra_reminders from public.profiles where id = p_user), 0)
$$;

-- -----------------------------------------------------------------------------
-- 2. Mascotas
-- -----------------------------------------------------------------------------
create type public.pet_sex as enum ('macho', 'hembra', 'desconocido');

create table public.pets (
    id          uuid primary key default gen_random_uuid(),
    owner_id    uuid not null references public.profiles (id) on delete cascade,
    name        text not null check (char_length(name) between 1 and 40),
    species     public.species not null,
    breed       text check (char_length(breed) <= 40),
    sex         public.pet_sex not null default 'desconocido',
    birth_date  date,                          -- aproximada
    photo_key   text,
    notes       text check (char_length(notes) <= 500),
    created_at  timestamptz not null default now(),
    updated_at  timestamptz not null default now()
);

create index pets_owner_idx on public.pets (owner_id, created_at);

comment on table public.pets is 'Fichas de mascota (spec 5.4). El límite por usuario lo controla pets_before_write.';

create function public.pets_before_write()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_type  public.account_type;
    v_count integer;
begin
    new.name  := public.clean_text(new.name);
    new.breed := public.clean_text(new.breed);
    new.notes := public.clean_text(new.notes);

    if tg_op = 'INSERT' then
        new.owner_id   := auth.uid();
        new.created_at := now();

        -- Bloquea el perfil: dos altas a la vez no pasan el límite.
        select account_type into v_type from public.profiles where id = new.owner_id for update;
        if v_type is null then
            raise exception 'Hace falta iniciar sesión' using errcode = '42501';
        end if;
        if v_type = 'negocio' then
            raise exception 'Las cuentas de negocio no tienen mascotas' using errcode = '42501';
        end if;

        select count(*) into v_count from public.pets where owner_id = new.owner_id;
        if v_count >= public.pet_limit(new.owner_id) then
            raise exception 'Llegaste al límite de mascotas' using errcode = 'P0001', hint = 'limite_mascotas';
        end if;
    else
        new.id         := old.id;
        new.owner_id   := old.owner_id;
        new.created_at := old.created_at;
    end if;

    if new.birth_date is not null and new.birth_date > current_date then
        raise exception 'La fecha de nacimiento no puede ser futura' using errcode = '23514';
    end if;
    if new.photo_key is not null and public.media_key_owner(new.photo_key, 'pet') is distinct from new.owner_id then
        raise exception 'La foto no es válida o no es tuya' using errcode = '42501';
    end if;

    new.updated_at := now();
    return new;
end;
$$;

create trigger pets_before_write
    before insert or update on public.pets
    for each row execute function public.pets_before_write();

alter table public.pets enable row level security;

create policy "pets: ver las propias"
    on public.pets for select to authenticated
    using (owner_id = (select auth.uid()));

create policy "pets: crear las propias"
    on public.pets for insert to authenticated
    with check (owner_id = (select auth.uid()));

create policy "pets: editar las propias"
    on public.pets for update to authenticated
    using (owner_id = (select auth.uid()))
    with check (owner_id = (select auth.uid()));

create policy "pets: borrar las propias"
    on public.pets for delete to authenticated
    using (owner_id = (select auth.uid()));

revoke all on public.pets from anon, authenticated;
grant select, delete on public.pets to authenticated;
grant insert (name, species, breed, sex, birth_date, photo_key, notes) on public.pets to authenticated;
grant update (name, species, breed, sex, birth_date, photo_key, notes) on public.pets to authenticated;

-- -----------------------------------------------------------------------------
-- 3. Recordatorios. Cada fila es un recordatorio ACTIVO; al marcarlo hecho pasa al historial
--    (reminder_log) y, si se repite, avanza a la próxima fecha (D-028).
-- -----------------------------------------------------------------------------
create type public.reminder_kind as enum
    ('vacuna', 'desparasitacion', 'bano', 'consulta', 'medicamento', 'otro');

create type public.reminder_repeat as enum ('ninguna', 'semanal', 'mensual', 'anual');

create table public.reminders (
    id          uuid primary key default gen_random_uuid(),
    pet_id      uuid not null references public.pets (id) on delete cascade,
    owner_id    uuid not null references public.profiles (id) on delete cascade,
    kind        public.reminder_kind not null,
    title       text check (char_length(title) <= 60),
    due_at      timestamptz not null,
    repeat      public.reminder_repeat not null default 'ninguna',
    notes       text check (char_length(notes) <= 300),
    created_at  timestamptz not null default now(),
    updated_at  timestamptz not null default now()
);

create index reminders_owner_idx on public.reminders (owner_id, due_at);
create index reminders_pet_idx on public.reminders (pet_id, due_at);

comment on table public.reminders is
    'Recordatorios activos (spec 5.4). El límite lo controla reminders_before_write; los hechos van a reminder_log.';

create function public.reminders_before_write()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_pet_owner uuid;
    v_count     integer;
begin
    new.title := public.clean_text(new.title);
    new.notes := public.clean_text(new.notes);

    -- El dueño sale de la mascota: no se puede colgar un recordatorio de una mascota ajena.
    select owner_id into v_pet_owner from public.pets where id = new.pet_id;
    if v_pet_owner is null or (tg_op = 'INSERT' and v_pet_owner is distinct from auth.uid()) then
        raise exception 'Mascota no encontrada' using errcode = '42501';
    end if;

    if tg_op = 'INSERT' then
        new.owner_id   := v_pet_owner;
        new.created_at := now();

        perform 1 from public.profiles where id = new.owner_id for update;
        select count(*) into v_count from public.reminders where owner_id = new.owner_id;
        if v_count >= public.reminder_limit(new.owner_id) then
            raise exception 'Llegaste al límite de recordatorios'
                using errcode = 'P0001', hint = 'limite_recordatorios';
        end if;
    else
        new.id         := old.id;
        new.owner_id   := old.owner_id;
        new.created_at := old.created_at;
        if v_pet_owner is distinct from old.owner_id then
            raise exception 'Mascota no encontrada' using errcode = '42501';
        end if;
    end if;

    new.updated_at := now();
    return new;
end;
$$;

create trigger reminders_before_write
    before insert or update on public.reminders
    for each row execute function public.reminders_before_write();

alter table public.reminders enable row level security;

create policy "reminders: ver los propios"
    on public.reminders for select to authenticated
    using (owner_id = (select auth.uid()));

create policy "reminders: crear los propios"
    on public.reminders for insert to authenticated
    with check (owner_id = (select auth.uid()));

create policy "reminders: editar los propios"
    on public.reminders for update to authenticated
    using (owner_id = (select auth.uid()))
    with check (owner_id = (select auth.uid()));

create policy "reminders: borrar los propios"
    on public.reminders for delete to authenticated
    using (owner_id = (select auth.uid()));

revoke all on public.reminders from anon, authenticated;
grant select, delete on public.reminders to authenticated;
grant insert (pet_id, kind, title, due_at, repeat, notes) on public.reminders to authenticated;
grant update (pet_id, kind, title, due_at, repeat, notes) on public.reminders to authenticated;

-- Historial: solo lo escribe complete_reminder.
create table public.reminder_log (
    id          bigint generated always as identity primary key,
    reminder_id uuid references public.reminders (id) on delete set null,
    pet_id      uuid not null references public.pets (id) on delete cascade,
    owner_id    uuid not null references public.profiles (id) on delete cascade,
    kind        public.reminder_kind not null,
    title       text,
    due_at      timestamptz not null,
    done_at     timestamptz not null default now()
);

create index reminder_log_pet_idx on public.reminder_log (pet_id, done_at desc);

comment on table public.reminder_log is 'Recordatorios hechos (spec 5.4). Solo lo escribe complete_reminder.';

alter table public.reminder_log enable row level security;

create policy "reminder_log: ver el propio"
    on public.reminder_log for select to authenticated
    using (owner_id = (select auth.uid()));

revoke all on public.reminder_log from anon, authenticated;
grant select on public.reminder_log to authenticated;

-- -----------------------------------------------------------------------------
-- 4. Funciones de la app
-- -----------------------------------------------------------------------------
-- Próxima fecha de un recordatorio que se repite: el siguiente paso que quede en el futuro.
create function public.next_due_at(p_due timestamptz, p_repeat public.reminder_repeat)
returns timestamptz
language plpgsql
stable
set search_path = ''
as $$
declare
    v_step interval := case p_repeat
        when 'semanal' then interval '7 days'
        when 'mensual' then interval '1 month'
        when 'anual'   then interval '1 year'
    end;
    v_next timestamptz := p_due;
begin
    if v_step is null then
        return null;
    end if;
    loop
        v_next := v_next + v_step;
        exit when v_next > now();
    end loop;
    return v_next;
end;
$$;

-- Marcar como hecho: queda en el historial. Si se repite, avanza; si no, deja de estar activo.
-- Devuelve el recordatorio actualizado, o ninguna fila si era de una sola vez.
create function public.complete_reminder(p_reminder_id uuid)
returns setof public.reminders
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_row public.reminders;
begin
    select * into v_row from public.reminders
    where id = p_reminder_id and owner_id = auth.uid()
    for update;
    if not found then
        raise exception 'Recordatorio no encontrado' using errcode = 'P0002';
    end if;

    insert into public.reminder_log (reminder_id, pet_id, owner_id, kind, title, due_at)
    values (v_row.id, v_row.pet_id, v_row.owner_id, v_row.kind, v_row.title, v_row.due_at);

    if v_row.repeat = 'ninguna' then
        delete from public.reminders where id = v_row.id;
        return;
    end if;

    return query
        update public.reminders set due_at = public.next_due_at(v_row.due_at, v_row.repeat)
        where id = v_row.id
        returning *;
end;
$$;

-- Compra un cupo permanente con créditos (todo o nada, D-026).
-- p_kind: 'mascotas' (+credit_extra_pets) o 'recordatorios' (+credit_extra_reminders).
create function public.buy_extension(p_kind text)
returns integer
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_uid   uuid := auth.uid();
    v_type  public.account_type;
    v_extra integer;
begin
    select account_type into v_type from public.profiles where id = v_uid;
    if v_type is null then
        raise exception 'Hace falta iniciar sesión' using errcode = '42501';
    end if;
    if v_type = 'negocio' then
        raise exception 'Las cuentas de negocio no tienen mascotas' using errcode = '42501';
    end if;

    if p_kind = 'mascotas' then
        v_extra := public.config_numeric('credit_extra_pets')::integer;
        perform public.spend_credits(v_uid, 1, 'ampliacion_mascotas');
        update public.profiles set extra_pets = extra_pets + v_extra where id = v_uid;
        return public.pet_limit(v_uid);
    elsif p_kind = 'recordatorios' then
        v_extra := public.config_numeric('credit_extra_reminders')::integer;
        perform public.spend_credits(v_uid, 1, 'ampliacion_recordatorios');
        update public.profiles set extra_reminders = extra_reminders + v_extra where id = v_uid;
        return public.reminder_limit(v_uid);
    end if;
    raise exception 'Tipo de ampliación inválido' using errcode = '22023';
end;
$$;

-- Uso y límites del usuario actual, para la pantalla Mis mascotas.
create function public.my_limits()
returns table (
    pets_used          integer,
    pets_limit         integer,
    reminders_used     integer,
    reminders_limit    integer,
    extra_pets_per_credit      integer,
    extra_reminders_per_credit integer,
    credits            integer
)
language sql
stable
security definer
set search_path = ''
as $$
    select
        (select count(*)::integer from public.pets where owner_id = p.id),
        public.pet_limit(p.id),
        (select count(*)::integer from public.reminders where owner_id = p.id),
        public.reminder_limit(p.id),
        public.config_numeric('credit_extra_pets')::integer,
        public.config_numeric('credit_extra_reminders')::integer,
        p.credits
    from public.profiles p
    where p.id = auth.uid()
$$;

-- -----------------------------------------------------------------------------
-- 5. Permisos de funciones
-- -----------------------------------------------------------------------------
revoke execute on function public.pets_before_write() from public, anon, authenticated;
revoke execute on function public.reminders_before_write() from public, anon, authenticated;
revoke execute on function public.pet_limit(uuid) from public, anon, authenticated;
revoke execute on function public.reminder_limit(uuid) from public, anon, authenticated;
revoke execute on function public.next_due_at(timestamptz, public.reminder_repeat) from public, anon;
revoke execute on function public.complete_reminder(uuid) from public, anon;
revoke execute on function public.buy_extension(text) from public, anon;
revoke execute on function public.my_limits() from public, anon;

grant execute on function public.complete_reminder(uuid) to authenticated;
grant execute on function public.buy_extension(text) to authenticated;
grant execute on function public.my_limits() to authenticated;
