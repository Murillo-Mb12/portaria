import { Component, ElementRef, OnInit, computed, inject, signal, viewChild } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { AbstractControl, FormArray, FormBuilder, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Observable, finalize } from 'rxjs';

import {
  MoradorResponse,
  PessoaResumo,
  TIPO_VEICULO_LABEL,
  TipoVeiculo,
  VeiculoRequest,
  VeiculoResponse,
  VisitanteResponse,
} from '../../core/models';
import { AvisosService } from '../../core/services/avisos.service';
import { ConfirmacaoService } from '../../core/services/confirmacao.service';
import { MoradorService } from '../../core/services/morador.service';
import { VeiculoService } from '../../core/services/veiculo.service';
import { VisitanteService } from '../../core/services/visitante.service';
import { AuthService } from '../../core/services/auth.service';
import { mensagemErro } from '../../core/utils/mensagem-erro';
import { dataBr } from '../../core/utils/datas';
import { contem } from '../../core/utils/texto';
import { PLACA_REGEX } from '../../core/utils/validadores';
import { ErroCampo } from '../../shared/components/erro-campo/erro-campo';
import { Icone } from '../../shared/components/icone/icone';
import { Mascara, formatarPlaca } from '../../shared/directives/mascara';

/** Uma linha de "pessoa que usa o veículo": filtro por morador + visitante escolhido. */
type LinhaPessoa = FormGroup<{
  moradorId: FormControl<number | null>;
  visitanteId: FormControl<number | null>;
}>;

/** A lista de pessoas precisa ter pelo menos uma linha. */
function peloMenosUmaPessoa(control: AbstractControl): ValidationErrors | null {
  return (control as FormArray).length ? null : { semPessoas: true };
}

// RF04 - Cadastro de veículos. O veículo que deixa de vir é desativado, não apagado: o histórico fica guardado.
@Component({
  selector: 'app-veiculos',
  imports: [ReactiveFormsModule, ErroCampo, Mascara, Icone],
  templateUrl: './veiculos.html',
  styleUrl: './veiculos.css',
})
export class Veiculos implements OnInit {
  protected auth = inject(AuthService);
  private service = inject(VeiculoService);
  private visitanteService = inject(VisitanteService);
  private moradorService = inject(MoradorService);
  private avisos = inject(AvisosService);
  private confirmacao = inject(ConfirmacaoService);
  private fb = inject(FormBuilder);

  private painelFormulario = viewChild.required<ElementRef<HTMLElement>>('painelFormulario');

  protected readonly tipoLabel = TIPO_VEICULO_LABEL;
  protected readonly tipos = Object.keys(TIPO_VEICULO_LABEL) as TipoVeiculo[];
  protected readonly formatarPlaca = formatarPlaca;

  veiculos = signal<VeiculoResponse[]>([]);
  visitantes = signal<VisitanteResponse[]>([]);
  moradores = signal<MoradorResponse[]>([]);
  carregando = signal(true);
  salvando = signal(false);
  editandoId = signal<number | null>(null);
  erro = signal('');

  // Ativos (uso diário) ou desativados (cadastros guardados)
  situacao = signal<'ativos' | 'desativados'>('ativos');
  vendoDesativados = computed(() => this.situacao() === 'desativados');

  // Pessoas desativadas do veículo em edição: não aparecem na lista de visitantes, mas o vínculo continua
  pessoasDesativadas = signal<PessoaResumo[]>([]);

  // Busca na tabela (placa, marca, modelo, cor ou quem usa)
  filtro = signal('');
  filtrados = computed(() =>
    this.veiculos().filter((v) => contem(this.filtro(), v.placa, v.marca, v.modelo, v.cor, this.quemUsa(v))),
  );

  form = this.fb.group({
    placa: this.fb.nonNullable.control('', [Validators.required, Validators.pattern(PLACA_REGEX)]),
    marca: this.fb.nonNullable.control('', [Validators.required, Validators.maxLength(40)]),
    modelo: this.fb.nonNullable.control('', [Validators.required, Validators.maxLength(40)]),
    cor: this.fb.nonNullable.control('', [Validators.required, Validators.maxLength(30)]),
    tipo: this.fb.nonNullable.control<TipoVeiculo>('VISITANTE', Validators.required),
    responsavel: this.fb.nonNullable.control('', Validators.maxLength(100)),
    pessoas: this.fb.array<LinhaPessoa>([], peloMenosUmaPessoa),
  });

