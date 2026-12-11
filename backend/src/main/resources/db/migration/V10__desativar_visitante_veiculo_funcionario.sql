-- Visitantes, veículos e funcionários também não são mais apagados: o cadastro é DESATIVADO.
-- Ele sai das telas de uso diário (e o funcionário desativado não entra mais no sistema),
-- mas continua no banco, com o histórico de acessos, para levantamentos futuros.
-- desativado_em vazio = cadastro ativo. Os cadastros que já existiam continuam ativos.
ALTER TABLE tbl_visitante ADD COLUMN desativado_em TIMESTAMP;
ALTER TABLE tbl_veiculo ADD COLUMN desativado_em TIMESTAMP;
ALTER TABLE tbl_funcionario ADD COLUMN desativado_em TIMESTAMP;
