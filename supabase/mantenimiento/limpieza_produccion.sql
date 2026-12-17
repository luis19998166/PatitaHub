-- Deja la base vacía para salir a producción (D-035). IRREVERSIBLE: hacer antes backup.sql.
-- Conserva la configuración y la cuenta del admin (perfil y PIN intactos); borra todo lo demás
-- creado hasta la fecha de corte, para no llevarse por delante a alguien que se registre después.
begin;
do $$
declare
    v_corte constant timestamptz := '2026-12-16 00:00:00-04';
begin
    if (select count(*) from public.profiles where account_type = 'admin') <> 1 then
        raise exception 'Se esperaba exactamente un admin';
    end if;
    delete from public.reports where created_at < v_corte;
    -- En cascada: perfil, negocio, stock, publicaciones, avistamientos, mascotas y créditos.
    delete from auth.users u
     where u.created_at < v_corte
       and not exists (select 1 from public.profiles p where p.id = u.id and p.account_type = 'admin');
    -- Lo que el admin cargó probando.
    delete from public.sightings where created_at < v_corte;
    delete from public.posts where created_at < v_corte;
    delete from public.pets where created_at < v_corte;
    delete from public.businesses where created_at < v_corte;
    delete from public.credit_transactions where created_at < v_corte;
end $$;
select (select count(*) from auth.users) as cuentas, (select count(*) from public.profiles) as perfiles,
       (select count(*) from public.businesses) as negocios, (select count(*) from public.products) as productos,
       (select count(*) from public.posts) as publicaciones, (select count(*) from public.sightings) as avistamientos,
       (select count(*) from public.pets) as mascotas, (select count(*) from public.reminders) as recordatorios,
       (select count(*) from public.reminder_log) as historial, (select count(*) from public.reports) as reportes,
       (select count(*) from public.credit_transactions) as movimientos, (select count(*) from public.app_config) as config;
commit;
