LOCK TABLE users IN SHARE ROW EXCLUSIVE MODE;

DO $$
DECLARE
    invalidos INTEGER;
BEGIN
    SELECT count(*) INTO invalidos FROM users WHERE role NOT IN ('VOLUNTARIO', 'ONG', 'ADMIN');

    IF invalidos > 0 THEN
        RAISE EXCEPTION 'Migration V10 interrompida, nada foi alterado: % conta(s) com papel diferente de VOLUNTARIO, ONG e ADMIN. Corrija a coluna role e inicie de novo.', invalidos;
    END IF;
END $$;

ALTER TABLE users ADD CONSTRAINT ck_users_role CHECK (role IN ('VOLUNTARIO', 'ONG', 'ADMIN'));
