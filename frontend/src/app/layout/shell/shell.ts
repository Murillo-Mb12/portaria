import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';

import { PERFIL_LABEL } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { TemaService } from '../../core/services/tema.service';
import { Avisos } from '../../shared/components/avisos/avisos';
import { DialogoConfirmacao } from '../../shared/components/dialogo-confirmacao/dialogo-confirmacao';
import { Icone } from '../../shared/components/icone/icone';

/** Sem clicar, rolar, digitar ou tocar na tela por este tempo, a sessão é encerrada.
 *  Igual ao servidor (portaria.sessao.inatividade-minutos no application.properties): mude os dois juntos. */
const INATIVIDADE_MS = 30 * 60_000;

/** Layout do sistema logado: menu lateral, barra com data/hora e área das páginas. */
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, DatePipe, Icone, Avisos, DialogoConfirmacao],
  templateUrl: './shell.html',
  styleUrl: './shell.css',
  host: {
    '(document:keydown.escape)': 'menuAberto.set(false)',
    // Qualquer interação conta como uso (para a saída automática por inatividade)
    '(document:pointerdown)': 'registrarUso()',
    '(document:keydown)': 'registrarUso()',
    '(document:wheel)': 'registrarUso()',
    '(document:touchstart)': 'registrarUso()',
  },
})
export class Shell {
  protected auth = inject(AuthService);
  protected tema = inject(TemaService);
  private router = inject(Router);
  protected readonly perfilLabel = PERFIL_LABEL;

  // Relógio da portaria (referência para os horários de entrada e saída)
  protected agora = signal(new Date());

  // Menu em gaveta (celular e tablet); Esc fecha
  protected menuAberto = signal(false);

  // Última vez que alguém usou a tela (a atualização automática da lista não conta)
  private ultimoUso = Date.now();

  constructor() {
    // A cada 10 s: atualiza o relógio e confere a inatividade. Para quando o layout é destruído (logout).
    // Computador compartilhado: se o porteiro sair do turno sem clicar em "Sair", a sessão dele
    // termina sozinha e o próximo porteiro precisa entrar com o próprio usuário.
    const relogio = setInterval(() => {
      this.agora.set(new Date());
      if (Date.now() - this.ultimoUso > INATIVIDADE_MS) this.encerrarPorInatividade();
    }, 10_000);
    inject(DestroyRef).onDestroy(() => clearInterval(relogio));

    // Fecha a gaveta ao trocar de tela
    this.router.events
      .pipe(filter((e) => e instanceof NavigationEnd), takeUntilDestroyed())
      .subscribe(() => this.menuAberto.set(false));
  }

  protected registrarUso(): void {
    this.ultimoUso = Date.now();
  }

  sair(): void {
    this.auth.logout();
    this.router.navigate(['/login']);
  }

  private encerrarPorInatividade(): void {
    if (!this.auth.logado()) return;
    this.auth.logout();
    this.router.navigate(['/login'], { queryParams: { sessao: 'inatividade' } });
  }
}
