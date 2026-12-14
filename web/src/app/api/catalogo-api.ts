import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { NuevoProducto, Producto } from './modelos';

@Injectable({ providedIn: 'root' })
export class CatalogoApi {
  private readonly http = inject(HttpClient);

  listar(): Observable<Producto[]> {
    return this.http.get<Producto[]>('/api/productos');
  }

  /** Varios productos en una sola llamada; los que ya no existen no vienen. */
  buscar(ids: string[]): Observable<Producto[]> {
    return this.http.get<Producto[]>('/api/productos', { params: { ids: ids.join(',') } });
  }

  crear(producto: NuevoProducto): Observable<Producto> {
    return this.http.post<Producto>('/api/productos', producto);
  }
}
