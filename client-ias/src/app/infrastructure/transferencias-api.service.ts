import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { timeout } from 'rxjs';
import { environment } from '../../environments/environment';
import { AccountHistory, CreateTransfer, TransferResult } from '../domain/transferencias.models';

@Injectable({ providedIn: 'root' })
export class TransferenciasApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = environment.apiBaseUrl;

  getHistory(accountNumber: string, page: number, pageSize = 20) {
    return this.http.get<AccountHistory>(
      `${this.baseUrl}/cuentas/${encodeURIComponent(accountNumber)}/transferencias`,
      {
        params: { pagina: page, tamano: pageSize },
        withCredentials: true
      }
    ).pipe(timeout({ first: 5000 }));
  }

  createTransfer(payload: CreateTransfer, idempotencyKey: string) {
    return this.http.post<TransferResult>(`${this.baseUrl}/transferencias`, payload, {
      headers: { 'Idempotency-Key': idempotencyKey },
      withCredentials: true
    }).pipe(timeout({ first: 5000 }));
  }
}

