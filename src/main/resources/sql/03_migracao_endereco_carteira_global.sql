-- Migração manual para instalações existentes; não executa alterações de dados.
-- Execute primeiro a consulta diagnóstica abaixo. Se houver linhas, resolva os
-- conflitos manualmente e execute novamente antes de aplicar esta migração.
-- A migração aborta explicitamente se encontrar endereços duplicados, inclusive
-- diferenças de capitalização. A constraint antiga por usuário é preservada.

DO $$
DECLARE
    conflitos TEXT;
BEGIN
    SELECT string_agg(
               format('endereco normalizado=%s; quantidade=%s; carteira_ids=%s',
                      lower(endereco), quantidade, carteira_ids),
               E'\n' ORDER BY lower(endereco))
      INTO conflitos
      FROM (
          SELECT lower(endereco) AS endereco,
                 count(*) AS quantidade,
                 array_agg(id ORDER BY id) AS carteira_ids
            FROM carteira
           GROUP BY lower(endereco)
          HAVING count(*) > 1
      ) duplicados;

    IF conflitos IS NOT NULL THEN
        RAISE EXCEPTION E'Índice global não criado: existem endereços de carteira duplicados. Nenhum dado foi alterado. Resolva os conflitos manualmente e tente novamente.\n%', conflitos;
    END IF;
END $$;

CREATE UNIQUE INDEX uk_carteira_endereco_lower ON carteira (LOWER(endereco));