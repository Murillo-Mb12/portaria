import { HttpClient, HttpHeaders, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { AcessoResponse, EntradaRequest, FiltroAcesso } from '../models';

/** Marca as atualizações automáticas da tela: o servidor não as conta como uso da sessão. */
function cabecalhos(automatica: boolean): HttpHeaders {
  return automatica ? new HttpHeaders({ 'X-Atualizacao-Automatica': '1' }) : new HttpHeaders();
}

@Injectable({ providedIn: 'root' })
export class AcessoService {
  private http = inject(HttpClient);
  private url = `${environment.apiUrl}/acessos`;

  // Consulta / relatório: só envia os filtros preenchidos
  getAll(filtro: FiltroAcesso = {}, automatica = false): Observable<AcessoResponse[]> {
    let params = new HttpParams();
    if (filtro.busca?.trim()) params = params.set('busca', filtro.busca.trim());
    if (filtro.de) params = params.set('de', filtro.de);
    if (filtro.ate) params = params.set('ate', filtro.ate);
    return this.http.get<AcessoResponse[]>(this.url, { params, headers: cabecalhos(automatica) });
  }

  /** automatica = atualização sozinha da tela (não conta como uso para a sessão por inatividade) */
  getPresentes(automatica = false): Observable<AcessoResponse[]> {
    return this.http.get<AcessoResponse[]>(`${this.url}/presentes`, { headers: cabecalhos(automatica) });
  }

  registrarEntrada(entrada: EntradaRequest): Observable<AcessoResponse> {
    return this.http.post<AcessoResponse>(`${this.url}/entrada`, entrada);
  }

  registrarSaida(id: number): Observable<AcessoResponse> {
    return this.http.put<AcessoResponse>(`${this.url}/${id}/saida`, {});
  }

  /** Desfaz uma saída registrada por engano (só nos primeiros minutos). */
  desfazerSaida(id: number): Observable<AcessoResponse> {
    return this.http.delete<AcessoResponse>(`${this.url}/${id}/saida`);
  }
}
