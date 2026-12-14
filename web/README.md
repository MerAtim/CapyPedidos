# Tienda web de CapyPedidos

App de Angular 22 con Angular Material (Material 3), el sistema de diseño de Google. Habla con la API
solo a través del gateway, y el login lo hace Keycloak.

## Qué hay adentro

| Carpeta | Qué tiene |
| --- | --- |
| `src/app/sesion` | La sesión con Keycloak (keycloak-js, con PKCE), el interceptor que agrega el token y el guard de las páginas que piden login. |
| `src/app/api` | Los clientes HTTP del catálogo y de pedidos, y los mensajes de error a partir de los Problem Details. |
| `src/app/catalogo` | El catálogo y el diálogo de alta de productos para administradores. |
| `src/app/carrito` | El carrito, guardado en `sessionStorage` para que sobreviva al ir y volver del login. |
| `src/app/pedidos` | "Mis pedidos": consulta de nuevo mientras algún pedido sigue pendiente, para mostrar cómo termina la saga. |
| `src/app/tema` | Claro, oscuro o el del sistema. La elección se guarda en una cookie para que el login de Keycloak la respete. |
| `src/pruebas` | Datos y dobles de prueba compartidos por los tests. |

## Correrla

Con todo el sistema: `docker compose up --build` desde la raíz y abrir http://localhost:4200. Un nginx
sirve la app y le pasa `/api` al gateway.

Para desarrollar, con el resto del sistema levantado en Docker:

```bash
npm ci
npm start        # http://localhost:4200, con /api redirigido al gateway en :8080
npm test         # tests con Vitest
npx ng test --watch=false --coverage
```
