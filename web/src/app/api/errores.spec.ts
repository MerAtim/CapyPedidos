import { HttpErrorResponse } from '@angular/common/http';
import { mensajeDeError, productoExistente } from './errores';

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

describe('productoExistente', () => {
  it('devuelve el producto con el mismo nombre que manda el catálogo', () => {
    expect(
      productoExistente(respuesta(409, { idExistente: 'p-1', existenteDadoDeBaja: false })),
    ).toEqual({
      id: 'p-1',
      dadoDeBaja: false,
    });
  });

  it('avisa si ese producto está dado de baja', () => {
    expect(
      productoExistente(respuesta(409, { idExistente: 'p-1', existenteDadoDeBaja: true })),
    ).toEqual({
      id: 'p-1',
      dadoDeBaja: true,
    });
  });

  it.each([
    ['otro estado', respuesta(400, { idExistente: 'p-1' })],
    ['un 409 sin id', respuesta(409, { detail: 'Stock insuficiente' })],
    ['un error que no es de HTTP', new Error('x')],
  ])('con %s, no hay producto', (_caso, error) => {
    expect(productoExistente(error)).toBeNull();
  });
});
