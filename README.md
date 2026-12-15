# Punto & Papel

Sistema de inventario y ventas para una papelería ficticia.

## Estado actual

Proyecto en desarrollo. Actualmente incluye:

- Registro y búsqueda de productos.
- Entradas y salidas de inventario.
- Registro de ventas y cálculo de totales.
- API REST con registro, consulta y actualización de productos.
- Persistencia de productos en PostgreSQL y migraciones versionadas con Flyway.
- Pruebas unitarias y pruebas de controladores con JUnit.

## Tecnologías

- Java 21
- Maven
- Spring Boot 3.4.5
- JUnit 5
- Spring MVC
- Spring Data JPA / Hibernate
- PostgreSQL 17
- Flyway

Los productos y las ventas ya se guardan en PostgreSQL mediante transacciones.

## Ejecutar las pruebas

```bash
mvn test
```

## Configuración y respaldos

Para iniciar la aplicación con Docker, copia `.env.example` a `.env`, cambia
`DB_PASSWORD` y, si todavía no existe un administrador, define
`ADMIN_INICIAL_USUARIO` y `ADMIN_INICIAL_PASSWORD`. La contraseña inicial solo
se aplica cuando no hay ningún administrador activo.

El script `scripts/postgres-backup.sh` crea respaldos portables de PostgreSQL:

```bash
scripts/postgres-backup.sh backup
scripts/postgres-backup.sh list
```

Una restauración reemplaza los datos actuales y requiere una confirmación
explícita para evitar accidentes:

```bash
RESTORE_CONFIRM=punto_papel scripts/postgres-backup.sh restore .local/backups/punto_papel_YYYYMMDD_HHMMSS.dump
```

Los respaldos se guardan en `.local/backups`, una carpeta excluida de Git.
En producción usa secretos gestionados y ejecuta respaldos periódicos fuera del
servidor de la aplicación.

### Publicar en Render

El archivo `render.yaml` define un servicio Docker y una base PostgreSQL
administrada. En Render selecciona **New > Blueprint**, conecta el repositorio
`jimenamfdz/punto-papel` y confirma la rama `main`. Completa en el Dashboard los
valores secretos `ADMIN_INICIAL_USUARIO` y `ADMIN_INICIAL_PASSWORD`; no los
escribas en GitHub. Render termina TLS delante del servicio y proporciona una
URL HTTPS automática. El contenedor acepta la variable `PORT` de Render y
convierte su URL `postgres://` al formato JDBC que usa Spring.

## Endpoints actuales

- `GET /api/saludo`
- `GET /api/compras/proveedores` y `POST /api/compras/proveedores` — consultar o crear proveedores.
- `PUT /api/compras/proveedores/{id}` — actualizar nombre y contacto.
- `GET /api/compras/productos` — consultar existencias y costos promedio.
- `PATCH /api/compras/costo-inicial` — asignar el costo por unidad de existencias sin costo.
- `GET /api/compras` y `POST /api/compras` — consultar las últimas 50 entradas o registrar una compra.
- `GET /api/panel` — resumen administrativo de los últimos siete días y alertas actuales.
- `GET /api/reportes/exportar` — descarga un libro Excel con resumen, ventas, compras e inventario.
- `GET /api/productos` — admite el filtro opcional `?categoria=Escritura`
- `POST /api/productos`
- `GET /api/productos/{id}` — consulta un producto por su identificador UUID.
- `PUT /api/productos/{id}` — actualiza nombre, precio y existencias conservando el ID.
- `GET /api/productos/stock-bajo` — consulta productos en o por debajo de su stock mínimo.
- `PATCH /api/productos/{id}/stock-minimo` — configura el stock mínimo de un producto.
- `POST /api/ventas/carrito` — cobra varios productos en efectivo en una sola operación.
- `POST /api/ventas/productos/{productoId}` — registra una venta y descuenta existencias.
- `GET /api/ventas` — consulta el historial de ventas, con filtros opcionales.
- `GET /api/ventas/{id}/ticket` — genera el PDF del cobro o de una venta individual.
- `GET /api/ventas/resumen` — devuelve totales y desglose agrupado por producto.

## Flujo de ramas

