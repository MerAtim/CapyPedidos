/** Los mismos datos que devuelven el catálogo y pedidos a través del gateway. */
export interface Producto {
  id: string;
  nombre: string;
  descripcion: string | null;
  precio: number;
  stock: number;
}

export interface NuevoProducto {
  nombre: string;
  descripcion: string;
  precio: number;
  stock: number;
}

export type EstadoPedido = 'PENDIENTE' | 'CONFIRMADO' | 'RECHAZADO' | 'CANCELADO';

export interface ItemPedido {
  productoId: string;
  cantidad: number;
  precioUnitario: number;
  subtotal: number;
}

export interface Pedido {
  id: string;
  estado: EstadoPedido;
  motivoRechazo: string | null;
  creadoEn: string;
  total: number;
  items: ItemPedido[];
}

export interface ItemSolicitado {
  productoId: string;
  cantidad: number;
}
