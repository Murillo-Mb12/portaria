import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from '../services/auth.service';

/**
 * Só deixa entrar no sistema quem fez login.
 * Com senha provisória, a única tela liberada é a de troca de senha.
 */
export const authGuard: CanActivateFn = (_rota, estado) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.logado()) return router.createUrlTree(['/login']);
  if (auth.usuario()?.trocarSenha && !estado.url.startsWith('/trocar-senha')) {
    return router.createUrlTree(['/trocar-senha']);
  }
  return true;
};