`main` contiene la versión estable. Cada función nueva se desarrolla en una rama
`feature/...`, se prueba y después se integra mediante un Pull Request.

### Resumen de la tienda

Al iniciar sesión como administrador, el panel muestra los ingresos brutos en
pesos, las operaciones y las unidades de hoy. Cada carrito cuenta como una
operación. Los días se calculan de medianoche a medianoche en Ciudad de México.

La gráfica muestra los ingresos de hoy y los seis días anteriores, incluidos los
días sin ventas. El ranking ordena hasta cinco productos por unidades vendidas en
ese periodo. Los filtros del historial no cambian estos indicadores.

### Exportar reportes a Excel

En el panel administrativo selecciona las fechas opcionales y pulsa **Descargar
Excel**. El periodo incluye ambos días. Si dejas las fechas vacías, se exportan
los últimos siete días en hora de Ciudad de México. El archivo contiene estas hojas

- `Resumen` con ingresos, costo de ventas, utilidad bruta, compras y unidades sin costo.
- `Ventas` con cada línea vendida, su cobro, ingresos, costo histórico y utilidad.
- `Compras` con proveedor, producto, cantidad, costo unitario y total.
- `Inventario` con existencias, mínimos, costo promedio, valor a costo y valor a precio de venta.

Solo los administradores pueden descargar reportes. Si una venta todavía no tiene
costo registrado, la utilidad del resumen queda como `Pendiente` y esa línea lo
indica en la hoja `Ventas`.

**Por reponer** muestra primero los productos con menos existencias, hasta cuatro.
**Ver en inventario** abre el catálogo filtrado con todas las alertas, incluidos
los agotados. El panel se actualiza al registrar o modificar productos y al
cobrar en la misma sesión. Pulsa **Actualizar** para ver ventas de otras cajas.

### Proveedores, compras y utilidad bruta

Solo los administradores pueden abrir **Proveedores y compras** y consultar costos.

1. Agrega el nombre del proveedor y, si lo tienes, su teléfono o correo.
2. Selecciona el producto. Si ya hay existencias sin costo, captura su costo promedio
   por unidad antes de vender o reponer. Para un artículo nuevo puedes empezar con
   cero existencias y registrar su primera compra.
3. Elige el proveedor, escribe las unidades recibidas y el costo por unidad en MXN.
   Revisa el importe y pulsa **Registrar compra** una vez por producto.

La entrada y las existencias se guardan juntas. El historial conserva el nombre
del proveedor y del producto al comprar. Con 8 piezas a $3 y una entrada de
8 piezas a $5, el costo promedio ponderado resulta de dividir $64 entre 16 piezas.
Al agotarse el producto, la siguiente compra establece el nuevo costo. Un aumento
manual desde el catálogo deja el costo del inventario pendiente de captura.

El panel muestra la utilidad bruta de hoy y de los últimos siete días. Se resta
de los ingresos el costo de las unidades vendidas, sin descontar gastos operativos.
Cada venta conserva su costo de ese momento. Si hay ventas sin costo, el periodo
aparece como **Pendiente**. Asignar un costo inicial solo afecta las ventas futuras.

### Buscar productos en el catálogo

En **Productos** puedes combinar la búsqueda parcial por nombre, la categoría y
**Solo stock bajo**. Este último incluye los artículos agotados y los que están
en su mínimo o por debajo. **Limpiar filtros** vuelve a mostrar el catálogo
completo. Estos filtros no afectan las ventas ni su historial.

Como administrador puedes escribir una categoría o reutilizar una sugerencia.
La API acepta `categoria` en el registro y la edición (máximo 100 caracteres).
En una actualización, omitir el campo conserva la categoría y enviar `""` la borra.

### Registrar y consultar un producto por ID

Inicia la aplicación con la configuración de PostgreSQL indicada abajo y registra un producto:

```bash
curl -X POST http://localhost:8080/api/productos \
  -H 'Content-Type: application/json' \
  -d '{"nombre":"Cuaderno","precio":20.0,"existencias":10}'
```

La respuesta incluye un `id` generado automáticamente, además de `nombre`, `precio`
y `existencias`. El listado de productos también incluye este identificador.
Dos productos pueden tener el mismo nombre y tendrán IDs diferentes.

