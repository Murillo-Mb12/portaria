export type Perfil = 'ADMINISTRADOR' | 'PORTEIRO';

export const PERFIL_LABEL: Record<Perfil, string> = {
  ADMINISTRADOR: 'Administrador',
  PORTEIRO: 'Porteiro',
};

export interface FuncionarioRequest {
  nome: string;
  usuario: string;
  senha: string | null;  // obrigatória no cadastro; null na edição = manter a senha atual
  perfil: Perfil;
}

// A API nunca devolve a senha
export interface FuncionarioResponse {
  id: number;
  nome: string;
  usuario: string;
  perfil: Perfil;
  /** Ainda não fez o primeiro acesso: a senha definida pelo administrador é provisória */
  senhaProvisoria: boolean;
  /** Vazio = ativo; preenchido = desativado (não entra mais no sistema, mas o cadastro fica guardado) */
  desativadoEm: string | null;
}

export interface LoginRequest {
  usuario: string;
  senha: string;
}

export interface UsuarioLogado {
  id: number;
  nome: string;
  perfil: Perfil;
  /** Enviado em toda chamada à API (Authorization: Bearer ...) */
  token: string;
  /** Senha provisória (instalação nova ou definida pelo administrador): precisa ser trocada antes de usar o sistema */
  trocarSenha: boolean;
}

export interface TrocaSenhaRequest {
  senhaAtual: string;
  novaSenha: string;
}
