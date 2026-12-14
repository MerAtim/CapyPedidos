import { Injectable, computed, effect, signal } from '@angular/core';
import { ItemSolicitado, Producto } from '../api/modelos';

export interface LineaDeCarrito {
  producto: Producto;
  cantidad: number;
}

const CLAVE = 'capypedidos.carrito';

/**
 * El carrito vive en el navegador hasta que se confirma el pedido. Se guarda en sessionStorage
 * porque iniciar sesión pasa por la página de Keycloak, y al volver el carrito tiene que seguir ahí.
 */
@Injectable({ providedIn: 'root' })
export class Carrito {
  private readonly lineasActuales = signal<LineaDeCarrito[]>(leerGuardado());

  readonly lineas = this.lineasActuales.asReadonly();
  readonly unidades = computed(() => this.lineas().reduce((suma, l) => suma + l.cantidad, 0));
  readonly total = computed(() =>
    this.lineas().reduce((suma, l) => suma + l.producto.precio * l.cantidad, 0),
  );
  readonly vacio = computed(() => this.lineas().length === 0);

  constructor() {
    effect(() => sessionStorage.setItem(CLAVE, JSON.stringify(this.lineas())));
  }

  cantidadDe(productoId: string): number {
    return this.lineas().find((l) => l.producto.id === productoId)?.cantidad ?? 0;
  }

  /** Suma una unidad, sin pasarse del stock que informó el catálogo. */
  agregar(producto: Producto): void {
    this.cambiar(producto, this.cantidadDe(producto.id) + 1);
  }

  quitar(producto: Producto): void {
    this.cambiar(producto, this.cantidadDe(producto.id) - 1);
  }

  cambiar(producto: Producto, cantidad: number): void {
    const acotada = Math.min(Math.max(cantidad, 0), producto.stock);
    this.lineasActuales.update((lineas) => {
      const otras = lineas.filter((l) => l.producto.id !== producto.id);
      if (acotada === 0) {
        return otras;
      }
      const existente = lineas.findIndex((l) => l.producto.id === producto.id);
      const nueva = { producto, cantidad: acotada };
      return existente === -1
        ? [...lineas, nueva]
        : lineas.map((l, i) => (i === existente ? nueva : l));
    });
  }

  /** Lo que se le manda a pedidos: el precio no viaja, pedidos lo toma del catálogo. */
  items(): ItemSolicitado[] {
    return this.lineas().map((l) => ({ productoId: l.producto.id, cantidad: l.cantidad }));
  }

  vaciar(): void {
    this.lineasActuales.set([]);
  }
}

function leerGuardado(): LineaDeCarrito[] {
  try {
    const guardado = JSON.parse(sessionStorage.getItem(CLAVE) ?? '[]');
    return Array.isArray(guardado) ? guardado : [];
  } catch {
    return [];
  }
}
