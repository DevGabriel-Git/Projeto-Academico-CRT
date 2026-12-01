ALTER TABLE corretora ALTER COLUMN usuario_id DROP NOT NULL;
ALTER TABLE acao ALTER COLUMN usuario_id DROP NOT NULL;
ALTER TABLE usuarios ADD COLUMN versao_sessao VARCHAR(36);

ALTER TABLE corretora ADD COLUMN catalogo_cnpj VARCHAR(255) UNIQUE;
UPDATE corretora SET catalogo_cnpj = cnpj WHERE usuario_id IS NULL;
CREATE UNIQUE INDEX uq_acao_corretora_ticker_mercado ON acao(corretora_id, ticker, mercado);
