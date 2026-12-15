import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatListModule } from '@angular/material/list';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSnackBar } from '@angular/material/snack-bar';
import { CatalogoApi } from '../api/catalogo-api';
import { mensajeDeError } from '../api/errores';
import { Producto } from '../api/modelos';
import { Carrito } from '../carrito/carrito';
import { Sesion } from '../sesion/sesion';
import { ProductoDialogo, ResultadoProducto } from './producto-dialogo';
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
    MatListModule,
    MatMenuModule,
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
  /** Solo los ve un administrador, para reactivarlos. */
  protected readonly dadosDeBaja = signal<Producto[]>([]);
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
    if (this.sesion.esAdministrador()) {
      // Si falla, la lista de dados de baja no se muestra: el catálogo sigue funcionando.
      this.api.listarDadosDeBaja().subscribe({
        next: (productos) => this.dadosDeBaja.set(productos),
        error: () => this.dadosDeBaja.set([]),
      });
    }
  }

  nuevoProducto(): void {
    this.dialogo
      .open(ProductoDialogo, { width: '480px' })
      .afterClosed()
      .subscribe((resultado?: ResultadoProducto) => {
        if (resultado?.tipo === 'guardado') {
          this.avisar(`Agregaste ${resultado.producto.nombre} al catálogo`);
          this.cargar();
        } else if (resultado?.tipo === 'reponer') {
          const existente = this.productos().find((p) => p.id === resultado.id);
          if (existente) {
            this.reponer(existente);
          }
        } else if (resultado?.tipo === 'reactivar') {
          this.reactivar(resultado.id);
        }
      });
  }

  editar(producto: Producto): void {
    this.dialogo
      .open(ProductoDialogo, { width: '480px', data: producto })
      .afterClosed()
      .subscribe((resultado?: ResultadoProducto) => {
        if (resultado?.tipo === 'guardado') {
          this.reemplazar(resultado.producto);
          this.avisar(`Guardaste los cambios de ${resultado.producto.nombre}`);
        }
      });
  }

  reponer(producto: Producto): void {
    this.dialogo
      .open(ReponerStockDialogo, { width: '400px', data: producto })
      .afterClosed()
      .subscribe((actualizado?: Producto) => {
        if (actualizado) {
          this.reemplazar(actualizado);
          this.avisar(`Repusiste ${actualizado.stock - producto.stock} de ${actualizado.nombre}`);
        }
      });
  }

  /** No pide confirmación: se puede deshacer desde el aviso, o reactivar después. */
  darDeBaja(producto: Producto): void {
    this.api.darDeBaja(producto.id).subscribe({
      next: (dadoDeBaja) => {
        this.productos.update((lista) => lista.filter((p) => p.id !== dadoDeBaja.id));
        this.dadosDeBaja.update((lista) => [...lista, dadoDeBaja]);
        this.avisos
          .open(`Diste de baja ${dadoDeBaja.nombre}`, 'Deshacer', { duration: 6000 })
          .onAction()
          .subscribe(() => this.reactivar(dadoDeBaja.id));
      },
      error: (error) => this.avisar(mensajeDeError(error)),
    });
  }

  reactivar(id: string): void {
    this.api.reactivar(id).subscribe({
      next: (reactivado) => {
        this.dadosDeBaja.update((lista) => lista.filter((p) => p.id !== reactivado.id));
        this.productos.update((lista) => [...lista, reactivado]);
        this.avisar(`${reactivado.nombre} volvió al catálogo`);
      },
      error: (error) => this.avisar(mensajeDeError(error)),
    });
  }

  /** El catálogo devuelve el producto actualizado: se reemplaza sin volver a pedir todo. */
  private reemplazar(actualizado: Producto): void {
    this.productos.update((lista) => lista.map((p) => (p.id === actualizado.id ? actualizado : p)));
  }

  private avisar(mensaje: string): void {
    this.avisos.open(mensaje, undefined, { duration: 3000 });
  }
}
