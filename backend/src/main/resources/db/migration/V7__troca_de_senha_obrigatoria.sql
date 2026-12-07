-- Senha provisória: o funcionário precisa trocá-la no primeiro login.
-- Vale para o administrador criado na instalação e para quem o administrador cadastra
-- ou tem a senha redefinida por ele. Contas já existentes não são afetadas (FALSE).
ALTER TABLE tbl_funcionario ADD COLUMN trocar_senha BOOLEAN NOT NULL DEFAULT FALSE;
