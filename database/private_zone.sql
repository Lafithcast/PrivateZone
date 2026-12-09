-- Private Zone Wellness: crea la base de datos, el usuario, las tablas y los datos de ejemplo.
-- Se puede ejecutar varias veces: recrea todo desde cero (también reinicia los datos).

SET NAMES utf8mb4;

DROP DATABASE IF EXISTS private_zone;
CREATE DATABASE private_zone CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Credenciales solo para desarrollo local
DROP USER IF EXISTS 'usuario_private_zone'@'localhost';
CREATE USER 'usuario_private_zone'@'localhost' IDENTIFIED BY '123456';
GRANT ALL PRIVILEGES ON private_zone.* TO 'usuario_private_zone'@'localhost';

USE private_zone;

-- ---------- Tablas ----------

CREATE TABLE categoria (
    id BIGINT NOT NULL AUTO_INCREMENT,
    area VARCHAR(10) NOT NULL,
    nombre VARCHAR(80) NOT NULL,
    descripcion VARCHAR(200),
    precio_desde INT NOT NULL,
    icono VARCHAR(40),
    PRIMARY KEY (id)
) ENGINE=InnoDB;

-- codigo: identificador estable que usa Spring Security (ROLE_<codigo>); nombre: texto visible
CREATE TABLE rol (
    id BIGINT NOT NULL AUTO_INCREMENT,
    codigo VARCHAR(20) NOT NULL,
    nombre VARCHAR(80) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_rol_codigo (codigo),
    UNIQUE KEY uk_rol_nombre (nombre)
) ENGINE=InnoDB;

CREATE TABLE colaborador (
    id BIGINT NOT NULL AUTO_INCREMENT,
    area VARCHAR(10) NOT NULL,
    nombre VARCHAR(80) NOT NULL,
    rol_id BIGINT,
    estado VARCHAR(10) NOT NULL DEFAULT 'ACTIVO',
    iniciales VARCHAR(4) NOT NULL,
    puesto VARCHAR(60),
    correo VARCHAR(100),
    password VARCHAR(100),
    PRIMARY KEY (id),
    UNIQUE KEY uk_colaborador_correo (correo),
    CONSTRAINT fk_colaborador_rol FOREIGN KEY (rol_id) REFERENCES rol (id)
) ENGINE=InnoDB;

-- enlaces de un solo uso para recuperar la contrasena o aceptar una invitacion; se guarda solo el hash SHA-256 del token
CREATE TABLE token_recuperacion (
    id BIGINT NOT NULL AUTO_INCREMENT,
    colaborador_id BIGINT NOT NULL,
    token_hash CHAR(64) NOT NULL,
    tipo VARCHAR(15) NOT NULL DEFAULT 'RECUPERACION',
    creado_en DATETIME NOT NULL,
    expira_en DATETIME NOT NULL,
    usado TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_token_hash (token_hash),
    CONSTRAINT fk_token_colaborador FOREIGN KEY (colaborador_id) REFERENCES colaborador (id)
) ENGINE=InnoDB;

CREATE TABLE promocion (
    id BIGINT NOT NULL AUTO_INCREMENT,
    etiqueta VARCHAR(60) NOT NULL,
    titulo VARCHAR(100) NOT NULL,
    descripcion VARCHAR(300),
    precio INT NOT NULL,
    precio_anterior INT,
    icono VARCHAR(40) DEFAULT 'bi-stars',
    activa TINYINT(1) NOT NULL DEFAULT 1,
    orden INT DEFAULT 0,
    fecha_inicio DATE,
    fecha_fin DATE,
    -- ===== PARTE 2 · GALERÍA Y PROMOCIONES ===== (imagen opcional en Supabase y quién editó por última vez)
    imagen_url VARCHAR(300) NULL,
    -- área de la promoción (CAFE o SALON): define a dónde lleva "Reservar ahora" y la foto de respaldo
    -- si ya tenías la base: ALTER TABLE promocion ADD COLUMN area VARCHAR(10) NOT NULL DEFAULT 'SALON';
    area VARCHAR(10) NOT NULL DEFAULT 'SALON',
    actualizado_por BIGINT NULL,
    actualizado_en DATETIME NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_promocion_actualizado_por FOREIGN KEY (actualizado_por) REFERENCES colaborador (id)
) ENGINE=InnoDB;

