import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';

import { UsuarioLogado } from '../models';
import { AuthService } from '../services/auth.service';
import { authGuard } from './auth.guard';

/** Guarda das telas: login obrigatório e senha provisória levando à troca de senha. */
describe('authGuard', () => {
  const usuario = signal<UsuarioLogado | null>(null);

  beforeEach(() => {
    usuario.set(null);
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: { usuario, logado: () => usuario() !== null } },
      ],
    });
  });

  const abrir = (url: string) =>
    TestBed.runInInjectionContext(() =>
      authGuard({} as ActivatedRouteSnapshot, { url } as RouterStateSnapshot),
    );
  const destino = (resultado: unknown) =>
    resultado instanceof UrlTree ? TestBed.inject(Router).serializeUrl(resultado) : resultado;

  it('sem login, manda para a tela de login', () => {
    expect(destino(abrir('/entrada-saida'))).toBe('/login');
  });

  it('com senha provisória, só libera a troca de senha', () => {
    usuario.set({ id: 3, nome: 'Porteira', perfil: 'PORTEIRO', token: 't', trocarSenha: true });
    expect(destino(abrir('/entrada-saida'))).toBe('/trocar-senha');
    expect(abrir('/trocar-senha')).toBe(true);
  });

  it('com a senha já trocada, libera as telas', () => {
    usuario.set({ id: 3, nome: 'Porteira', perfil: 'PORTEIRO', token: 't', trocarSenha: false });
    expect(abrir('/entrada-saida')).toBe(true);
  });
});
