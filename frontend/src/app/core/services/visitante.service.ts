import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { environment } from '../../../environments/environment';
import { VisitanteRequest, VisitanteResponse } from '../models';

@Injectable({ providedIn: 'root' })
export class VisitanteService {
  private http = inject(HttpClient);
  private url = `${environment.apiUrl}/visitantes`;

  /** Sem argumento, os visitantes ativos; com desativados = true, os cadastros desativados (guardados no banco). */
  getAll(desativados = false): Observable<VisitanteResponse[]> {
    return this.http.get<VisitanteResponse[]>(this.url, desativados ? { params: { desativados: true } } : {});
  }

  getById(id: number): Observable<VisitanteResponse> {
    return this.http.get<VisitanteResponse>(`${this.url}/${id}`);
  }

  save(visitante: VisitanteRequest): Observable<VisitanteResponse> {
    return this.http.post<VisitanteResponse>(this.url, visitante);
  }

  update(id: number, visitante: VisitanteRequest): Observable<void> {
    return this.http.put<void>(`${this.url}/${id}`, visitante);
  }

  /** Desativa o cadastro (exclusão lógica): sai das telas, mas continua no banco. */
  desativar(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }

  reativar(id: number): Observable<void> {
    return this.http.put<void>(`${this.url}/${id}/reativar`, null);
  }
}
