-- Borra los datos de prueba (D-032): cuentas de000000-… y, en cascada, sus negocios, stock,
-- publicaciones, avistamientos, reportes y créditos. Las fotos de R2 quedan (no molestan).
begin;
delete from auth.users where id::text like 'de000000-%';
select 'OK · datos de prueba borrados' as resultado;
commit;
