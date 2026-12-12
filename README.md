# CapyPedidos

Tienda con pedidos armada como **microservicios** con Java 21, Spring Boot 4 y Spring Cloud. Es un proyecto de aprendizaje: cada fase suma una pieza típica de una arquitectura de microservicios, con tests contra bases de datos reales.

## Arquitectura

```mermaid
flowchart LR
  cliente["Cliente"] --> gateway["api-gateway<br/>Spring Cloud Gateway :8080"]
  gateway -->|"/api/productos"| catalogo["catalogo-service"]
  gateway -->|"/api/pedidos"| pedidos["pedidos-service"]
  pedidos -->|"OpenFeign + Resilience4j"| catalogo
  catalogo --> mongo[("MongoDB")]
  pedidos --> postgres[("PostgreSQL")]
  catalogo -. se registra .-> eureka["discovery-service<br/>Eureka :8761"]
  pedidos -. se registra .-> eureka
  gateway -. busca instancias .-> eureka
```

| Servicio | Qué hace | Base de datos |
| --- | --- | --- |
| `discovery-service` | Registro de servicios (Eureka): cada servicio se anota al arrancar y el gateway los encuentra por nombre, sin direcciones fijas. | — |
| `api-gateway` | Único punto de entrada. Rutea cada pedido HTTP al servicio que corresponde y reparte la carga entre sus instancias. | — |
| `catalogo-service` | Productos, precios y stock. | MongoDB |
| `pedidos-service` | Pedidos y su estado. Toma precio y stock del catálogo. | PostgreSQL, con migraciones de Flyway |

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

Todavía no reserva el stock: entre la consulta y la compra otro pedido podría llevarse el último. Eso se resuelve en la fase 3 con una Saga.

### Qué pasa si el catálogo falla

La llamada está protegida con **Resilience4j** ([configuración](pedidos-service/src/main/resources/application.yml)):

| Mecanismo | Comportamiento |
| --- | --- |
| Timeouts | 1 s para conectar y 2 s para responder: un catálogo lento no cuelga a pedidos. |
| Reintentos | Hasta 3 intentos con espera exponencial (200 ms, 400 ms), solo ante errores 5xx o de red. Un 4xx no se reintenta. Es seguro porque la consulta es un GET sin efectos. |
| Circuit breaker | Si de las últimas llamadas (al menos 5) falla la mitad, se abre: durante 10 s los pedidos fallan al instante con **503**, sin llamar al catálogo, y después deja pasar 2 llamadas de prueba. |

El reintento envuelve al circuit breaker, así cada intento cuenta en su ventana; con el circuito abierto no se reintenta. El estado del breaker se ve en `/actuator/health` de pedidos sin marcar al servicio como caído: pedidos sigue sano aunque el catálogo no.

## Cómo correrlo

Requisito: Docker.

```bash
docker compose up --build
```

La primera vez tarda unos minutos en compilar las imágenes. Después:

* API, a través del gateway: http://localhost:8080
* Panel de Eureka, con los servicios registrados: http://localhost:8761

Las contraseñas del `docker-compose.yml` son solo para desarrollo local. Para cambiar la de PostgreSQL, definí `POSTGRES_PASSWORD` en un archivo `.env`.

### Probarlo

```bash
# Crear un producto
curl -i -X POST http://localhost:8080/api/productos \
  -H "Content-Type: application/json" \
  -d '{"nombre": "Yerba mate", "descripcion": "1 kg", "precio": 4500.50, "stock": 12}'

# Listar productos
curl http://localhost:8080/api/productos

# Crear un pedido (usá el id del producto que devolvió el primer comando).
# La respuesta trae el precio unitario de cada ítem y el total.
curl -i -X POST http://localhost:8080/api/pedidos \
  -H "Content-Type: application/json" \
  -d '{"items": [{"productoId": "<id-del-producto>", "cantidad": 2}]}'
```

### Tests

Cada servicio se prueba por separado. Los tests de integración levantan MongoDB o PostgreSQL de verdad con Testcontainers, así que necesitan Docker. El cliente del catálogo, con sus reintentos y su circuit breaker, se prueba contra un catálogo simulado con WireMock.

```bash
cd catalogo-service && ./mvnw test
```

## Plan por fases

- [x] **Fase 1. Esqueleto:** Eureka, API Gateway, catálogo con MongoDB y pedidos con PostgreSQL, todo con Docker Compose.
- [x] **Fase 2. Comunicación síncrona:** pedidos consulta precio y stock en el catálogo con OpenFeign, con timeouts, reintentos y circuit breaker de Resilience4j.
- [ ] **Fase 3. Comunicación asíncrona:** Kafka y una Saga coreografiada para reservar stock (`PedidoCreado` → `StockReservado` o `StockRechazado`), y un servicio de notificaciones.
- [ ] **Fase 4. Calidad:** CI con GitHub Actions, cobertura con JaCoCo y documentación OpenAPI.
- [ ] **Fase 5. Observabilidad:** tracing distribuido con Micrometer y Zipkin, para seguir un pedido a través de todos los servicios.

## Stack

Java 21 · Spring Boot 4.2 · Spring Cloud 2026.0 (Gateway, Netflix Eureka, OpenFeign) · Resilience4j · Spring Data MongoDB · Spring Data JPA · PostgreSQL 18 · MongoDB 8 · Flyway · JUnit 5 · Testcontainers · WireMock · Docker Compose
