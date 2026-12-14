import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ItemSolicitado, Pedido } from './modelos';

@Injectable({ providedIn: 'root' })
export class PedidosApi {
  private readonly http = inject(HttpClient);

  crear(items: ItemSolicitado[]): Observable<Pedido> {
    return this.http.post<Pedido>('/api/pedidos', { items });
  }

  listar(): Observable<Pedido[]> {
    return this.http.get<Pedido[]>('/api/pedidos');
  }

  cancelar(id: string): Observable<Pedido> {
    return this.http.post<Pedido>(`/api/pedidos/${id}/cancelacion`, null);
  }
}
