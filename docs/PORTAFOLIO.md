# Punto & Papel

## Resumen

Punto & Papel es una aplicación web de inventario y punto de venta para una
papelería. Permite administrar productos, existencias, compras, proveedores y
ventas desde una interfaz responsive, con persistencia en PostgreSQL y control
de acceso por roles.

## Problema que resuelve

La aplicación centraliza el catálogo, el inventario y el cobro diario en una
sola herramienta. El personal puede vender con un carrito y recibir el cambio;
la administración puede controlar costos, utilidad bruta, proveedores, alertas
de stock y reportes descargables.

## Funcionalidades principales

- Catálogo con búsqueda, categorías, stock mínimo y edición.
- Carrito de venta con validación de existencias, efectivo y cambio.
- Tickets PDF descargables o imprimibles.
- Proveedores, compras y costo promedio ponderado.
- Panel administrativo con ventas, alertas y utilidad bruta.
- Exportación Excel de resumen, ventas, compras e inventario.
- Usuarios `ADMIN` y `VENDEDOR` con autenticación HTTP Basic.
- Cambio de contraseña y restablecimiento administrativo.
- Migraciones Flyway y persistencia transaccional en PostgreSQL.

## Arquitectura y tecnologías

El backend es una API REST en Java 21 con Spring Boot 3.4, Spring MVC, Spring
Data JPA, Spring Security y Flyway. La interfaz se sirve como recursos estáticos
desde la misma aplicación y usa JavaScript sin framework para mantener el
despliegue sencillo. PostgreSQL almacena el inventario, compras, usuarios y
ventas; Docker empaqueta la aplicación.

## Calidad y seguridad

- Pruebas unitarias, de controladores y de persistencia real.
- CI con GitHub Actions, Java 21 y PostgreSQL 17.
- Contraseñas protegidas con BCrypt y nunca incluidas en respuestas.
- Rutas administrativas separadas por rol.
- Cabeceras HTTP de seguridad y respuestas de error sin trazas internas.
- Variables sensibles fuera del repositorio y respaldos PostgreSQL guardados
  fuera de Git.

## Ejecución local

Consulta el [README](../README.md) para configurar PostgreSQL, crear el primer
administrador, ejecutar pruebas y levantar la aplicación con Maven o Docker.

## Despliegue

El archivo [`render.yaml`](../render.yaml) define un servicio Docker y una base
PostgreSQL administrada para Render. Los secretos del administrador se cargan en
el Dashboard de Render y nunca se escriben en el repositorio. Render termina
HTTPS delante del servicio.

## Próximas mejoras

- Recuperación de cuenta mediante correo electrónico verificado.
- Backups programados con retención y almacenamiento externo.
- Observabilidad con métricas, alertas y auditoría de operaciones.
- Dominio personalizado y pruebas automatizadas de interfaz móvil.
