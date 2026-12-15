import { computed, signal } from '@angular/core';
import { Pedido, Producto } from '../app/api/modelos';
import { Sesion, Usuario } from '../app/sesion/sesion';

export const YERBA: Producto = {
  id: 'p-yerba',
  nombre: 'Yerba mate',
  descripcion: '1 kg, con palo',
  precio: 4500.5,
  stock: 3,
  activo: true,
};

export const MATE: Producto = {
  id: 'p-mate',
  nombre: 'Mate de calabaza',
  descripcion: null,
  precio: 12000,
  stock: 0,
  activo: true,
};

export function pedido(cambios: Partial<Pedido> = {}): Pedido {
  return {
    id: '7f9c2a10-0000-4000-8000-000000000001',
    estado: 'PENDIENTE',
    motivoRechazo: null,
    creadoEn: '2026-12-14T15:30:00Z',
    total: 9001,
    items: [{ productoId: YERBA.id, cantidad: 2, precioUnitario: 4500.5, subtotal: 9001 }],
    ...cambios,
  };
}

/** Una sesión de mentira: sin Keycloak, con el usuario que necesite cada test. */
export function sesionDePrueba(usuario: Usuario | null = null) {
  const actual = signal(usuario);
  return {
    usuario: actual.asReadonly(),
    iniciada: computed(() => actual() !== null),
    esAdministrador: computed(() => actual()?.esAdministrador ?? false),
    puedeComprar: computed(() => actual()?.esCliente ?? true),
    iniciarSesion: vi.fn().mockResolvedValue(undefined),
    cerrarSesion: vi.fn().mockResolvedValue(undefined),
    token: vi.fn().mockResolvedValue(usuario ? 'token-de-prueba' : undefined),
  } satisfies Partial<Record<keyof Sesion, unknown>>;
}

export const CLARA: Usuario = { nombre: 'clara', esAdministrador: false, esCliente: true };
export const ADMIN: Usuario = { nombre: 'admin', esAdministrador: true, esCliente: false };