CREATE TABLE producto (
    id BIGINT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(80) NOT NULL,
    descripcion VARCHAR(200),
    precio INT NOT NULL,
    disponible TINYINT(1) NOT NULL DEFAULT 1,
    para_llevar TINYINT(1) NOT NULL DEFAULT 1,
    imagen_url VARCHAR(300),
    categoria_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_producto_categoria FOREIGN KEY (categoria_id) REFERENCES categoria (id)
) ENGINE=InnoDB;

CREATE TABLE alergeno (
    id BIGINT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(60) NOT NULL,
    producto_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_alergeno_producto FOREIGN KEY (producto_id) REFERENCES producto (id)
) ENGINE=InnoDB;

CREATE TABLE servicio (
    id BIGINT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(80) NOT NULL,
    descripcion VARCHAR(200),
    duracion_minutos INT NOT NULL,
    precio INT NOT NULL,
    disponible TINYINT(1) NOT NULL DEFAULT 1,
    categoria_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_servicio_categoria FOREIGN KEY (categoria_id) REFERENCES categoria (id)
) ENGINE=InnoDB;

CREATE TABLE servicio_especialista (
    servicio_id BIGINT NOT NULL,
    colaborador_id BIGINT NOT NULL,
    PRIMARY KEY (servicio_id, colaborador_id),
    CONSTRAINT fk_servesp_servicio FOREIGN KEY (servicio_id) REFERENCES servicio (id),
    CONSTRAINT fk_servesp_colaborador FOREIGN KEY (colaborador_id) REFERENCES colaborador (id)
) ENGINE=InnoDB;

-- ===== PARTE 2 · GALERÍA Y PROMOCIONES =====
-- galería de imágenes del Salón (imagen_url apunta al bucket público de Supabase); categoria_id solo para categorías del área SALON
CREATE TABLE galeria_imagen (
    id BIGINT NOT NULL AUTO_INCREMENT,
    titulo VARCHAR(80) NOT NULL,
    descripcion VARCHAR(200) NULL,
    imagen_url VARCHAR(300) NOT NULL,
    categoria_id BIGINT NULL,
    activa TINYINT(1) NOT NULL DEFAULT 1,
    orden INT NOT NULL DEFAULT 0,
    creada_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_por BIGINT NULL,
    actualizado_en DATETIME NULL,
    PRIMARY KEY (id),
    -- galería pública: imágenes activas por categoría y orden
    KEY idx_galeria_activa_orden (activa, orden),
    KEY idx_galeria_categoria (categoria_id),
    CONSTRAINT fk_galeria_categoria FOREIGN KEY (categoria_id) REFERENCES categoria (id),
    CONSTRAINT fk_galeria_actualizado_por FOREIGN KEY (actualizado_por) REFERENCES colaborador (id)
) ENGINE=InnoDB;

-- ===== PARTE 2 · RESEÑAS =====
-- reseñas de servicios del Salón: nacen PENDIENTE y solo se publican las APROBADA; estado: PENDIENTE, APROBADA o RECHAZADA
CREATE TABLE resena (
    id BIGINT NOT NULL AUTO_INCREMENT,
    servicio_id BIGINT NOT NULL,
    nombre VARCHAR(80) NOT NULL,
    calificacion TINYINT NOT NULL,
    comentario VARCHAR(500) NOT NULL,
    estado VARCHAR(10) NOT NULL DEFAULT 'PENDIENTE',
    creada_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    moderada_por BIGINT,
    moderada_en DATETIME,
    PRIMARY KEY (id),
    -- reseñas aprobadas de un servicio (vista pública) y cola de moderación por estado
    KEY idx_resena_servicio_estado (servicio_id, estado),
    KEY idx_resena_estado_creada (estado, creada_en),
    CONSTRAINT fk_resena_servicio FOREIGN KEY (servicio_id) REFERENCES servicio (id),
    CONSTRAINT fk_resena_moderador FOREIGN KEY (moderada_por) REFERENCES colaborador (id)
) ENGINE=InnoDB;

