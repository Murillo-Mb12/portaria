import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { FuncionarioRequest, FuncionarioResponse } from '../models';

@Injectable({ providedIn: 'root' })
export class FuncionarioService {
  private http = inject(HttpClient);
  private url = `${environment.apiUrl}/funcionarios`;

  /** Sem argumento, os funcionários ativos; com desativados = true, os cadastros desativados (guardados no banco). */
  getAll(desativados = false): Observable<FuncionarioResponse[]> {
    return this.http.get<FuncionarioResponse[]>(this.url, desativados ? { params: { desativados: true } } : {});
  }

  getById(id: number): Observable<FuncionarioResponse> {
    return this.http.get<FuncionarioResponse>(`${this.url}/${id}`);
  }

  save(funcionario: FuncionarioRequest): Observable<FuncionarioResponse> {
    return this.http.post<FuncionarioResponse>(this.url, funcionario);
  }

  update(id: number, funcionario: FuncionarioRequest): Observable<void> {
    return this.http.put<void>(`${this.url}/${id}`, funcionario);
  }

  /** Desativa o cadastro (exclusão lógica): sai das telas, mas continua no banco. */
  desativar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }

  reativar(id: number): Observable<void> {
    return this.http.put<void>(`${this.url}/${id}/reativar`, null);
  }
}
