# Política de seguridad

## Reportar un problema

No publiques credenciales, tokens ni detalles de una vulnerabilidad en Issues o
Pull Requests. Reporta el problema directamente a la persona mantenedora del
repositorio con una descripción reproducible, el impacto y una forma segura de
contactarte.

## Prácticas del proyecto

- Los secretos se configuran mediante variables de entorno y `.env` está
  excluido de Git.
- Las contraseñas se validan y se guardan únicamente con BCrypt.
- Las operaciones administrativas requieren el rol `ADMIN`.
- Los respaldos se generan con `scripts/postgres-backup.sh` y no se versionan.
- Antes de publicar, configura HTTPS, secretos gestionados y una política de
  retención de respaldos en el proveedor de infraestructura.

## Alcance actual

El cambio de contraseña está disponible para usuarios autenticados y el
restablecimiento para administradores. La recuperación autónoma por correo aún
requiere integrar un proveedor de email y direcciones verificadas.