CREATE TABLE cita (
    id BIGINT NOT NULL AUTO_INCREMENT,
    servicio_id BIGINT NOT NULL,
    especialista_id BIGINT,
    nombre VARCHAR(80) NOT NULL,
    telefono VARCHAR(20) NOT NULL,
    fecha DATE NOT NULL,
    hora TIME NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    paypal_order_id VARCHAR(64) NULL UNIQUE,
    paypal_capture_id VARCHAR(64) NULL,
    PRIMARY KEY (id),
    -- agenda del día (Resumen del día) y horarios ocupados de cada especialista
    KEY idx_cita_fecha_hora (fecha, hora),
    KEY idx_cita_especialista_fecha (especialista_id, fecha),
    CONSTRAINT fk_cita_servicio FOREIGN KEY (servicio_id) REFERENCES servicio (id),
    CONSTRAINT fk_cita_especialista FOREIGN KEY (especialista_id) REFERENCES colaborador (id)
) ENGINE=InnoDB;

CREATE TABLE reserva_mesa (
    id BIGINT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(80) NOT NULL,
    telefono VARCHAR(20) NOT NULL,
    fecha DATE NOT NULL,
    hora TIME NOT NULL,
    personas INT NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    PRIMARY KEY (id),
    -- reservas del día (Resumen del día)
    KEY idx_reserva_mesa_fecha_hora (fecha, hora)
) ENGINE=InnoDB;

-- ===== PARTE 3 · CAFÉ =====
-- pedidos para llevar (HU-19): el cliente elige productos, hora de retiro (hoy) y paga en caja o por SINPE Móvil
CREATE TABLE pedido (
    id BIGINT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(80) NOT NULL,
    telefono VARCHAR(20) NOT NULL,
    fecha DATE NOT NULL,
    hora_retiro TIME NOT NULL,
    metodo_pago VARCHAR(10) NOT NULL,
    total INT NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    creado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    -- pedidos del día (portal y Resumen del día)
    KEY idx_pedido_fecha_hora (fecha, hora_retiro)
) ENGINE=InnoDB;

-- productos de cada pedido; precio_unitario es el precio al momento de pedir
CREATE TABLE pedido_detalle (
    id BIGINT NOT NULL AUTO_INCREMENT,
    pedido_id BIGINT NOT NULL,
    producto_id BIGINT NOT NULL,
    cantidad INT NOT NULL,
    precio_unitario INT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_detalle_pedido FOREIGN KEY (pedido_id) REFERENCES pedido (id),
    CONSTRAINT fk_detalle_producto FOREIGN KEY (producto_id) REFERENCES producto (id)
) ENGINE=InnoDB;

-- producto que recomienda cada barista del Café (HU-17): uno por barista
CREATE TABLE recomendacion (
    colaborador_id BIGINT NOT NULL,
    producto_id BIGINT NOT NULL,
    PRIMARY KEY (colaborador_id),
    CONSTRAINT fk_recomendacion_colaborador FOREIGN KEY (colaborador_id) REFERENCES colaborador (id),
    CONSTRAINT fk_recomendacion_producto FOREIGN KEY (producto_id) REFERENCES producto (id)
) ENGINE=InnoDB;

-- "Última edición" en Menú y servicios del portal, y foto opcional de cada servicio
ALTER TABLE producto
    ADD COLUMN actualizado_por BIGINT NULL,
    ADD COLUMN actualizado_en DATETIME NULL,
    ADD CONSTRAINT fk_producto_actualizado_por FOREIGN KEY (actualizado_por) REFERENCES colaborador (id);

ALTER TABLE servicio
    ADD COLUMN imagen_url VARCHAR(300) NULL,
    ADD COLUMN actualizado_por BIGINT NULL,
    ADD COLUMN actualizado_en DATETIME NULL,
    ADD CONSTRAINT fk_servicio_actualizado_por FOREIGN KEY (actualizado_por) REFERENCES colaborador (id);
-- ===== PARTE 3 · CAFÉ =====

-- ---------- Datos de ejemplo ----------

INSERT INTO categoria (area, nombre, descripcion, precio_desde, icono) VALUES
('CAFE', 'Espresso y métodos', 'Espresso, V60 y prensa francesa con café de altura.', 1800, 'bi-cup-hot'),
('CAFE', 'Desayunos y brunch', 'Gallo pinto de la casa, bowls y tostadas artesanales.', 4500, 'bi-egg-fried'),
('CAFE', 'Repostería artesanal', 'Queques, croissants y postres horneados cada mañana.', 2200, 'bi-cake2'),
('SALON', 'Corte y Estilismo', 'Cortes, peinados y asesoría según tu tipo de cabello.', 8000, 'bi-scissors'),
('SALON', 'Barbería y Peluquería', 'Corte clásico, fade, perfilado y arreglo de barba.', 6500, 'bi-person-badge'),
('SALON', 'Uñas', 'Manicura, pedicura, gel y diseños personalizados.', 7000, 'bi-stars'),
('SALON', 'Tratamientos Faciales', 'Limpieza profunda, hidratación y cuidado de la piel.', 18000, 'bi-flower2');

