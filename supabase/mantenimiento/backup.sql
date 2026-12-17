-- Copia completa de los datos en un solo JSON. Contiene datos personales: guardar solo en backups/.
select json_build_object(
    'fecha', now(),
    'auth_users', (select json_agg(t) from auth.users t),
    'auth_identities', (select json_agg(t) from auth.identities t),
    'profiles', (select json_agg(t) from public.profiles t),
    'businesses', (select json_agg(t) from public.businesses t),
    'products', (select json_agg(t) from public.products t),
    'posts', (select json_agg(t) from public.posts t),
    'sightings', (select json_agg(t) from public.sightings t),
    'pets', (select json_agg(t) from public.pets t),
    'reminders', (select json_agg(t) from public.reminders t),
    'reminder_log', (select json_agg(t) from public.reminder_log t),
    'reports', (select json_agg(t) from public.reports t),
    'credit_transactions', (select json_agg(t) from public.credit_transactions t),
    'app_config', (select json_agg(t) from public.app_config t)
) as backup;
