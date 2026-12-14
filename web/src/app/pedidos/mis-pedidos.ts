import { CurrencyPipe, DatePipe, SlicePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  inject,
  input,
  signal,
} from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDividerModule } from '@angular/material/divider';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { forkJoin, of, switchMap } from 'rxjs';
import { CatalogoApi } from '../api/catalogo-api';
import { PedidosApi } from '../api/pedidos-api';
import { mensajeDeError } from '../api/errores';
import { EstadoPedido, Pedido } from '../api/modelos';
import { Sesion } from '../sesion/sesion';

/** Cada cuánto se vuelve a preguntar por los pedidos que esperan la reserva de stock. */
export const INTERVALO_DE_CONSULTA_MS = 1500;

const ESTADOS: Record<EstadoPedido, { texto: string; icono: string }> = {
  PENDIENTE: { texto: 'Reservando stock', icono: 'hourglass_top' },
  CONFIRMADO: { texto: 'Confirmado', icono: 'check_circle' },
  RECHAZADO: { texto: 'Rechazado', icono: 'error' },
  CANCELADO: { texto: 'Cancelado', icono: 'block' },
};

@Component({
  selector: 'app-mis-pedidos',
  imports: [
    CurrencyPipe,
    DatePipe,
    SlicePipe,
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatDividerModule,
    MatIconModule,
    MatProgressBarModule,
    MatProgressSpinnerModule,
  ],
  templateUrl: './mis-pedidos.html',
  styleUrl: './mis-pedidos.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MisPedidos {
  private readonly pedidosApi = inject(PedidosApi);
  private readonly catalogoApi = inject(CatalogoApi);
  private readonly avisos = inject(MatSnackBar);
  protected readonly sesion = inject(Sesion);

  /** El pedido recién hecho, que llega por la URL para resaltarlo. */
  readonly nuevo = input<string>();

  protected readonly estados = ESTADOS;
  protected readonly pedidos = signal<Pedido[]>([]);
  protected readonly nombres = signal<Record<string, string>>({});
  protected readonly cargando = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly cancelando = signal<string | null>(null);

  private proximaConsulta?: ReturnType<typeof setTimeout>;

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.proximaConsulta));
    this.cargar();
  }

  /**
   * El pedido se crea PENDIENTE y la reserva de stock pasa después, por Kafka. Mientras quede
   * alguno pendiente se vuelve a consultar, y el usuario ve cómo termina la saga sin recargar.
   */
  cargar(): void {
    clearTimeout(this.proximaConsulta);
    this.error.set(null);
    this.pedidosApi
      .listar()
      .pipe(switchMap((pedidos) => forkJoin([of(pedidos), this.buscarNombres(pedidos)])))
      .subscribe({
        next: ([pedidos, nombres]) => {
          this.pedidos.set(pedidos);
          this.nombres.update((conocidos) => ({ ...conocidos, ...nombres }));
          this.cargando.set(false);
          if (pedidos.some((p) => p.estado === 'PENDIENTE')) {
            this.proximaConsulta = setTimeout(() => this.cargar(), INTERVALO_DE_CONSULTA_MS);
          }
        },
        error: (error) => {
          this.error.set(mensajeDeError(error));
          this.cargando.set(false);
        },
      });
  }

  cancelar(pedido: Pedido): void {
    this.cancelando.set(pedido.id);
    this.pedidosApi.cancelar(pedido.id).subscribe({
      next: () => {
        this.cancelando.set(null);
        this.avisos.open(
          'Cancelaste el pedido. Si había stock reservado, vuelve al catálogo.',
          undefined,
          {
            duration: 4000,
          },
        );
        this.cargar();
      },
      error: (error) => {
        this.cancelando.set(null);
        this.avisos.open(mensajeDeError(error), 'Cerrar');
      },
    });
  }

  protected sePuedeCancelar(pedido: Pedido): boolean {
    return pedido.estado === 'PENDIENTE' || pedido.estado === 'CONFIRMADO';
  }

  /** Los pedidos guardan solo el id de cada producto: el nombre se pide al catálogo. */
  private buscarNombres(pedidos: Pedido[]) {
    const conocidos = this.nombres();
    const faltan = [...new Set(pedidos.flatMap((p) => p.items.map((i) => i.productoId)))].filter(
      (id) => !(id in conocidos),
    );
    if (faltan.length === 0) {
      return of({} as Record<string, string>);
    }
    return this.catalogoApi
      .buscar(faltan)
      .pipe(
        switchMap((productos) => of(Object.fromEntries(productos.map((p) => [p.id, p.nombre])))),
      );
  }
}