Copia el `id` de la respuesta y úsalo en la consulta:

```bash
curl -i http://localhost:8080/api/productos/REEMPLAZA_CON_EL_ID
```

La consulta devuelve `200 OK` y el producto si existe, `404 Not Found` si el UUID
no está registrado y `400 Bad Request` si el identificador tiene un formato inválido.

Los productos y sus IDs se conservan en PostgreSQL al reiniciar la aplicación.
La actualización se guarda dentro de una transacción.

### Actualizar un producto

Usa el ID de un producto ya registrado y envía los tres campos:

```bash
curl -i -X PUT http://localhost:8080/api/productos/REEMPLAZA_CON_EL_ID \
  -H 'Content-Type: application/json' \
  -d '{"nombre":"Cuaderno profesional","precio":45.5,"existencias":15}'
```

La respuesta es `200 OK` con el producto actualizado y su mismo `id`. El valor de
`existencias` reemplaza el total actual; no se suma al inventario. La consulta por
ID y el listado reflejan los nuevos datos. No se crea un producto adicional.

Si el ID no existe, devuelve `404 Not Found`. Un ID mal formado o datos inválidos
devuelven `400 Bad Request`. Si la actualización se rechaza, el producto conserva
todos sus valores anteriores.

### Cobrar un carrito

Un vendedor o administrador puede agregar productos, ajustar cantidades y quitar
artículos antes de confirmar. Al ingresar el efectivo en pesos mexicanos se indica
el faltante o el cambio. El carrito se descarta al cerrar sesión o recargar la página.
Si se interrumpe la conexión al cobrar, revisa el historial antes de volver a enviar
la venta para evitar duplicarla.

Ejemplo de cuerpo para `POST /api/ventas/carrito` con HTTP Basic. Sustituye los
identificadores por los de tu catálogo y los importes por los de la compra.

```json
{
  "articulos": [
    {"productoId": "b079df05-ef98-4ede-b229-00aca5ced64a", "cantidad": 2},
    {"productoId": "6afd95ba-e9ac-4bd4-8b02-c7ed1a03b99e", "cantidad": 1}
  ],
  "recibido": 100.00,
  "totalEsperado": 75.50
}
```

La respuesta 201 incluye el ID del cobro, fecha, total, recibido y cambio. El servidor
agrupa productos repetidos y calcula el total con los precios vigentes redondeados
a centavos. Si se envía `totalEsperado` y el total cambió, falta inventario o el pago
es insuficiente, se rechaza toda la compra sin descontar unidades.

La API del historial conserva una línea por producto. Las líneas de una misma compra
comparten `cobroId` y fecha. La pantalla y el resumen cuentan una sola operación.
Al filtrar por producto solo se suman las líneas correspondientes.

### Descargar o imprimir un ticket

Después de confirmar una compra, usa **Descargar PDF** o **Imprimir**. En la pestaña del PDF, elige el icono de impresora. Ambos
botones también aparecen en **Ventas recientes** para vendedores y administradores.
Si el navegador no abre la impresión, descarga el archivo e imprímelo desde el visor
de PDF. El diseño usa papel de 80 mm, pesos mexicanos y hora de Ciudad de México.

Para recuperar el comprobante por API, usa HTTP Basic y
`GET /api/ventas/{id}/ticket`. Envía el ID del cobro (`cobroId` en el historial)
o el ID de la venta si es individual. El ticket incluye la compra completa aunque
el historial esté filtrado por producto. Los nombres y precios corresponden al
momento de la venta. En ventas individuales sin datos de pago, el ticket indica
que no se registraron el efectivo y el cambio. Un folio inexistente devuelve 404.

### Registrar una venta individual

Envía el ID del producto y la cantidad que se vende:

```bash
curl -i -X POST http://localhost:8080/api/ventas/productos/REEMPLAZA_CON_EL_ID \
  -H 'Content-Type: application/json' \
  -d '{"cantidad":2}'
```

La respuesta es `201 Created` e incluye el ID de la venta, el producto, el precio
unitario, la cantidad, el total y la fecha. La cantidad se descuenta del inventario
dentro de la misma transacción que guarda la venta. La venta conserva el nombre y
precio vigentes en el momento de la operación.

