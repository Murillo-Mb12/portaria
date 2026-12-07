import { Component, ElementRef, afterNextRender, computed, inject, signal, viewChild } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { AuthService } from '../../core/services/auth.service';
import { mensagemErro } from '../../core/utils/mensagem-erro';

/** Mesma regra do servidor: pelo menos 8 caracteres, com letras e números. */
const SENHA_FORTE = /^(?=.*[A-Za-zÀ-ÿ])(?=.*\d).{8,100}$/;

function confirmacaoIgual(grupo: AbstractControl): ValidationErrors | null {
  const nova = grupo.get('novaSenha')?.value;
  const confirmacao = grupo.get('confirmacao')?.value;
  return confirmacao && nova !== confirmacao ? { diferente: true } : null;
}

/**
 * Troca da própria senha.
 * Obrigatória no primeiro acesso (senha provisória da instalação ou definida pelo administrador);
 * fora disso, aberta pelo menu "Trocar minha senha".
 */
@Component({
  selector: 'app-trocar-senha',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './trocar-senha.html',
  styleUrl: './trocar-senha.css',
})
export class TrocarSenha {
  private auth = inject(AuthService);
  private router = inject(Router);
  private fb = inject(FormBuilder);

  private campoAtual = viewChild.required<ElementRef<HTMLInputElement>>('campoAtual');

  protected readonly obrigatoria = computed(() => this.auth.usuario()?.trocarSenha ?? false);
  protected readonly nome = computed(() => this.auth.usuario()?.nome ?? '');

  erro = signal('');
  carregando = signal(false);
  mostrarSenhas = signal(false);

  form = this.fb.nonNullable.group(
    {
      senhaAtual: ['', Validators.required],
      novaSenha: ['', [Validators.required, Validators.pattern(SENHA_FORTE)]],
      confirmacao: ['', Validators.required],
    },
    { validators: confirmacaoIgual },
  );

  constructor() {
    afterNextRender(() => this.campoAtual().nativeElement.focus());
  }

  salvar(): void {
    if (this.carregando()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.erro.set(
        this.form.hasError('diferente')
          ? 'A confirmação não é igual à nova senha.'
          : 'Preencha os três campos. A nova senha precisa ter pelo menos 8 caracteres, com letras e números.',
      );
      return;
    }
    const { senhaAtual, novaSenha } = this.form.getRawValue();
    this.carregando.set(true);
    this.auth
      .trocarSenha({ senhaAtual, novaSenha })
      .pipe(finalize(() => this.carregando.set(false)))
      .subscribe({
        next: () => this.router.navigate(['/entrada-saida']),
        error: (e) => {
          this.erro.set(mensagemErro(e));
          this.form.controls.senhaAtual.reset();
        },
      });
  }

  sair(): void {
    this.auth.logout();
    this.router.navigate(['/login']);
  }
}
