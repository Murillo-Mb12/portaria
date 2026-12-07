-- Autoria dos registros: além do NOME do funcionário (guardado em V6, como era no momento do registro),
-- guarda o número interno (id) da conta que registrou a entrada e a saída.
-- Sem chave estrangeira de propósito: se a conta for excluída depois, o id continua no histórico.
-- Os ids nunca são reaproveitados (coluna IDENTITY), então continuam apontando para a mesma pessoa.
-- Registros anteriores a esta versão ficam com o id em branco.
ALTER TABLE tbl_acesso ADD COLUMN entrada_por_id BIGINT;
ALTER TABLE tbl_acesso ADD COLUMN saida_por_id   BIGINT;