INSERT INTO rol (codigo, nombre) VALUES
('ADMIN', 'Administrador'),
('SUPERVISOR', 'Supervisor'),
('BARISTA', 'Barista'),
('ESTILISTA', 'Estilista'),
('RECEPCIONISTA', 'Recepcionista');

-- Colaboradores. rol = permisos en el portal; puesto = texto que ve el publico (baristas y especialistas).
-- Los que tienen correo y contrasena pueden entrar al portal (un usuario de prueba por rol).
-- Usuarios de prueba (solo desarrollo local). Todos usan la contrasena: PrivateZone#2026
--   admin@privatezone.cr          Administrador
--   sendry.hernandez@privatezone.cr  Supervisor
--   hellen.mora@privatezone.cr    Barista
--   daysi.araya@privatezone.cr    Estilista
--   recepcion@privatezone.cr      Recepcionista
-- La contrasena se guarda como hash BCrypt. El area ADMIN deja a esos usuarios fuera de las listas publicas.
INSERT INTO colaborador (area, nombre, rol_id, estado, iniciales, puesto, correo, password) VALUES
('CAFE', 'Sendry Hernandez', (SELECT id FROM rol WHERE codigo = 'SUPERVISOR'), 'ACTIVO', 'SH', 'Barista principal', 'sendry.hernandez@privatezone.cr', '$2a$10$X1YPnBCknh5DLVRFAq7KheyPKh0kpF9jGw5wGFSeZPLeNc.nscKfW'),
('CAFE', 'Hellen Mora', (SELECT id FROM rol WHERE codigo = 'BARISTA'), 'ACTIVO', 'HM', 'Barista', 'hellen.mora@privatezone.cr', '$2a$10$X1YPnBCknh5DLVRFAq7KheyPKh0kpF9jGw5wGFSeZPLeNc.nscKfW'),
('SALON', 'Daysi Araya', (SELECT id FROM rol WHERE codigo = 'ESTILISTA'), 'ACTIVO', 'DA', 'Estilista', 'daysi.araya@privatezone.cr', '$2a$10$X1YPnBCknh5DLVRFAq7KheyPKh0kpF9jGw5wGFSeZPLeNc.nscKfW'),
('SALON', 'Beverly Chavarria', (SELECT id FROM rol WHERE codigo = 'ESTILISTA'), 'ACTIVO', 'BC', 'Especialista en uñas', NULL, NULL),
('SALON', 'Roxana Alfaro', (SELECT id FROM rol WHERE codigo = 'ESTILISTA'), 'ACTIVO', 'RA', 'Estilista', NULL, NULL),
('ADMIN', 'Administrador', (SELECT id FROM rol WHERE codigo = 'ADMIN'), 'ACTIVO', 'AD', 'Administrador', 'admin@privatezone.cr', '$2a$10$X1YPnBCknh5DLVRFAq7KheyPKh0kpF9jGw5wGFSeZPLeNc.nscKfW'),
('ADMIN', 'Recepcion', (SELECT id FROM rol WHERE codigo = 'RECEPCIONISTA'), 'ACTIVO', 'RE', 'Recepcionista', 'recepcion@privatezone.cr', '$2a$10$X1YPnBCknh5DLVRFAq7KheyPKh0kpF9jGw5wGFSeZPLeNc.nscKfW');

INSERT INTO promocion (etiqueta, titulo, descripcion, precio, precio_anterior, icono, activa, orden, fecha_inicio, fecha_fin, area) VALUES
('Café + Salón · Combo', 'Desayuno + Manicura Express',
 'Empezá el día con un desayuno de la casa y salí con las uñas listas. Todo en una sola visita.',
 14500, 18000, 'bi-stars', 1, 1, NULL, NULL, 'SALON'),
('Café · Temporada', 'Cold brew de la casa',
 'Nuestro café frío de lote pequeño, infusionado por 18 horas. Llévalo o disfrútalo aquí.',
 2900, NULL, 'bi-cup-straw', 1, 2, NULL, NULL, 'CAFE'),
