-- Impede gravações entre a checagem e a criação do índice
LOCK TABLE users IN SHARE ROW EXCLUSIVE MODE;

DO $$
DECLARE
    repetidos INTEGER;
BEGIN
    SELECT count(*) INTO repetidos
    FROM (SELECT 1 FROM users GROUP BY lower(email) HAVING count(*) > 1) AS grupos;

    IF repetidos > 0 THEN
        RAISE EXCEPTION 'Migration V9 interrompida, nada foi alterado: % email(s) com mais de uma conta que só difere em maiúsculas. Resolva as contas repetidas e inicie de novo. Para listar: SELECT lower(email), array_agg(id) FROM users GROUP BY 1 HAVING count(*) > 1;', repetidos;
    END IF;
END $$;

CREATE UNIQUE INDEX ux_users_email_lower ON users (lower(email));
