-- O morador não é mais apagado: quando deixa o Lar (alta, transferência ou falecimento),
-- o cadastro é DESLIGADO. Ele sai das telas de uso diário, mas continua no banco,
-- com o histórico de visitas, para levantamentos futuros.
-- desligado_em vazio = morador ativo. Os moradores que já existiam continuam ativos.
ALTER TABLE tbl_morador ADD COLUMN desligado_em TIMESTAMP;