Una cantidad cero, negativa, ausente o mayor que las existencias devuelve `400` y
no modifica el inventario ni crea una venta. Si el producto no existe, devuelve
`404`. El historial completo se consulta con `GET /api/ventas`.

Puedes filtrar el historial por producto y por fechas inclusivas:

```bash
curl 'http://localhost:8080/api/ventas?productoId=REEMPLAZA_CON_EL_ID&desde=2026-10-01&hasta=2026-10-31'
```

`productoId` usa un UUID. `desde` y `hasta` usan el formato `YYYY-MM-DD` y ambos
días se incluyen en la búsqueda. Los resultados se ordenan del más reciente al
más antiguo. Un rango invertido o una fecha con formato inválido devuelve `400`.

Para obtener el resumen general usa:

```bash
curl 'http://localhost:8080/api/ventas/resumen'
```

La respuesta contiene `totalVentas`, `unidadesVendidas`, `importeTotal` y
`porProducto`. Cada elemento de `porProducto` incluye el producto, sus unidades,
el importe acumulado y el número de operaciones. El resumen acepta los mismos
parámetros opcionales `productoId`, `desde` y `hasta` del historial.

### Validación del registro y la actualización de productos

Tanto `POST /api/productos` como `PUT /api/productos/{id}` requieren los tres campos:
`nombre`, `precio` y `existencias`.
El nombre no puede estar vacío ni contener solo espacios, el precio debe ser un
número finito mayor que cero y las existencias no pueden ser negativas. Las
existencias en cero son válidas. Los campos omitidos o con valor `null` se rechazan.

Los datos inválidos devuelven `400 Bad Request` con un mensaje en JSON y no agregan
ningún producto al inventario. Por ejemplo, al enviar un precio de cero:

```json
{"mensaje":"El precio debe ser mayor que cero."}
```

Si se omiten las existencias, la respuesta es:

```json
{"mensaje":"Las existencias son obligatorias."}
```

Un cuerpo vacío, JSON mal formado o un tipo de dato incompatible también devuelve
`400` con un mensaje que solicita un objeto JSON válido. Un ID con formato inválido
devuelve `400` con el mensaje `El ID del producto debe tener formato UUID.`

## Configurar PostgreSQL local

Se requieren Java 21 o posterior, Maven, Bash y PostgreSQL 17. En macOS con Homebrew:

```bash
brew install postgresql@17
bash scripts/postgres-local.sh start
```

El script crea una instancia exclusiva del proyecto en `.local/postgres`, escucha
solo en `localhost:5432` y usa contraseñas SCRAM para conexiones TCP. La conexión
administrativa por socket usa la identidad del usuario del sistema. Si ya tienes
otro servidor en ese puerto, detén esa instancia o usa tu instalación existente;
no ejecutes ambas en el mismo puerto. Para otra ruta de instalación, define `PG_BIN`.

En una instalación nueva, crea un usuario de aplicación sin privilegios de
administración y dos bases. Entra a PostgreSQL con:

```bash
/opt/homebrew/opt/postgresql@17/bin/psql -h /tmp -d postgres
```

Dentro de `psql`, ejecuta lo siguiente. `\password` pide la contraseña de forma
interactiva; no la escribas en los comandos SQL ni la publiques:

```sql
CREATE ROLE punto_papel LOGIN;
\password punto_papel
CREATE DATABASE punto_papel OWNER punto_papel;
CREATE DATABASE punto_papel_test OWNER punto_papel;
\q
```

Solo en una instalación nueva, copia `.env.example` a `.env` y configura la misma
contraseña. Si `.env` ya existe, conserva su configuración:

```bash
cp .env.example .env
chmod 600 .env
```

`.env` y `.local/` están excluidos de Git. No guardes credenciales en
`application.properties`. Las variables disponibles son:

| Variable | Uso |
| --- | --- |
| `DB_URL` | Conexión PostgreSQL; por defecto `jdbc:postgresql://localhost:5432/punto_papel` |
| `DB_USERNAME` | Usuario de aplicación; por defecto `punto_papel` |
| `DB_PASSWORD` | Contraseña obligatoria, sin valor predeterminado |
| `DB_INTEGRATION_TEST_URL` | Base exclusiva de pruebas: `jdbc:postgresql://localhost:5432/punto_papel_test` |

