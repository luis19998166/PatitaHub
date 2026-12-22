-- =============================================================================
-- PatitaHub · 0010 · Foto de perfil (D-039)
-- La app sube la foto al Worker (tipo `profile`) y guarda acá solo la clave (D-019).
-- Las cuentas de negocio no llevan foto de perfil: su imagen es el logo.
-- =============================================================================
alter table public.profiles add column photo_key text;

comment on column public.profiles.photo_key is 'Foto de perfil: clave del Worker, del propio usuario. Solo la ven él y el admin.';

create function public.profiles_check_photo()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
    new.photo_key := public.clean_text(new.photo_key);
    if new.photo_key is not null then
        if new.account_type = 'negocio' then
            raise exception 'Las cuentas de negocio usan su logo' using errcode = '42501';
        end if;
        if public.media_key_owner(new.photo_key, 'profile') is distinct from new.id then
            raise exception 'La foto no es válida o no es tuya' using errcode = '42501';
        end if;
    end if;
    return new;
end;
$$;

create trigger profiles_check_photo
    before insert or update of photo_key on public.profiles
    for each row execute function public.profiles_check_photo();

-- La política "profiles: editar el propio" (0001) ya limita la fila.
grant update (photo_key) on public.profiles to authenticated;

revoke execute on function public.profiles_check_photo() from public, anon, authenticated;
