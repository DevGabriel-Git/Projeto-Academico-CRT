CREATE TABLE corretora_consolidacao AS
SELECT UPPER(REPLACE(REPLACE(REPLACE(TRIM(cnpj), '.', ''), '/', ''), '-', '')) AS cnpj,
       COALESCE(MIN(CASE WHEN catalogo_cnpj IS NOT NULL THEN id END), MIN(id)) AS id
FROM corretora WHERE cnpj IS NOT NULL
GROUP BY UPPER(REPLACE(REPLACE(REPLACE(TRIM(cnpj), '.', ''), '/', ''), '-', ''));

CREATE TABLE corretora_vinculos AS
SELECT c.id AS origem, m.id AS destino
FROM corretora c JOIN corretora_consolidacao m
    ON m.cnpj = UPPER(REPLACE(REPLACE(REPLACE(TRIM(c.cnpj), '.', ''), '/', ''), '-', ''))
WHERE c.id <> m.id;

-- Private assets and catalog assets may share a ticker at the same broker.
DROP INDEX uq_acao_corretora_ticker_mercado;
ALTER TABLE acao ADD COLUMN ticker_catalogo VARCHAR(255);
UPDATE acao SET ticker_catalogo = ticker WHERE usuario_id IS NULL;
CREATE UNIQUE INDEX uq_acao_catalogo ON acao(corretora_id, ticker_catalogo, mercado);

UPDATE acao SET corretora_id = (
    SELECT destino FROM corretora_vinculos WHERE origem = acao.corretora_id
) WHERE corretora_id IN (SELECT origem FROM corretora_vinculos);

UPDATE carteira SET corretora_id = (
    SELECT destino FROM corretora_vinculos WHERE origem = carteira.corretora_id
) WHERE corretora_id IN (SELECT origem FROM corretora_vinculos);

DELETE FROM corretora WHERE id IN (SELECT origem FROM corretora_vinculos);
UPDATE corretora SET usuario_id = NULL,
    cnpj = (SELECT m.cnpj FROM corretora_consolidacao m WHERE m.id = corretora.id),
    catalogo_cnpj = (SELECT m.cnpj FROM corretora_consolidacao m WHERE m.id = corretora.id)
WHERE id IN (SELECT id FROM corretora_consolidacao);
ALTER TABLE corretora ADD CONSTRAINT uq_corretora_cnpj UNIQUE (cnpj);
DROP TABLE corretora_vinculos;
DROP TABLE corretora_consolidacao;