  get pessoas(): FormArray<LinhaPessoa> {
    return this.form.controls.pessoas;
  }

  // Tipo escolhido no formulário (decide se mostra "pessoas" ou "responsável")
  tipo = toSignal(this.form.controls.tipo.valueChanges, { initialValue: this.form.controls.tipo.value });
  deVisitante = computed(() => this.tipo() === 'VISITANTE');

  constructor() {
    this.form.controls.tipo.valueChanges.subscribe(() => this.ajustarPorTipo());
    this.ajustarPorTipo();
  }

  ngOnInit(): void {
    this.visitanteService.getAll().subscribe({ next: (l) => this.visitantes.set(l), error: (e) => this.falha(e) });
    this.moradorService.getAll().subscribe({ next: (l) => this.moradores.set(l), error: (e) => this.falha(e) });
    this.carregar();
  }

  carregar(): void {
    this.service
      .getAll(this.vendoDesativados())
      .pipe(finalize(() => this.carregando.set(false)))
      .subscribe({
        next: (lista) => this.veiculos.set(lista),
        error: (e) => this.falha(e),
      });
  }

  // ---------- Pessoas do veículo ----------

  adicionarPessoa(visitanteId: number | null = null): void {
    this.pessoas.push(
      this.fb.group({
        moradorId: this.fb.control<number | null>(null),
        visitanteId: this.fb.control<number | null>(visitanteId, Validators.required),
      }),
    );
  }

  removerPessoa(i: number): void {
    this.pessoas.removeAt(i);
    this.pessoas.markAsTouched();
  }

  /**
   * Visitantes que podem ser escolhidos na linha i:
   *  - se um morador foi escolhido no filtro, só os visitantes desse morador;
   *  - não repete quem já foi escolhido em outra linha.
   */
  opcoesVisitantes(i: number): VisitanteResponse[] {
    const { moradorId } = this.pessoas.at(i).getRawValue();
    const escolhidosEmOutrasLinhas = this.pessoas
      .getRawValue()
      .filter((_, j) => j !== i)
      .map((p) => p.visitanteId);

    return this.visitantes().filter(
      (v) =>
        (!moradorId || v.moradores.some((m) => m.id === moradorId)) &&
        !escolhidosEmOutrasLinhas.includes(v.id),
    );
  }

  /** Ao trocar o filtro: limpa a pessoa se ela não visita aquele morador; se só sobrar uma, já seleciona. */
  aoTrocarMorador(i: number): void {
    const linha = this.pessoas.at(i);
    const opcoes = this.opcoesVisitantes(i);
    if (opcoes.length === 1) {
      linha.controls.visitanteId.setValue(opcoes[0].id);
    } else if (!opcoes.some((v) => v.id === linha.controls.visitanteId.value)) {
      linha.controls.visitanteId.setValue(null);
    }
  }

  /** Pessoa desativada escolhida na linha i (só acontece ao editar um veículo antigo). */
  desativadaNaLinha(i: number): PessoaResumo | undefined {
    const id = this.pessoas.at(i).controls.visitanteId.value;
    return this.pessoasDesativadas().find((p) => p.id === id);
  }

  moradoresDe(visitanteId: number): string {
    return this.visitantes().find((v) => v.id === visitanteId)?.moradores.map((m) => m.nome).join(', ') ?? '';
  }

  // ---------- CRUD ----------

  quemUsa(v: VeiculoResponse): string {
    return v.tipo === 'VISITANTE'
      ? v.pessoas.map((p) => (p.desativado ? `${p.nome} (cadastro desativado)` : p.nome)).join(', ')
      : (v.responsavel ?? '');
  }

