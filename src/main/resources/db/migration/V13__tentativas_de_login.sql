-- chave: HMAC do email + IP ou só do IP, nunca o valor original
CREATE TABLE tentativas_login (
    chave VARCHAR(64) PRIMARY KEY,
    tentativas INTEGER NOT NULL,
    expira_em TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_tentativas_login_expira_em ON tentativas_login (expira_em);