('Salón · Bienestar', 'Limpieza facial + masaje relajante',
 'Un ritual de una hora para renovar tu piel y soltar la tensión, con café de cortesía.',
 32000, 40000, 'bi-flower2', 1, 3, NULL, NULL, 'SALON');

-- Datos de ejemplo: promoción con fecha de fin pasada para verificar el filtro de vigencia
INSERT INTO promocion (etiqueta, titulo, descripcion, precio, precio_anterior, icono, activa, orden, fecha_inicio, fecha_fin, area) VALUES
('Demo · Vencida', 'Promoción vencida (demo)',
 'Datos de ejemplo: no debe aparecer en el carrusel porque su fecha de fin ya pasó.',
 1000, NULL, 'bi-stars', 1, 4, NULL, DATE_SUB(CURDATE(), INTERVAL 7 DAY), 'SALON');

INSERT INTO producto (nombre, descripcion, precio, disponible, para_llevar, categoria_id) VALUES
('Espresso doble', 'Shot doble de Tarrazú, notas de chocolate oscuro y caramelo.', 1800, 1, 1,
 (SELECT id FROM categoria WHERE nombre = 'Espresso y métodos')),
('Capuchino de la casa', 'Espresso doble con leche texturizada y un toque de canela.', 2600, 1, 1,
 (SELECT id FROM categoria WHERE nombre = 'Espresso y métodos')),
('Latte de vainilla', 'Espresso suave, leche cremosa y vainilla natural.', 2900, 1, 1,
 (SELECT id FROM categoria WHERE nombre = 'Espresso y métodos')),
('Gallo pinto de la casa', 'Con huevo, natilla y plátano.', 4500, 1, 1,
 (SELECT id FROM categoria WHERE nombre = 'Desayunos y brunch')),
('Croissant de almendra', 'Horneado cada mañana.', 2200, 1, 1,
 (SELECT id FROM categoria WHERE nombre = 'Repostería artesanal'));

INSERT INTO alergeno (nombre, producto_id) VALUES
('lácteos', (SELECT id FROM producto WHERE nombre = 'Capuchino de la casa')),
('lácteos', (SELECT id FROM producto WHERE nombre = 'Latte de vainilla'));

-- Datos de ejemplo: servicios de demostración; el más barato de cada categoría coincide con su precio_desde
INSERT INTO servicio (nombre, descripcion, duracion_minutos, precio, disponible, categoria_id) VALUES
('Corte de cabello', 'Corte según tu tipo de cabello.', 45, 8000, 1,
 (SELECT id FROM categoria WHERE nombre = 'Corte y Estilismo')),
('Peinado', 'Peinado para el día o para una ocasión especial.', 45, 10000, 1,
 (SELECT id FROM categoria WHERE nombre = 'Corte y Estilismo')),
('Corte y peinado', 'Corte con peinado incluido.', 75, 15000, 1,
 (SELECT id FROM categoria WHERE nombre = 'Corte y Estilismo')),
('Corte clásico', 'Corte clásico con perfilado.', 30, 6500, 1,
 (SELECT id FROM categoria WHERE nombre = 'Barbería y Peluquería')),
('Arreglo de barba', 'Perfilado y arreglo de barba.', 30, 7000, 1,
 (SELECT id FROM categoria WHERE nombre = 'Barbería y Peluquería')),
('Corte y barba', 'Corte clásico más arreglo de barba.', 60, 11000, 1,
 (SELECT id FROM categoria WHERE nombre = 'Barbería y Peluquería')),
('Manicura', 'Manicura con esmaltado.', 45, 7000, 1,
 (SELECT id FROM categoria WHERE nombre = 'Uñas')),
('Pedicura', 'Pedicura con esmaltado.', 60, 9000, 1,
 (SELECT id FROM categoria WHERE nombre = 'Uñas')),
('Uñas en gel', 'Aplicación de gel con diseño sencillo.', 90, 15000, 1,
 (SELECT id FROM categoria WHERE nombre = 'Uñas')),
('Limpieza facial profunda', 'Limpieza profunda de la piel.', 60, 18000, 1,
 (SELECT id FROM categoria WHERE nombre = 'Tratamientos Faciales')),
