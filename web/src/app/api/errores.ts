import { HttpErrorResponse } from '@angular/common/http';

/**
 * Un mensaje para mostrarle al usuario. Los servicios responden los errores como ProblemDetail
 * (RFC 9457): si trae el detalle, se usa ese, que ya está escrito en español.
 */
const DETALLE_DE_SPRING = 'Invalid request content.';

export function mensajeDeError(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) {
    return 'Algo salió mal. Probá de nuevo.';
  }
  const detalle = (error.error as { detail?: unknown } | null)?.detail;
  // La validación automática de Spring responde en inglés: ese detalle no se muestra.
  if (typeof detalle === 'string' && detalle.length > 0 && detalle !== DETALLE_DE_SPRING) {
    return detalle;
  }
  switch (error.status) {
    case 0:
      return 'No hay conexión con el servidor.';
    case 400:
      return 'Revisá los datos: hay alguno que no es válido.';
    case 401:
      return 'Tu sesión venció. Iniciá sesión de nuevo.';
    case 403:
      return 'No tenés permiso para hacer esto.';
    case 503:
      return 'El servicio no responde. Probá de nuevo en unos segundos.';
    default:
      return 'Algo salió mal. Probá de nuevo.';
  }
}

/**
 * Si el catálogo rechazó un alta porque ya hay un producto con ese nombre, el id de ese producto:
 * viene como propiedad extra del ProblemDetail.
 */
export function idDelProductoExistente(error: unknown): string | null {
  if (!(error instanceof HttpErrorResponse) || error.status !== 409) {
    return null;
  }
  const id = (error.error as { idExistente?: unknown } | null)?.idExistente;
  return typeof id === 'string' ? id : null;
}