## Ejecutar la aplicación

Desde la carpeta del proyecto, con `.env` configurado:

```bash
bash scripts/postgres-local.sh start
set -a
source .env
set +a
mvn spring-boot:run
```

Después abre [http://localhost:8080](http://localhost:8080) para usar la interfaz
de inventario. Esta primera pantalla permite listar, registrar y editar productos;
los cambios se envían a la misma API REST y se guardan en PostgreSQL.

La interfaz se sirve desde `src/main/resources/static` y no requiere un servidor
frontend separado.

### Contraseñas

Cada usuario autenticado puede cambiar su contraseña desde **Mi cuenta**. El
cambio solicita la contraseña actual, conserva solo el hash BCrypt y cierra la
sesión para que la nueva credencial se use desde el siguiente acceso. Un
administrador puede restablecer la contraseña de otro usuario desde **Usuarios
y roles**. Esta recuperación operativa no envía contraseñas por correo; para
publicar un flujo de recuperación por email habrá que conectar un proveedor de
correo y guardar direcciones verificadas.

La pantalla web inicia con un formulario de acceso. Después del login conserva
las credenciales únicamente en `sessionStorage` para enviar HTTP Basic a las
llamadas protegidas; al cerrar sesión se eliminan. La interfaz también oculta
las acciones administrativas para usuarios con rol `VENDEDOR`.

Los administradores pueden gestionar cuentas mediante `GET /api/usuarios`,
`PATCH /api/usuarios/{id}/estado` con `{"activo":false}` y
`PATCH /api/usuarios/{id}/rol` con `{"rol":"VENDEDOR"}`. Estas rutas requieren
autenticación y el rol `ADMIN`.

## Usuarios y roles

La base de datos ya incluye la tabla `usuarios`, con nombre de usuario único,
contraseña almacenada como hash, estado activo y uno de estos roles: `ADMIN` o
`VENDEDOR`.

### Primer acceso

Si ya tienes un administrador activo, entra con esa cuenta. Si no hay ninguno,
configura un nombre nuevo y una contraseña temporalmente en la terminal antes
de iniciar la app. En macOS con zsh, carga primero las variables de la base y usa

```zsh
export ADMIN_INICIAL_USUARIO=encargada
read -rs "ADMIN_INICIAL_PASSWORD?Contraseña inicial (mínimo 8 caracteres): "
export ADMIN_INICIAL_PASSWORD
mvn spring-boot:run
```

Para Docker sustituye el último comando por `docker compose up --build`.
Una vez creada la cuenta, detén la app, ejecuta
`unset ADMIN_INICIAL_USUARIO ADMIN_INICIAL_PASSWORD` y vuelve a iniciarla sin
esas variables. La cuenta se conserva. Si ya existe un administrador activo,
el arranque ignora ambas variables. No se sobrescriben usuarios existentes.

### Crear más cuentas

En **Usuarios y roles** un administrador puede crear vendedores y administradores.
La API exige el rol `ADMIN` para `POST /api/usuarios`. Sin credenciales devuelve
401 y con una cuenta de vendedor devuelve 403. Ejemplo con HTTP Basic

```bash
curl -i -u encargada -X POST http://localhost:8080/api/usuarios \
  -H 'Content-Type: application/json' \
  -d '{"nombreUsuario":"ana","password":"secreto123","rol":"VENDEDOR"}'
```

La respuesta devuelve el identificador, nombre normalizado, rol, estado y fecha
de creación, pero nunca la contraseña ni su hash. Las contraseñas se almacenan
con BCrypt y los nombres de usuario duplicados (sin distinguir mayúsculas) se
rechazan.

El inicio de sesión se realiza con `POST /api/usuarios/login`:

```bash
curl -i -X POST http://localhost:8080/api/usuarios/login \
  -H 'Content-Type: application/json' \
  -d '{"nombreUsuario":"ana","password":"secreto123"}'
```

Las credenciales incorrectas y los usuarios inactivos reciben `401 Unauthorized`
con el mismo mensaje, sin revelar si el nombre de usuario existe.

## Protección por roles

La API usa autenticación HTTP Basic sin estado. Las consultas de productos y las
operaciones de ventas requieren un usuario activo; crear o editar productos y
consultar el resumen de ventas requiere el rol `ADMIN`. El rol `VENDEDOR` puede
consultar productos y registrar o consultar ventas, pero no modificar el
catálogo ni consultar el resumen administrativo.

## Documentación interactiva de la API

Con la aplicación iniciada, abre [Swagger UI](http://localhost:8080/swagger-ui.html)
para explorar y probar los endpoints. El esquema OpenAPI en JSON está disponible
en [http://localhost:8080/v3/api-docs](http://localhost:8080/v3/api-docs). Swagger
incluye el esquema de autenticación HTTP Basic para probar las rutas protegidas.

Nunca se guardarán contraseñas en texto plano ni dentro del repositorio.

Spring Boot recibe las variables del entorno; no carga `.env` por sí solo.
Al iniciar, Flyway aplica `V1__crear_productos.sql` una sola vez. Hibernate valida
que el esquema corresponda a las entidades, sin borrar ni recrear tablas.
Las siguientes modificaciones del esquema se agregarán como nuevas migraciones.

Para detener la aplicación usa `Ctrl+C`. Para detener la instancia local:

```bash
bash scripts/postgres-local.sh stop
```

Los datos quedan guardados en `.local/postgres`; conserva esa carpeta al reiniciar.

## Verificación final

Con PostgreSQL local iniciado y las variables de `.env` cargadas, ejecuta:

```bash
set -a; source .env; set +a
mvn test
```

La suite incluye pruebas unitarias, de controladores, persistencia real con
PostgreSQL, BCrypt, login y rechazo de peticiones protegidas sin credenciales.
Los archivos `.env` y `.local/` están ignorados por Git y nunca deben subirse.

## Integración continua

GitHub Actions ejecuta automáticamente `mvn test` con Java 21 y PostgreSQL 17
en cada push a `main` y en cada pull request. El flujo está definido en
`.github/workflows/ci.yml`.

## Ejecutar con Docker

Requiere Docker Desktop. Copia `.env.example` a `.env`, configura `DB_PASSWORD`
y ejecuta:

```bash
docker compose up --build
```

Si Docker Desktop muestra un permiso `fs.read` durante el build, construye la
imagen con Buildx y después inicia Compose sin volver a compilar:

```bash
docker buildx bake --allow="fs.read=../PAPELERÍA PUNTO & PAPEL" \
  --set app.tags=punto-papel-app:local --load app
docker compose up --no-build
```

La aplicación quedará disponible en [http://localhost:8080](http://localhost:8080)
y Swagger en [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html).
Para detener los contenedores conserva los datos con `docker compose down`; para
eliminar también la base local usa `docker compose down -v`.

## Prueba de persistencia con PostgreSQL

`mvn test` ejecuta las pruebas unitarias sin requerir PostgreSQL. La prueba de
integración se omite si no se proporciona una URL de pruebas. Para ejecutar la
suite completa, inicia PostgreSQL y carga las variables:

```bash
bash scripts/postgres-local.sh start
set -a
source .env
set +a
mvn test
```

`PersistenciaPostgresTest` solo se activa cuando `DB_INTEGRATION_TEST_URL` apunta a
una base llamada `punto_papel_test`. Usa HTTP real y reinicia la aplicación dos
veces para comprobar el registro, la consulta y la actualización conservando el
UUID. También verifica que una actualización inválida no modifica los datos.
Elimina únicamente el producto que creó y no utiliza la base `punto_papel`.

Referencias de configuración: [inicialización de bases de datos en Spring Boot](https://docs.spring.io/spring-boot/3.4/how-to/data-initialization.html)
y [autenticación de PostgreSQL](https://www.postgresql.org/docs/17/auth-password.html).

## Autoría

Proyecto personal desarrollado paso a paso como parte de un portafolio profesional.

Para presentar el proyecto, consulta la [ficha profesional](docs/PORTAFOLIO.md) y
la [política de seguridad](SECURITY.md).
