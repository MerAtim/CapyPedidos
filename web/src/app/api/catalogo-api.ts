import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { DatosProducto, NuevoProducto, Producto } from './modelos';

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

  /** Suma unidades al stock y devuelve el producto actualizado. */
  reponer(id: string, cantidad: number): Observable<Producto> {
    return this.http.post<Producto>(`${this.ruta(id)}/reposiciones`, { cantidad });
  }

  actualizar(id: string, datos: DatosProducto): Observable<Producto> {
    return this.http.put<Producto>(this.ruta(id), datos);
  }

  /** Lo saca del catálogo sin borrarlo: los pedidos viejos lo siguen mostrando. */
  darDeBaja(id: string): Observable<Producto> {
    return this.http.post<Producto>(`${this.ruta(id)}/baja`, null);
  }

  reactivar(id: string): Observable<Producto> {
    return this.http.delete<Producto>(`${this.ruta(id)}/baja`);
  }

  listarDadosDeBaja(): Observable<Producto[]> {
    return this.http.get<Producto[]>('/api/productos/dados-de-baja');
  }

  private ruta(id: string): string {
    return `/api/productos/${encodeURIComponent(id)}`;
  }
}
