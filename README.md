# Private Zone Wellness

Sitio web de Private Zone (café + salón de belleza) con portal para colaboradores.
Spring Boot 4.1.2 · Java 17 · Thymeleaf · Bootstrap · Spring Security · MySQL.

## Instalación

1. Instalar JDK 17, Maven y MySQL 8.
2. En MySQL Workbench (como `root`) ejecutar `database/private_zone.sql`. Crea la base `private_zone`, el usuario de la aplicación, las tablas y los datos de prueba. Si ya la tenías, volvé a ejecutarlo: el esquema cambió (roles, puesto, token_recuperacion, área de las promociones).
3. Opcional: si tu MySQL usa otro usuario, clave o puerto, copiá `application.properties.example` como `application-local.properties` (no lo subas) y ajustá los valores. No modifiques `application.properties`.
4. Abrir en NetBeans, **Reload POM** y ejecutar. Sitio en <http://localhost:8086>.

La aplicación necesita conexión a internet: Bootstrap, los íconos, las fuentes y las imágenes de demostración se cargan desde servidores externos.

### Correo (opcional)

Para recuperar contraseña e invitar colaboradores se usa Spring Mail. Configurá `spring.mail.host`, `spring.mail.port`, `spring.mail.username` y `spring.mail.password` (ver el `.example`) y `app.base-url`.
Si no hay SMTP configurado, **el enlace se imprime en la consola** de NetBeans y se puede copiar a mano.

### Imágenes (Supabase Storage, opcional)

Las imágenes de promociones y de la galería del Salón se suben al servidor y este las guarda en un bucket público de Supabase Storage (por defecto `privatezone`). Agregá en `src/main/resources/application-local.properties` (no se sube al repositorio) las propiedades `supabase.url`, `supabase.bucket` y `supabase.secret-key` (ver el `.example`). La llave secreta solo la usa el servidor: nunca va al navegador ni a los logs.
Si no están configuradas la aplicación arranca igual, pero los formularios avisan que el almacenamiento de imágenes no está configurado. Si ya tenías la base, corré los cambios de `database/private_zone.sql` marcados como `PARTE 2 · GALERÍA Y PROMOCIONES`.

### Asistente virtual del Salón (Gemini, opcional)

El chat flotante de las páginas públicas del Salón usa un modelo de Google Gemini. Para activarlo:

1. Entrá a <https://aistudio.google.com/apikey> con una cuenta de Google y creá una API key (el plan gratuito alcanza para pruebas).
2. Agregá en `src/main/resources/application-local.properties` (no se sube al repositorio) la propiedad `gemini.api-key` y, si querés, `gemini.model` y `gemini.timeout-segundos` (ver el `.example`).
3. Reiniciá la aplicación.

El asistente necesita una llave de Gemini en `application-local.properties`. Sin ella el resto del sistema funciona con normalidad y el asistente muestra que no está disponible. Si el modelo principal (`gemini.model`) está ocupado, se reintenta y después se usa `gemini.model-respaldo` una sola vez.

La llave solo la usa el servidor (viaja en el encabezado `x-goog-api-key`): nunca llega al navegador ni a los logs. Sin llave la aplicación arranca igual y el chat avisa que el asistente no está disponible.

## Usuarios de prueba

Contraseña de todos: `PrivateZone#2026`

| Rol | Correo | Pantalla de inicio |
|---|---|---|
| Administrador | admin@privatezone.cr | Resumen del día |
| Supervisor | sendry.hernandez@privatezone.cr | Resumen del día |
| Barista | hellen.mora@privatezone.cr | Pedidos y reservas |
| Estilista | daysi.araya@privatezone.cr | Agenda de citas |
| Recepcionista | recepcion@privatezone.cr | Resumen del día |

En el login hay que elegir el rol que corresponde al usuario.

## Permisos por rol

| Rol | Agenda | Menú | Promos | Personal | Reportes |
|---|---|---|---|---|---|
| Administrador | ✔ | ✔ | ✔ | ✔ | ✔ |
| Supervisor | ✔ | ✔ | ✔ | | ✔ |
| Barista | ✔ | ✔ | | | |
| Estilista | ✔ | | | | |
| Recepcionista | ✔ | | ✔ | | ✔ |

La tabla vive en `security/Permisos.java`. El menú lateral solo muestra lo permitido y `SecurityConfig` bloquea el resto (acceso denegado).

## Módulos del portal

- **Resumen del día**, **Productos**, **Servicios**: administración del menú y los servicios.
- **Colaboradores y roles**: tarjetas por rol, tabla de personal con permisos, crear/editar/activar/desactivar e invitar por correo.
- **Agenda de citas**: citas del día por fecha, con filtros por estado y especialista y cambio de estado (confirmar, iniciar, completar o cancelar).
- **Pedidos y reservas**: pedidos para llevar y reservas de mesa del Café, con su estado.
- **Promociones**: crear, editar, activar/desactivar y eliminar las promociones del carrusel de inicio; cada una es del área Café o Salón y tiene vista previa en vivo.
- **Galería**: imágenes del Salón que se muestran en la galería pública, con categoría y orden.
- **Reseñas**: moderación de las reseñas de servicios (aprobar o rechazar antes de publicarlas).
- **Asistente del Salón**: chat flotante de las páginas públicas del Salón (ver la sección del asistente virtual).
- **Recuperar contraseña**: `/recuperar` envía un enlace de un solo uso (vence en 60 min; invitaciones 72 h).
- **Recordarme**: mantiene la sesión 14 días. **Cerrar sesión** está en el menú lateral.

## Idiomas

Selector ES / EN en el encabezado (`?lang=es` o `?lang=en`). Textos en `messages.properties` y `messages_en.properties` (archivos UTF-8).

## Pago en línea de citas (PayPal Sandbox)

Después de agendar una cita, el cliente puede pagarla en línea con PayPal o pagar al llegar.
Si paga, la cita pasa de Pendiente a Confirmada y se guardan el id de la orden y el de la captura.

Configuración local:

1. Crear una app Sandbox en developer.paypal.com y copiar el Client ID y el Secret.
2. Definir las variables de entorno `PAYPAL_CLIENT_ID` y `PAYPAL_CLIENT_SECRET`. Nunca escribir las credenciales en archivos del repositorio.
3. Sin esas variables la aplicación arranca normal y el botón de pago no aparece.

Detalles:

- Los precios están en colones y PayPal no acepta CRC, así que se cobra en USD usando `paypal.tipo-cambio` de `application.properties`.
- El monto lo calcula siempre el servidor; el navegador solo transporta el id de la orden.
- Recargar la página de éxito no cobra dos veces.
- Pruebas: pagar con la cuenta Personal del sandbox y verificar la transacción en la cuenta Business.