('Tratamiento hidratante', 'Hidratación y cuidado de la piel.', 60, 22000, 1,
 (SELECT id FROM categoria WHERE nombre = 'Tratamientos Faciales'));

-- Especialistas segun el puesto: estilistas en corte y barberia, especialista en uñas en uñas; los faciales quedan sin especialistas
INSERT INTO servicio_especialista (servicio_id, colaborador_id)
SELECT s.id, c.id
FROM servicio s
JOIN categoria cat ON cat.id = s.categoria_id
JOIN colaborador c ON c.area = 'SALON'
WHERE (cat.nombre IN ('Corte y Estilismo', 'Barbería y Peluquería') AND c.puesto = 'Estilista')
   OR (cat.nombre = 'Uñas' AND c.puesto = 'Especialista en uñas');

-- ===== PARTE 2 · RESEÑAS =====
-- Datos de ejemplo: reseñas aprobadas para que la vista pública tenga contenido
INSERT INTO resena (servicio_id, nombre, calificacion, comentario, estado, creada_en, moderada_por, moderada_en) VALUES
((SELECT id FROM servicio WHERE nombre = 'Corte de cabello'), 'María Fernández', 5,
 'Me escucharon y el corte quedó tal como lo quería. Muy atentas.', 'APROBADA', '2026-09-12 10:30:00',
 (SELECT id FROM colaborador WHERE correo = 'admin@privatezone.cr'), '2026-09-12 15:00:00'),
((SELECT id FROM servicio WHERE nombre = 'Manicura'), 'Andrea Solís', 4,
 'Muy buen acabado y el esmalte duró varias semanas. El lugar es tranquilo.', 'APROBADA', '2026-09-20 16:10:00',
 (SELECT id FROM colaborador WHERE correo = 'admin@privatezone.cr'), '2026-09-21 09:00:00'),
((SELECT id FROM servicio WHERE nombre = 'Limpieza facial profunda'), 'Carolina Jiménez', 5,
 'Salí con la piel renovada. Lo recomiendo.', 'APROBADA', '2026-10-01 11:45:00',
 (SELECT id FROM colaborador WHERE correo = 'admin@privatezone.cr'), '2026-10-01 14:00:00');

-- ===== PARTE 3 · CAFÉ =====
-- Imágenes de ejemplo de los productos (fotos gratuitas de Pexels)
UPDATE producto SET imagen_url = 'https://images.pexels.com/photos/19257831/pexels-photo-19257831.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Espresso doble';
UPDATE producto SET imagen_url = 'https://images.pexels.com/photos/30707443/pexels-photo-30707443.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Capuchino de la casa';
UPDATE producto SET imagen_url = 'https://images.pexels.com/photos/12703064/pexels-photo-12703064.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Latte de vainilla';
UPDATE producto SET imagen_url = 'https://images.pexels.com/photos/29450677/pexels-photo-29450677.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Gallo pinto de la casa';
UPDATE producto SET imagen_url = 'https://images.pexels.com/photos/14411697/pexels-photo-14411697.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Croissant de almendra';

-- Datos de ejemplo: pedidos para llevar de hoy (completados, confirmado y pendiente) para el portal y el Resumen del día
INSERT INTO pedido (nombre, telefono, fecha, hora_retiro, metodo_pago, total, estado, creado_en) VALUES
('Laura Vargas', '8812-3456', CURDATE(), '08:30:00', 'CAJA', 7100, 'COMPLETADA', TIMESTAMP(CURDATE(), '08:05:00'));
SET @pedido = LAST_INSERT_ID();
INSERT INTO pedido_detalle (pedido_id, producto_id, cantidad, precio_unitario) VALUES
(@pedido, (SELECT id FROM producto WHERE nombre = 'Gallo pinto de la casa'), 1, 4500),
(@pedido, (SELECT id FROM producto WHERE nombre = 'Capuchino de la casa'), 1, 2600);

INSERT INTO pedido (nombre, telefono, fecha, hora_retiro, metodo_pago, total, estado, creado_en) VALUES
('Diego Solís', '8723-4567', CURDATE(), '09:15:00', 'SINPE', 5800, 'COMPLETADA', TIMESTAMP(CURDATE(), '08:50:00'));
SET @pedido = LAST_INSERT_ID();
INSERT INTO pedido_detalle (pedido_id, producto_id, cantidad, precio_unitario) VALUES
(@pedido, (SELECT id FROM producto WHERE nombre = 'Espresso doble'), 2, 1800),
(@pedido, (SELECT id FROM producto WHERE nombre = 'Croissant de almendra'), 1, 2200);

