import { HttpErrorResponse } from '@angular/common/http';
import { mensajeDeError } from './errores';

function respuesta(status: number, error: unknown = null) {
  return new HttpErrorResponse({ status, error });
}

describe('mensajeDeError', () => {
  it('usa el detalle del ProblemDetail que manda el servicio', () => {
    const error = respuesta(409, {
      detail: 'Stock insuficiente de Yerba mate: se pidieron 5 y hay 3',
    });

    expect(mensajeDeError(error)).toBe('Stock insuficiente de Yerba mate: se pidieron 5 y hay 3');
  });

  it('no muestra el detalle en inglés de la validación de Spring', () => {
    const error = respuesta(400, { detail: 'Invalid request content.' });

    expect(mensajeDeError(error)).toBe('Revisá los datos: hay alguno que no es válido.');
  });

  it.each([
    [0, 'No hay conexión con el servidor.'],
    [401, 'Tu sesión venció. Iniciá sesión de nuevo.'],
    [403, 'No tenés permiso para hacer esto.'],
    [503, 'El servicio no responde. Probá de nuevo en unos segundos.'],
    [500, 'Algo salió mal. Probá de nuevo.'],
  ])('sin detalle, explica el %i', (status, mensaje) => {
    expect(mensajeDeError(respuesta(status))).toBe(mensaje);
  });

  it('tiene un mensaje para errores que no son de HTTP', () => {
    expect(mensajeDeError(new Error('x'))).toBe('Algo salió mal. Probá de nuevo.');
  });
});