  salvar(): void {
    if (this.salvando()) return;
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const f = this.form.getRawValue();
    const deVisitante = f.tipo === 'VISITANTE';
    const dados: VeiculoRequest = {
      placa: f.placa,
      marca: f.marca,
      modelo: f.modelo,
      cor: f.cor,
      tipo: f.tipo,
      responsavel: deVisitante ? null : f.responsavel,
      pessoaIds: deVisitante ? f.pessoas.map((p) => p.visitanteId!) : [],
    };
    const id = this.editandoId();
    const requisicao: Observable<unknown> = id ? this.service.update(id, dados) : this.service.save(dados);

    this.salvando.set(true);
    requisicao.pipe(finalize(() => this.salvando.set(false))).subscribe({
      next: () => {
        this.avisos.sucesso(id ? `Veículo ${dados.placa} atualizado.` : `Veículo ${dados.placa} cadastrado.`);
        this.cancelar();
        this.carregar();
      },
      error: (e) => this.falha(e),
    });
  }

  editar(v: VeiculoResponse): void {
    this.cancelar();
    this.editandoId.set(v.id);
    this.form.patchValue({
      placa: v.placa,
      marca: v.marca,
      modelo: v.modelo,
      cor: v.cor,
      tipo: v.tipo,
      responsavel: v.responsavel ?? '',
    });
    this.pessoasDesativadas.set(v.pessoas.filter((p) => p.desativado));
    v.pessoas.forEach((p) => this.adicionarPessoa(p.id));

    // O formulário fica no topo: a tela sobe até ele e o cursor vai para a placa
    const painel = this.painelFormulario().nativeElement;
    painel.scrollIntoView({ behavior: 'smooth', block: 'start' });
    painel.querySelector<HTMLElement>('input')?.focus({ preventScroll: true });
  }

  verSituacao(situacao: 'ativos' | 'desativados'): void {
    if (this.situacao() === situacao) return;
    this.situacao.set(situacao);
    this.cancelar();
    this.filtro.set('');
    this.veiculos.set([]);
    this.carregando.set(true);
    this.carregar();
  }

  /** "2026-12-11T09:30:00" -> "11/12/2026" */
  dataDesativacao(v: VeiculoResponse): string {
    return v.desativadoEm ? dataBr(v.desativadoEm.slice(0, 10)) : '';
  }

  async desativar(v: VeiculoResponse): Promise<void> {
    const confirmou = await this.confirmacao.perguntar({
      titulo: `Desativar o veículo ${formatarPlaca(v.placa)}?`,
      texto:
        `${v.marca} ${v.modelo} (${v.cor}). O veículo sai das telas do dia a dia, mas o cadastro e o histórico de ` +
        'entradas continuam guardados. Se ele voltar, dá para reativar o cadastro em Desativados.',
      confirmar: 'Desativar',
      perigo: true,
    });
    if (!confirmou) return;

    this.service.desativar(v.id).subscribe({
      next: () => {
        this.avisos.sucesso(`Veículo ${formatarPlaca(v.placa)} desativado. Ele continua guardado em Desativados.`);
        if (this.editandoId() === v.id) this.cancelar();
        this.carregar();
      },
      error: (e) => this.avisos.erro(mensagemErro(e)),
    });
  }

  reativar(v: VeiculoResponse): void {
    this.service.reativar(v.id).subscribe({
      next: () => {
        this.avisos.sucesso(`Veículo ${formatarPlaca(v.placa)} reativado.`);
        this.carregar();
      },
      error: (e) => this.avisos.erro(mensagemErro(e)),
    });
  }

  cancelar(): void {
    this.editandoId.set(null);
    this.erro.set('');
    this.pessoasDesativadas.set([]);
    this.pessoas.clear();
    this.form.reset();
    this.ajustarPorTipo();
  }

  /**
   * VISITANTE         -> usa a lista de pessoas (habilitada e obrigatória)
   * INSTITUICAO/OUTRO -> usa o campo responsável (obrigatório); a lista fica desabilitada
   */
  private ajustarPorTipo(): void {
    const { responsavel } = this.form.controls;
    if (this.form.controls.tipo.value === 'VISITANTE') {
      this.pessoas.enable({ emitEvent: false });
      responsavel.setValidators(Validators.maxLength(100));
    } else {
      this.pessoas.disable({ emitEvent: false });
      responsavel.setValidators([Validators.required, Validators.maxLength(100)]);
    }
    responsavel.updateValueAndValidity({ emitEvent: false });
  }

  private falha(e: unknown): void {
    this.erro.set(mensagemErro(e));
  }
}