INSERT INTO pedido (nombre, telefono, fecha, hora_retiro, metodo_pago, total, estado, creado_en) VALUES
('María Fernández', '8634-5678', CURDATE(), '10:40:00', 'CAJA', 7300, 'COMPLETADA', TIMESTAMP(CURDATE(), '10:10:00'));
SET @pedido = LAST_INSERT_ID();
INSERT INTO pedido_detalle (pedido_id, producto_id, cantidad, precio_unitario) VALUES
(@pedido, (SELECT id FROM producto WHERE nombre = 'Latte de vainilla'), 1, 2900),
(@pedido, (SELECT id FROM producto WHERE nombre = 'Croissant de almendra'), 2, 2200);

INSERT INTO pedido (nombre, telefono, fecha, hora_retiro, metodo_pago, total, estado, creado_en) VALUES
('José Rojas', '8545-6789', CURDATE(), '12:05:00', 'SINPE', 5200, 'CONFIRMADA', TIMESTAMP(CURDATE(), '11:40:00'));
SET @pedido = LAST_INSERT_ID();
INSERT INTO pedido_detalle (pedido_id, producto_id, cantidad, precio_unitario) VALUES
(@pedido, (SELECT id FROM producto WHERE nombre = 'Capuchino de la casa'), 2, 2600);

INSERT INTO pedido (nombre, telefono, fecha, hora_retiro, metodo_pago, total, estado, creado_en) VALUES
('Andrea Castro', '8456-7890', CURDATE(), '15:30:00', 'CAJA', 2900, 'PENDIENTE', TIMESTAMP(CURDATE(), '15:00:00'));
SET @pedido = LAST_INSERT_ID();
INSERT INTO pedido_detalle (pedido_id, producto_id, cantidad, precio_unitario) VALUES
(@pedido, (SELECT id FROM producto WHERE nombre = 'Latte de vainilla'), 1, 2900);

-- Datos de ejemplo: producto que recomienda cada barista
INSERT INTO recomendacion (colaborador_id, producto_id) VALUES
((SELECT id FROM colaborador WHERE correo = 'sendry.hernandez@privatezone.cr'), (SELECT id FROM producto WHERE nombre = 'Capuchino de la casa')),
((SELECT id FROM colaborador WHERE correo = 'hellen.mora@privatezone.cr'), (SELECT id FROM producto WHERE nombre = 'Latte de vainilla'));
-- fotos de ejemplo de los servicios (Pexels, uso libre)
UPDATE servicio SET imagen_url = 'https://images.pexels.com/photos/3992863/pexels-photo-3992863.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Corte de cabello';
UPDATE servicio SET imagen_url = 'https://images.pexels.com/photos/3065170/pexels-photo-3065170.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Peinado';
UPDATE servicio SET imagen_url = 'https://images.pexels.com/photos/3992875/pexels-photo-3992875.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Corte y peinado';
UPDATE servicio SET imagen_url = 'https://images.pexels.com/photos/7755223/pexels-photo-7755223.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Corte clásico';
UPDATE servicio SET imagen_url = 'https://images.pexels.com/photos/7697285/pexels-photo-7697285.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Arreglo de barba';
UPDATE servicio SET imagen_url = 'https://images.pexels.com/photos/3998417/pexels-photo-3998417.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Corte y barba';
UPDATE servicio SET imagen_url = 'https://images.pexels.com/photos/19239100/pexels-photo-19239100.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Manicura';
UPDATE servicio SET imagen_url = 'https://images.pexels.com/photos/14267564/pexels-photo-14267564.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Pedicura';
UPDATE servicio SET imagen_url = 'https://images.pexels.com/photos/14267564/pexels-photo-14267564.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Uñas en gel';
UPDATE servicio SET imagen_url = 'https://images.pexels.com/photos/3985323/pexels-photo-3985323.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Limpieza facial profunda';
UPDATE servicio SET imagen_url = 'https://images.pexels.com/photos/3985329/pexels-photo-3985329.jpeg?auto=compress&cs=tinysrgb&w=600' WHERE nombre = 'Tratamiento hidratante';

-- ===== PARTE 3 · CAFÉ =====
