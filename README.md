# CapyPedidos

[![CI](https://github.com/MerAtim/CapyPedidos/actions/workflows/ci.yml/badge.svg)](https://github.com/MerAtim/CapyPedidos/actions/workflows/ci.yml)

Tienda con pedidos armada como **microservicios** con Java 21, Spring Boot 4 y Spring Cloud, con una tienda web en Angular y Material Design. Es un proyecto de aprendizaje: cada fase suma una pieza típica de una arquitectura de microservicios, con tests contra bases de datos reales.

![Tienda web: "Mis pedidos" con un pedido confirmado, uno cancelado y uno rechazado por falta de stock](docs/tienda-pedidos.png)

## Arquitectura

```mermaid
flowchart LR
  cliente["Navegador<br/>tienda web :4200"] -->|"inicia sesión"| keycloak["Keycloak :8180<br/>usuarios y tokens"]
  cliente -->|"/api con token"| web["web<br/>Angular + nginx"]
  web -->|"/api"| gateway["api-gateway<br/>Spring Cloud Gateway :8080"]
  gateway -. valida el token .-> keycloak
  gateway -->|"/api/productos"| catalogo["catalogo-service"]
  gateway -->|"/api/pedidos"| pedidos["pedidos-service"]
  pedidos -->|"OpenFeign + Resilience4j"| catalogo
  catalogo --> mongo[("MongoDB")]
  pedidos --> postgres[("PostgreSQL")]
  pedidos <-->|eventos| kafka[["Kafka"]]
  catalogo <-->|eventos| kafka
  kafka -->|eventos| notificaciones["notificaciones-service"]
  catalogo -. se registra .-> eureka["discovery-service<br/>Eureka :8761"]
  pedidos -. se registra .-> eureka
  gateway -. busca instancias .-> eureka
```

| Servicio | Qué hace | Base de datos |
| --- | --- | --- |
| `web` | La tienda: Angular con Angular Material, servida por nginx, que le pasa `/api` al gateway. | — |
| `discovery-service` | Registro de servicios (Eureka): cada servicio se anota al arrancar y el gateway los encuentra por nombre, sin direcciones fijas. | — |
| `api-gateway` | Único punto de entrada. Valida el token de cada request, lo rutea al servicio que corresponde y reparte la carga entre sus instancias. | — |
| `catalogo-service` | Productos, precios y stock. | MongoDB |
| `pedidos-service` | Pedidos y su estado. Toma precio y stock del catálogo. | PostgreSQL, con migraciones de Flyway |
| `notificaciones-service` | Avisa al cliente cómo terminó su pedido. Solo escucha eventos: nadie lo llama. | — |

Los servicios se anotan en Eureka al arrancar, y el gateway los busca ahí por nombre:

![Panel de Eureka con el gateway, el catálogo y pedidos registrados](docs/eureka.png)

Cada servicio tiene **su propia base de datos** y nadie más la toca: si pedidos necesita algo del catálogo, se lo pide al catálogo. Por eso el catálogo usa MongoDB y pedidos PostgreSQL, cada uno con lo que mejor le sirve.

Adentro, cada servicio separa capas como en una arquitectura hexagonal:

* `dominio`: las reglas en Java puro. Un `Producto` o un `Pedido` no se pueden construir en un estado inválido.
* `aplicacion`: los casos de uso.
* `infraestructura`: los adaptadores a MongoDB o JPA, que implementan los puertos del dominio.
* `api`: controladores REST, DTOs y errores en formato Problem Details (RFC 9457).

## Comunicación entre servicios

Al crear un pedido, `pedidos-service` le pide al catálogo los productos en **una sola llamada** (`GET /api/productos?ids=a,b,c`) con un cliente declarativo de **OpenFeign**, que encuentra al catálogo por su nombre en Eureka. Con la respuesta:

* rechaza el pedido con **422** si algún producto no existe, nombrándolos a todos;
* lo rechaza con **409** si no alcanza el stock;
* guarda en cada ítem el **precio del momento**, así un cambio de precio posterior no altera pedidos ya hechos, y calcula el total.

Esta consulta no reserva nada, solo rechaza rápido lo imposible: entre la consulta y la compra otro pedido podría llevarse el último. Quien reserva de verdad es el catálogo, en la [saga del pedido](#saga-del-pedido).

### Qué pasa si el catálogo falla

La llamada está protegida con **Resilience4j** ([configuración](pedidos-service/src/main/resources/application.yml)):

| Mecanismo | Comportamiento |
| --- | --- |
| Timeouts | 1 s para conectar y 2 s para responder: un catálogo lento no cuelga a pedidos. |
| Reintentos | Hasta 3 intentos con espera exponencial (200 ms, 400 ms), solo ante errores 5xx o de red. Un 4xx no se reintenta. Es seguro porque la consulta es un GET sin efectos. |
| Circuit breaker | Si de las últimas llamadas (al menos 5) falla la mitad, se abre: durante 10 s los pedidos fallan al instante con **503**, sin llamar al catálogo, y después deja pasar 2 llamadas de prueba. |

El reintento envuelve al circuit breaker, así cada intento cuenta en su ventana; con el circuito abierto no se reintenta. El estado del breaker se ve en `/actuator/health` de pedidos sin marcar al servicio como caído: pedidos sigue sano aunque el catálogo no.

## Saga del pedido

Un pedido toca dos bases de datos (PostgreSQL de pedidos y MongoDB del catálogo), y no hay una transacción que abarque las dos. Por eso se resuelve con una **Saga coreografiada**: cada servicio hace su parte en su propia transacción y avisa con un evento en **Kafka**; no hay un orquestador central.

```mermaid
sequenceDiagram
  actor Cliente
  participant P as pedidos
  participant K as Kafka
  participant C as catálogo
  participant N as notificaciones
  Cliente->>P: POST /api/pedidos
  P-->>Cliente: 201, PENDIENTE
  P->>K: PedidoCreado
  K->>C: PedidoCreado
  alt alcanza el stock de todo el pedido
    C->>K: StockReservado
    K->>P: StockReservado
    P->>K: PedidoConfirmado
  else falta stock de algún producto
    C->>K: StockRechazado (motivo)
    K->>P: StockRechazado
    P->>K: PedidoRechazado
  end
  K->>N: PedidoConfirmado o PedidoRechazado
  N-->>Cliente: aviso
```

* El catálogo reserva **todo el pedido o nada**, en una transacción de MongoDB (por eso Mongo corre como replica set). El descuento filtra por `stock >= cantidad` en la misma operación: aunque dos pedidos compitan por el último producto, el stock nunca queda negativo y uno de los dos se rechaza.
* **Compensación:** `POST /api/pedidos/{id}/cancelacion` cancela un pedido pendiente o confirmado y publica `PedidoCancelado`; si el catálogo había reservado stock, lo devuelve. Si la respuesta del catálogo llega después de cancelar, pedidos la ignora.
* Los eventos de un mismo pedido usan su id como clave, así caen en la misma partición y se procesan **en orden**: el catálogo nunca ve la cancelación antes que el pedido.

### Que ningún evento se pierda: outbox

Guardar el pedido y publicar en Kafka son dos operaciones; si el servicio se cae entre una y otra, queda un pedido sin evento o un evento sin pedido. Con el patrón **Transactional Outbox**, el evento se guarda en una tabla `outbox` (o colección, en el catálogo) **en la misma transacción** que el cambio de negocio, y un proceso aparte lo publica en Kafka y lo marca como enviado. En pedidos, el relay toma los pendientes con `FOR UPDATE SKIP LOCKED`, así varias instancias publican a la vez sin pisarse.

### Que un evento repetido no haga daño: idempotencia

El outbox garantiza entrega **al menos una vez**: si el relay se cae después de publicar y antes de marcar, el evento sale de nuevo. Por eso cada consumidor tolera repetidos:

| Consumidor | Cómo reconoce un repetido |
| --- | --- |
| Catálogo | Guarda una reserva por pedido, con el id del pedido como `_id`: no reserva ni devuelve dos veces. |
| Pedidos | Solo un pedido `PENDIENTE` acepta la respuesta del catálogo. Una columna `version` evita que dos cambios simultáneos se pisen. |
| Notificaciones | Recuerda los últimos `evento-id` que avisó, para no mandar dos veces el mismo mail. |

Un evento que falla se reintenta con espera creciente (0,5 s, 1 s, 2 s, 4 s). Si no se recupera, va a un tópico `.DLT` (dead letter) para revisarlo a mano, sin frenar a los demás. Un mensaje mal formado va directo, porque reintentarlo no lo arregla.

Cada servicio lee de los eventos solo los campos que usa e ignora el resto, sin compartir clases: un servicio puede agregar campos a sus eventos sin romper a los otros.

## Observabilidad: seguir un pedido

Un pedido pasa por cinco servicios, dos bases de datos y tres eventos de Kafka. Con **tracing distribuido** (Micrometer Tracing con Brave) cada paso deja un *span*, y todos los spans de un mismo pedido comparten un `traceId`. **Zipkin** los junta y muestra el recorrido completo, con cuánto tardó cada parte:

![Traza de un pedido en Zipkin: del gateway a pedidos, la llamada al catálogo y la saga por Kafka hasta notificaciones](docs/traza-zipkin.png)

* **HTTP:** el gateway, pedidos, el cliente Feign y el catálogo pasan el contexto en el encabezado W3C `traceparent`.
* **Kafka:** el contexto viaja en los encabezados del mensaje, y cada consumidor continúa la traza del productor.
* **A través del outbox:** el evento se publica después, desde el relay, y ahí la traza se cortaría. Para que no pase, al guardar el evento en el outbox se guarda también el contexto de la traza, y el relay publica con un span hijo de ese contexto. Así la saga entera, hasta el mail de notificaciones, queda en **una sola traza** con el request que la empezó.
* **Logs:** cada línea de log lleva `traceId-spanId`; con el `traceId` de un error se encuentra su traza en Zipkin.
* **Sin ruido:** se descartan los healthchecks del actuator, las consultas del gateway a Eureka y las vueltas del relay que no publican nada.

En desarrollo se registran todas las trazas (`management.tracing.sampling.probability: 1.0`); en producción se muestrearía una parte.

## Seguridad: quién puede hacer qué

Los usuarios inician sesión en **Keycloak**, un servidor de identidad que emite tokens JWT con los roles de cada uno. La API no maneja contraseñas: solo verifica que el token esté firmado por Keycloak, no esté vencido y lo haya emitido el realm `capypedidos`.

| Quién | Qué puede hacer |
| --- | --- |
| Cualquiera, sin iniciar sesión | Ver el catálogo |
| `CLIENTE` | Hacer pedidos, y ver y cancelar **solo los suyos** |
| `ADMIN` | Crear, editar, reponer y dar de baja productos, y ver y cancelar los pedidos de todos. No compra: para eso se usa una cuenta de cliente |

* **El gateway valida primero:** un request sin permiso se corta en la entrada y no llega a ningún servicio. El token sigue viaje en el encabezado `Authorization`.
* **Cada servicio vuelve a validar** (defensa en profundidad): si alguien llega a pedidos o al catálogo sin pasar por el gateway, igual necesita un token válido.
* **Quien administra no compra con esa cuenta:** crear un pedido exige el rol `CLIENTE`. Separar las cuentas deja claro quién hizo cada cosa y le da a cada una solo los permisos que necesita. La tienda tampoco le muestra el carrito a un administrador, pero eso es comodidad: la regla la aplican el gateway y pedidos.
* **Cada pedido tiene dueño:** se guarda el id del usuario en Keycloak (el `sub` del token). Si un cliente pide el pedido de otro, la respuesta es **404 y no 403**: un 403 confirmaría que ese pedido existe.
* **Login sin secretos en el navegador:** la tienda web y Swagger UI inician sesión con el flujo *authorization code* con **PKCE**, con un cliente público de Keycloak.
* Los roles de Keycloak viajan en el claim `realm_access.roles`; un conversor los traduce a los roles de Spring Security (`ROLE_CLIENTE`, `ROLE_ADMIN`).

Un detalle que apareció en la prueba de punta a punta: al recrear el contenedor de Keycloak con otra IP, el gateway seguía buscándolo en la vieja y rechazaba todos los tokens. El resolvedor DNS de Netty guardaba la dirección 10 minutos (el TTL de Docker). El gateway ahora le pide las claves a Keycloak con el resolvedor de Java, que la vuelve a consultar a los 30 segundos.

## Tienda web

La tienda está hecha con **Angular 22 y Angular Material**, la implementación de Google de **Material Design 3**: los colores, la tipografía y las formas salen del tema de Material, sin estilos inventados. Está en [`web/`](web).

* **Catálogo y carrito:** el catálogo es público; para comprar hay que iniciar sesión. El carrito se guarda en el navegador, así que sobrevive al ir y volver del login de Keycloak.
* **La saga, en vivo:** el pedido se crea pendiente y la reserva de stock pasa después, por Kafka. "Mis pedidos" vuelve a consultar mientras quede alguno pendiente, y se ve cómo pasa a confirmado, o a rechazado con el motivo, sin recargar la página.
* **Lo que muestra depende del rol:** un administrador ve los pedidos de todos, da de alta productos, y repone, edita o da de baja cada uno desde su tarjeta, sin carrito.
* **Dar de baja no borra:** el producto sale del catálogo y ya no se puede comprar, pero los pedidos que lo tienen lo siguen mostrando. Se puede deshacer desde el aviso o reactivar después, desde la lista de dados de baja. Pedidos rechaza un producto dado de baja al crear el pedido, y el catálogo lo vuelve a controlar al reservar el stock, por si se dio de baja en el medio.
* **Editar no toca el stock:** cambia nombre, descripción y precio; el stock cambia solo con reposiciones y pedidos, así no se pisan. Los pedidos ya hechos guardan el precio con el que se compró. Si el alta repite el nombre de un producto, la tienda ofrece reponer ese producto. Con pocas unidades, la tarjeta avisa cuántas quedan.
* **Modo oscuro:** claro, oscuro o el del sistema, desde un botón de la barra. Material 3 trae los dos juegos de colores, así que cambiar de modo es cambiar el `color-scheme` de la página.
* **Cuenta propia en un paso:** el login permite registrarse o entrar con GitHub, Google o Microsoft (ver [cómo prenderlos](#crear-una-cuenta-o-entrar-con-github-google-o-microsoft)).
* **El login también es Material:** Keycloak usa un tema propio ([`keycloak/temas/capypedidos`](keycloak/temas/capypedidos)) con los mismos colores, tipografía y formas que la tienda, y respeta el modo elegido: la tienda lo guarda en una cookie de `localhost`, que también le llega a Keycloak en el puerto 8180.
* **Errores claros:** si no alcanza el stock o el catálogo no responde, la app muestra el detalle que manda el servicio en formato Problem Details.
* **Un solo origen:** nginx sirve la app y le pasa `/api` al gateway, así que el navegador nunca hace un request a otro dominio y no hace falta configurar CORS. nginx resuelve el nombre del gateway en cada pedido, para no quedarse con una IP vieja si el contenedor se recrea: el mismo problema que tuvo el gateway con Keycloak.

![Catálogo de la tienda web, sin iniciar sesión](docs/tienda-catalogo.png)

![Carrito con dos productos y el total, listo para confirmar el pedido](docs/tienda-carrito.png)

![Diálogo de alta de producto, solo para administradores](docs/tienda-nuevo-producto.png)

![La tienda en modo oscuro: Mis pedidos con un pedido cancelado, uno confirmado y uno rechazado](docs/tienda-oscuro.png)

<img src="docs/tienda-movil.png" alt="La tienda en un celular" width="300" />

## Cómo correrlo

Requisito: Docker.

```bash
docker compose up --build
```

La primera vez tarda unos minutos en compilar las imágenes. Después:

* **Tienda web: http://localhost:4200**
* API, a través del gateway: http://localhost:8080
* Documentación interactiva (Swagger UI) de todas las APIs: http://localhost:8080/swagger-ui.html
* Panel de Eureka, con los servicios registrados: http://localhost:8761
* Zipkin, con la traza de cada request: http://localhost:9411
* Keycloak, con la consola de administración: http://localhost:8180 (usuario y contraseña: `admin`)

Usuarios de prueba del realm `capypedidos` (la contraseña es igual al usuario):

| Usuario | Rol |
| --- | --- |
| `clara` | `CLIENTE` |
| `bruno` | `CLIENTE` |
| `admin` | `ADMIN` |

### Crear una cuenta o entrar con GitHub, Google o Microsoft

En la pantalla de login, **Registrarse** crea una cuenta nueva, que entra con el rol `CLIENTE`. Las cuentas viven en Keycloak dentro del contenedor: se pierden si se recrea.

Entrar con GitHub, Google o Microsoft necesita una app OAuth registrada en cada proveedor, con su `client_id` y su secreto. Vienen apagados; para prender uno:

1. Copiá [`.env.example`](.env.example) como `.env`. El `.env` no se sube al repositorio.
2. Registrá la app en el proveedor con la URL de vuelta que indica el archivo, por ejemplo `http://localhost:8180/realms/capypedidos/broker/github/endpoint`.
3. Completá el id y el secreto, poné `GITHUB_HABILITADO=true` (o el que corresponda) y recreá Keycloak: `docker compose up -d --force-recreate keycloak`.

El botón aparece solo en los proveedores habilitados. Quien entra por primera vez con uno de ellos queda registrado como `CLIENTE`, igual que con el formulario. Keycloak toma los valores del `.env` al importar el realm: el archivo del realm tiene marcadores como `${GITHUB_CLIENT_ID}`, nunca las claves.

Si ya lo habías levantado antes de la fase 7, recreá Keycloak para que importe el realm con la dirección y el tema de la tienda: `docker compose up -d --force-recreate keycloak`.

Las contraseñas del `docker-compose.yml` y del realm son solo para desarrollo local. Para cambiar las de PostgreSQL y de la consola de Keycloak, definí `POSTGRES_PASSWORD` y `KEYCLOAK_ADMIN_PASSWORD` en un archivo `.env`.

### Probarlo desde Swagger UI

En http://localhost:8080/swagger-ui.html elegí la API en el selector de arriba y tocá **Authorize**:

![Swagger UI del gateway con la API de pedidos y el botón Authorize](docs/swagger-ui.png)

Se abre el login de Keycloak. Entrá con `clara` / `clara`:

![Login de Keycloak con el tema de Material, con GitHub, Google y Microsoft habilitados](docs/keycloak-login.png)

Desde ahí, "Try it out" llama a la API con tu token. Por ejemplo, después de crear un pedido, "Listar pedidos" muestra solo los de Clara, ya confirmados por la saga:

![Respuesta de Listar pedidos en Swagger UI: el pedido de Clara en estado CONFIRMADO](docs/swagger-pedidos.png)

### Probarlo desde la terminal

```bash
# Pedirle un token a Keycloak (el cliente capypedidos-pruebas acepta usuario y contraseña;
# es solo para desarrollo). Necesita jq; si no lo tenés, copiá el access_token a mano.
token() {
  curl -s -X POST http://localhost:8180/realms/capypedidos/protocol/openid-connect/token \
    -d client_id=capypedidos-pruebas -d grant_type=password -d username="$1" -d password="$1" | jq -r .access_token
}
ADMIN=$(token admin)
CLARA=$(token clara)

# Crear un producto: solo un administrador
curl -i -X POST http://localhost:8080/api/productos \
  -H "Authorization: Bearer $ADMIN" -H "Content-Type: application/json" \
  -d '{"nombre": "Yerba mate", "descripcion": "1 kg", "precio": 4500.50, "stock": 12}'

# Reponer stock: suma unidades a un producto que ya existe. Crear otro con el mismo nombre
# responde 409, sin distinguir mayúsculas, acentos ni espacios de más, con el id del existente.
curl -X POST http://localhost:8080/api/productos/<id-del-producto>/reposiciones \
  -H "Authorization: Bearer $ADMIN" -H "Content-Type: application/json" -d '{"cantidad": 20}'

# Editar (sin tocar el stock), dar de baja y reactivar
curl -X PUT http://localhost:8080/api/productos/<id-del-producto> \
  -H "Authorization: Bearer $ADMIN" -H "Content-Type: application/json" \
  -d '{"nombre": "Yerba mate", "descripcion": "1 kg, con palo", "precio": 4800}'
curl -X POST http://localhost:8080/api/productos/<id-del-producto>/baja -H "Authorization: Bearer $ADMIN"
curl -X DELETE http://localhost:8080/api/productos/<id-del-producto>/baja -H "Authorization: Bearer $ADMIN"

# Ver el catálogo no requiere token
curl http://localhost:8080/api/productos

# Crear un pedido como Clara (usá el id del producto que devolvió el primer comando).
# La respuesta trae el precio unitario de cada ítem y el total, y el estado PENDIENTE.
curl -i -X POST http://localhost:8080/api/pedidos \
  -H "Authorization: Bearer $CLARA" -H "Content-Type: application/json" \
  -d '{"items": [{"productoId": "<id-del-producto>", "cantidad": 2}]}'

# Un momento después el catálogo ya respondió: CONFIRMADO, o RECHAZADO con el motivo
curl http://localhost:8080/api/pedidos/<id-del-pedido> -H "Authorization: Bearer $CLARA"

# Bruno no lo puede ver: para él, ese pedido no existe (404)
curl -i http://localhost:8080/api/pedidos/<id-del-pedido> -H "Authorization: Bearer $(token bruno)"

# Cancelarlo devuelve el stock al catálogo
curl -X POST http://localhost:8080/api/pedidos/<id-del-pedido>/cancelacion -H "Authorization: Bearer $CLARA"

# El aviso al cliente, como mail simulado. El primer valor entre corchetes es el traceId:
# buscalo en Zipkin (http://localhost:9411) para ver el recorrido completo del pedido.
docker compose logs notificaciones-service | grep "mail simulado"
```

### Tests

Cada servicio se prueba por separado. Los tests de integración levantan MongoDB, PostgreSQL y Kafka de verdad con Testcontainers, así que necesitan Docker. Los de la saga publican un evento en Kafka y verifican el resultado en la base y el evento de respuesta. El cliente del catálogo, con sus reintentos y su circuit breaker, se prueba contra un catálogo simulado con WireMock. Otros tests verifican que el evento publicado continúa la traza del request o del evento que lo originó. Los de seguridad prueban cada regla de acceso: sin token, con el rol equivocado, el pedido de otro cliente y, en el gateway, tokens falsificados, vencidos o de otro emisor, firmados con una clave de prueba.

```bash
cd catalogo-service && ./mvnw verify
```

`verify` corre los tests y deja el informe de cobertura de JaCoCo en `target/site/jacoco/index.html`.

La tienda web tiene sus propios tests con Vitest: los componentes se prueban con un servidor HTTP simulado y una sesión de Keycloak de prueba, incluida la consulta repetida mientras un pedido sigue pendiente.

```bash
cd web && npm ci && npx ng test --watch=false --coverage
```

## Calidad

* **Integración continua:** en cada push y pull request, [GitHub Actions](.github/workflows/ci.yml) compila y prueba cada servicio en paralelo, con Testcontainers sobre el Docker del runner, y construye todas las imágenes de `docker-compose.yml`. La tienda web pasa por Prettier, sus tests y el build de producción. El resumen de cada corrida muestra la cobertura por servicio.
* **Cobertura:** JaCoCo mide cada servicio, y en catálogo, pedidos y notificaciones el build **falla si la cobertura de líneas baja del 85 %**. Hoy está por encima del 90 % en los tres. La tienda web exige el 85 % de líneas y tiene más del 95 %. Discovery y gateway quedan afuera del mínimo porque casi no tienen código propio: son configuración.
* **Documentación OpenAPI:** catálogo y pedidos generan su especificación con springdoc, con ejemplos y todas las respuestas de error en formato Problem Details. El gateway las reúne en un solo Swagger UI, y "Try it out" llama a la API a través del gateway, igual que un cliente real. Un test por servicio verifica que la especificación siga describiendo los endpoints y sus errores.

## Plan por fases

- [x] **Fase 1. Esqueleto:** Eureka, API Gateway, catálogo con MongoDB y pedidos con PostgreSQL, todo con Docker Compose.
- [x] **Fase 2. Comunicación síncrona:** pedidos consulta precio y stock en el catálogo con OpenFeign, con timeouts, reintentos y circuit breaker de Resilience4j.
- [x] **Fase 3. Comunicación asíncrona:** Kafka y una Saga coreografiada para reservar stock (`PedidoCreado` → `StockReservado` o `StockRechazado`), con outbox, consumidores idempotentes, compensación al cancelar y un servicio de notificaciones.
- [x] **Fase 4. Calidad:** CI con GitHub Actions, cobertura con JaCoCo con un mínimo exigido y documentación OpenAPI reunida en el gateway.
- [x] **Fase 5. Observabilidad:** tracing distribuido con Micrometer y Zipkin, para seguir un pedido a través de todos los servicios, incluso a través del outbox.
- [x] **Fase 6. Seguridad:** login con Keycloak y tokens JWT validados en el gateway y en cada servicio, con roles y pedidos que solo ve su dueño.
- [x] **Fase 7. Tienda web:** Angular con Angular Material (Material Design 3): catálogo, carrito, seguimiento de la saga en vivo, alta de productos y modo oscuro, servida por nginx, con el login de Keycloak en el mismo estilo.

## Stack

Java 21 · Spring Boot 4.2 · Spring Cloud 2026.0 (Gateway, Netflix Eureka, OpenFeign) · Spring Security (OAuth2 Resource Server) · Keycloak · Resilience4j · Apache Kafka (Spring for Apache Kafka) · Micrometer Tracing · Zipkin · Spring Data MongoDB · Spring Data JPA · PostgreSQL 18 · MongoDB 8 · Flyway · springdoc-openapi · JUnit 5 · Testcontainers · WireMock · JaCoCo · Angular 22 · Angular Material (Material 3) · keycloak-js · Vitest · nginx · Docker Compose · GitHub Actions
