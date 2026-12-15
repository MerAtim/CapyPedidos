import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { CatalogoApi } from '../api/catalogo-api';
import { mensajeDeError } from '../api/errores';
import { Producto } from '../api/modelos';
import { Carrito } from '../carrito/carrito';
import { Sesion } from '../sesion/sesion';
import { NuevoProductoDialogo, ResultadoNuevoProducto } from './nuevo-producto-dialogo';
import { ReponerStockDialogo } from './reponer-stock-dialogo';

/** Con este stock o menos, la tarjeta avisa que quedan pocas unidades. */
export const POCO_STOCK = 5;

@Component({
  selector: 'app-catalogo',
  imports: [
    CurrencyPipe,
    MatButtonModule,
    MatCardModule,
    MatChipsModule,
    MatIconModule,
    MatProgressBarModule,
  ],
  templateUrl: './catalogo.html',
  styleUrl: './catalogo.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Catalogo {
  private readonly api = inject(CatalogoApi);
  private readonly dialogo = inject(MatDialog);
  private readonly avisos = inject(MatSnackBar);
  protected readonly carrito = inject(Carrito);
  protected readonly sesion = inject(Sesion);

  protected readonly pocoStock = POCO_STOCK;
  protected readonly productos = signal<Producto[]>([]);
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set(null);
    this.api.listar().subscribe({
      next: (productos) => {
        this.productos.set(productos);
        this.cargando.set(false);
      },
      error: (error) => {
        this.error.set(mensajeDeError(error));
        this.cargando.set(false);
      },
    });
  }

  nuevoProducto(): void {
    this.dialogo
      .open(NuevoProductoDialogo, { width: '480px' })
      .afterClosed()
      .subscribe((resultado?: ResultadoNuevoProducto) => {
        if (resultado?.tipo === 'creado') {
          this.avisos.open(`Agregaste ${resultado.producto.nombre} al catálogo`, undefined, {
            duration: 3000,
          });
          this.cargar();
        } else if (resultado?.tipo === 'reponer') {
          const existente = this.productos().find((p) => p.id === resultado.id);
          if (existente) {
            this.reponer(existente);
          }
        }
      });
  }

  reponer(producto: Producto): void {
    this.dialogo
      .open(ReponerStockDialogo, { width: '400px', data: producto })
      .afterClosed()
      .subscribe((actualizado?: Producto) => {
        if (actualizado) {
          // El catálogo devuelve el producto con el stock nuevo: se reemplaza sin volver a pedir todo.
          this.productos.update((lista) =>
            lista.map((p) => (p.id === actualizado.id ? actualizado : p)),
          );
          const repuestas = actualizado.stock - producto.stock;
          this.avisos.open(`Repusiste ${repuestas} de ${actualizado.nombre}`, undefined, {
            duration: 3000,
          });
        }
      });
  }
}
