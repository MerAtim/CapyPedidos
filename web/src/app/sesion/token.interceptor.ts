import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { from, switchMap } from 'rxjs';
import { Sesion } from './sesion';

/**
 * Agrega el token de Keycloak a cada llamada a la API. Sin sesión, la llamada sale igual: el
 * catálogo es público y, para lo demás, el gateway responde 401.
 */
export const tokenInterceptor: HttpInterceptorFn = (peticion, siguiente) => {
  if (!peticion.url.startsWith('/api/')) {
    return siguiente(peticion);
  }
  return from(inject(Sesion).token()).pipe(
    switchMap((token) =>
      siguiente(
        token ? peticion.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : peticion,
      ),
    ),
  );
};
