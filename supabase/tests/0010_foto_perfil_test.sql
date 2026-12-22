-- =============================================================================
-- Tests de 0010_foto_perfil.sql (requiere 0001–0009). Transacción con ROLLBACK.
-- =============================================================================
begin;

insert into auth.users (id, email, raw_user_meta_data) values
    ('00000000-0000-0000-0000-0000000010a1', '59170001001@phone.patitahub.app',
     '{"first_name":"Usuaria","last_name":"Foto","phone":"70001001","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000010a2', '59170001002@phone.patitahub.app',
     '{"first_name":"Otro","last_name":"Usuario","phone":"70001002","account_type":"usuario"}'),
    ('00000000-0000-0000-0000-0000000010b1', '59170001003@phone.patitahub.app',
     '{"first_name":"Dueño","last_name":"Negocio","phone":"70001003","account_type":"negocio"}');

set local role authenticated;
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000010a1","role":"authenticated"}';
do $$
declare
    ok constant text := 'profile/00000000-0000-0000-0000-0000000010a1/11111111-1111-4111-8111-111111111111.jpg';
    bad text;
    n integer;
begin
    -- 1. Guarda y quita la propia
    update public.profiles set photo_key = ok where id = '00000000-0000-0000-0000-0000000010a1';
    assert (select photo_key from public.profiles where id = '00000000-0000-0000-0000-0000000010a1') = ok,
        'FALLO: no guardó la foto';
    update public.profiles set photo_key = null where id = '00000000-0000-0000-0000-0000000010a1';
    assert (select photo_key from public.profiles where id = '00000000-0000-0000-0000-0000000010a1') is null,
        'FALLO: no quitó la foto';

    -- 2. Ni fotos ajenas, ni de otro tipo, ni direcciones externas
    foreach bad in array array[
        'profile/00000000-0000-0000-0000-0000000010a2/11111111-1111-4111-8111-111111111111.jpg',
        'pet/00000000-0000-0000-0000-0000000010a1/11111111-1111-4111-8111-111111111111.jpg',
        'https://ejemplo.com/foto.jpg'] loop
        begin
            update public.profiles set photo_key = bad where id = '00000000-0000-0000-0000-0000000010a1';
            raise exception 'FALLO: aceptó %', bad;
        exception when insufficient_privilege then null;
        end;
    end loop;

    -- 3. No toca el perfil de otro
    update public.profiles set photo_key = null where id = '00000000-0000-0000-0000-0000000010a2';
    get diagnostics n = row_count;
    assert n = 0, 'FALLO: editó un perfil ajeno';

    -- 4. Sigue sin poder cambiar su tipo de cuenta
    begin
        update public.profiles set account_type = 'admin' where id = '00000000-0000-0000-0000-0000000010a1';
        raise exception 'FALLO: cambió su tipo de cuenta';
    exception when insufficient_privilege then null;
    end;
end $$;

-- 5. Un negocio no lleva foto de perfil
set local request.jwt.claims = '{"sub":"00000000-0000-0000-0000-0000000010b1","role":"authenticated"}';
do $$
begin
    begin
        update public.profiles
        set photo_key = 'profile/00000000-0000-0000-0000-0000000010b1/11111111-1111-4111-8111-111111111111.jpg'
        where id = '00000000-0000-0000-0000-0000000010b1';
        raise exception 'FALLO: un negocio guardó foto de perfil';
    exception when insufficient_privilege then null;
    end;
end $$;

reset role;
select 'OK · 0010_foto_perfil' as resultado;
rollback;
