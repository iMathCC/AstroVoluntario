-- Vai no JWT; o logout a aumenta e os tokens anteriores deixam de valer
ALTER TABLE users ADD COLUMN versao_token INTEGER NOT NULL DEFAULT 0;
