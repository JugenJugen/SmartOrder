/* =====================================================================
   SmartOrder - Script de creación de la base de datos (MySQL)
   Avance 2: Base de datos y su conexión mediante JDBC
   ===================================================================== */

DROP DATABASE IF EXISTS smartorder_db;
CREATE DATABASE smartorder_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
USE smartorder_db;

/* 1. Roles (Administrador, Cocina, Atención) */
CREATE TABLE roles (
    id_rol      INT          AUTO_INCREMENT PRIMARY KEY,
    nombre      VARCHAR(30)  NOT NULL UNIQUE,
    descripcion VARCHAR(150) NULL
);

/* 2. Usuarios (la contraseña se guarda como hash BCrypt con sal, nunca en texto plano) */
CREATE TABLE usuarios (
    id_usuario      INT          NOT NULL PRIMARY KEY,
    nombre          VARCHAR(100) NOT NULL,
    correo          VARCHAR(120) NOT NULL UNIQUE,
    contrasena_hash VARCHAR(100) NOT NULL,
    id_rol          INT          NOT NULL,
    activo          TINYINT(1)   NOT NULL DEFAULT 1,
    fecha_registro  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_usuarios_rol FOREIGN KEY (id_rol) REFERENCES roles(id_rol)
);

/* 3. Mesas / puntos de pedido (mesa o barra) */
CREATE TABLE mesas (
    id_mesa   INT         AUTO_INCREMENT PRIMARY KEY,
    numero    INT         NOT NULL,
    tipo      VARCHAR(10) NOT NULL DEFAULT 'MESA',
    capacidad INT         NOT NULL,
    estado    VARCHAR(20) NOT NULL DEFAULT 'Disponible',
    CONSTRAINT chk_mesas_tipo      CHECK (tipo IN ('MESA', 'BARRA')),
    CONSTRAINT chk_mesas_capacidad CHECK (capacidad > 0),
    CONSTRAINT uq_mesas_tipo_numero UNIQUE (tipo, numero)
);

/* 4. Estaciones de preparación (bar, cocina caliente, repostería) */
CREATE TABLE estaciones_preparacion (
    id_estacion INT          AUTO_INCREMENT PRIMARY KEY,
    nombre      VARCHAR(60)  NOT NULL UNIQUE,
    descripcion VARCHAR(150) NULL
);

/* 5. Categorías del menú (cada categoría se prepara en una estación) */
CREATE TABLE categorias (
    id_categoria INT          AUTO_INCREMENT PRIMARY KEY,
    nombre       VARCHAR(60)  NOT NULL UNIQUE,
    descripcion  VARCHAR(200) NULL,
    id_estacion  INT          NOT NULL,
    CONSTRAINT fk_categorias_estacion FOREIGN KEY (id_estacion) REFERENCES estaciones_preparacion(id_estacion)
);

/* 6. Productos */
CREATE TABLE productos (
    id_producto  INT           AUTO_INCREMENT PRIMARY KEY,
    nombre       VARCHAR(100)  NOT NULL,
    descripcion  VARCHAR(255)  NULL,
    precio       DECIMAL(10,2) NOT NULL,
    disponible   TINYINT(1)    NOT NULL DEFAULT 1,
    stock        INT           NOT NULL DEFAULT 0,
    id_categoria INT           NOT NULL,
    CONSTRAINT chk_productos_precio CHECK (precio > 0),
    CONSTRAINT chk_productos_stock  CHECK (stock >= 0),
    CONSTRAINT fk_productos_categoria FOREIGN KEY (id_categoria) REFERENCES categorias(id_categoria),
    CONSTRAINT uq_productos_nombre_cat UNIQUE (nombre, id_categoria)
);

/* 7. Estados de pedido (catálogo) */
CREATE TABLE estados_pedido (
    id_estado INT         AUTO_INCREMENT PRIMARY KEY,
    nombre    VARCHAR(30) NOT NULL UNIQUE,
    orden     INT         NOT NULL
);

/* 8. Pedidos (encabezado) */
CREATE TABLE pedidos (
    id_pedido           INT           AUTO_INCREMENT PRIMARY KEY,
    id_mesa             INT           NULL,
    id_usuario          INT           NULL,
    tipo_pedido         VARCHAR(10)   NOT NULL,
    id_estado           INT           NOT NULL,
    observacion         VARCHAR(255)  NULL,
    total               DECIMAL(10,2) NOT NULL DEFAULT 0,
    fecha_creacion      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_pedidos_tipo     CHECK (tipo_pedido IN ('LOCAL', 'LLEVAR')),
    CONSTRAINT fk_pedidos_mesa    FOREIGN KEY (id_mesa)    REFERENCES mesas(id_mesa),
    CONSTRAINT fk_pedidos_usuario FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario),
    CONSTRAINT fk_pedidos_estado  FOREIGN KEY (id_estado)  REFERENCES estados_pedido(id_estado)
);

/* 9. Detalle de pedido (líneas) */
CREATE TABLE detalle_pedido (
    id_detalle      INT           AUTO_INCREMENT PRIMARY KEY,
    id_pedido       INT           NOT NULL,
    id_producto     INT           NOT NULL,
    cantidad        INT           NOT NULL,
    precio_unitario DECIMAL(10,2) NOT NULL,
    observacion     VARCHAR(200)  NULL,
    CONSTRAINT chk_detalle_cantidad CHECK (cantidad > 0),
    CONSTRAINT fk_detalle_pedido   FOREIGN KEY (id_pedido)   REFERENCES pedidos(id_pedido) ON DELETE CASCADE,
    CONSTRAINT fk_detalle_producto FOREIGN KEY (id_producto) REFERENCES productos(id_producto)
);

/* 10. Pedido por estación (qué parte del pedido va a cada estación) */
CREATE TABLE pedido_estacion (
    id_pedido        INT      NOT NULL,
    id_estacion      INT      NOT NULL,
    id_estado        INT      NOT NULL,
    fecha_asignacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_pedido_estacion PRIMARY KEY (id_pedido, id_estacion),
    CONSTRAINT fk_pe_pedido   FOREIGN KEY (id_pedido)   REFERENCES pedidos(id_pedido) ON DELETE CASCADE,
    CONSTRAINT fk_pe_estacion FOREIGN KEY (id_estacion) REFERENCES estaciones_preparacion(id_estacion),
    CONSTRAINT fk_pe_estado   FOREIGN KEY (id_estado)   REFERENCES estados_pedido(id_estado)
);

/* 11. Pagos (simulados, sin pasarela real) */
CREATE TABLE pagos (
    id_pago    INT           AUTO_INCREMENT PRIMARY KEY,
    id_pedido  INT           NOT NULL,
    metodo     VARCHAR(10)   NOT NULL,
    monto      DECIMAL(10,2) NOT NULL,
    estado     VARCHAR(10)   NOT NULL DEFAULT 'PENDIENTE',
    fecha_pago DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_pagos_metodo CHECK (metodo IN ('EFECTIVO', 'TARJETA', 'SINPE')),
    CONSTRAINT chk_pagos_monto  CHECK (monto >= 0),
    CONSTRAINT chk_pagos_estado CHECK (estado IN ('PENDIENTE', 'APROBADO', 'RECHAZADO')),
    CONSTRAINT fk_pagos_pedido FOREIGN KEY (id_pedido) REFERENCES pedidos(id_pedido)
);

/* 12. Historial de estados (trazabilidad de cada cambio de un pedido) */
CREATE TABLE historial_estado_pedido (
    id_historial INT      AUTO_INCREMENT PRIMARY KEY,
    id_pedido    INT      NOT NULL,
    id_estado    INT      NOT NULL,
    id_usuario   INT      NULL,
    fecha_cambio DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_hist_pedido  FOREIGN KEY (id_pedido)  REFERENCES pedidos(id_pedido) ON DELETE CASCADE,
    CONSTRAINT fk_hist_estado  FOREIGN KEY (id_estado)  REFERENCES estados_pedido(id_estado),
    CONSTRAINT fk_hist_usuario FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario)
);

/* 13. Logs del sistema (auditoría) */
CREATE TABLE logs_sistema (
    id_log     INT          AUTO_INCREMENT PRIMARY KEY,
    fecha      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    nivel      VARCHAR(12)  NOT NULL DEFAULT 'INFO',
    modulo     VARCHAR(50)  NOT NULL,
    accion     VARCHAR(255) NOT NULL,
    id_usuario INT          NULL,
    CONSTRAINT chk_logs_nivel   CHECK (nivel IN ('INFO', 'ADVERTENCIA', 'ERROR')),
    CONSTRAINT fk_logs_usuario FOREIGN KEY (id_usuario) REFERENCES usuarios(id_usuario)
);

CREATE INDEX idx_pedidos_estado ON pedidos(id_estado);
CREATE INDEX idx_logs_fecha     ON logs_sistema(fecha);

/* =====================================================================
   DATOS INICIALES
   ===================================================================== */
INSERT INTO roles (nombre, descripcion) VALUES
 ('Administrador', 'Gestiona usuarios, mesas, categorías y productos'),
 ('Cocina',        'Visualiza y actualiza el estado de los pedidos'),
 ('Atención',      'Atiende mesas y registra pedidos');


INSERT INTO usuarios (id_usuario, nombre, correo, contrasena_hash, id_rol) VALUES
 (100000001, 'Administrador',       'admin@smartorder.com',     '$2a$12$KUvahZCtp.NCo.nw8vA5SecaA8apqi2Tf9syaYIob/N.heCwyITsK', 1),
 (123456789, 'María Salas',         'maria@smartorder.com',     '$2a$12$JWBgCGOd57Lz05UOGKJFouApVwC4SfRMldbfdJrps174SftXLk39e', 3),
 (145662098, 'Mariela Fuentes',     'mariela@smartorder.com',   '$2a$12$Mm5HJeNrV/zFUhxlsFXjWOkuBwU/Y7J.u87De57eLyLEZ6bd.kB36', 2),
 (147996223, 'Alejandro Gutiérrez', 'alejandro@smartorder.com', '$2a$12$zB7CDhcKsNB/hn.Ws3HQt.ZB1xcmgovdY7rpCmJxqdyO.MadfmQdm', 2);

INSERT INTO mesas (numero, tipo, capacidad) VALUES
 (1,'MESA',4),(2,'MESA',4),(3,'MESA',2),(4,'MESA',6),(5,'MESA',8),
 (1,'BARRA',1),(2,'BARRA',1),(3,'BARRA',1);

INSERT INTO estaciones_preparacion (nombre, descripcion) VALUES
 ('Bar',             'Bebidas'),
 ('Cocina caliente', 'Entradas y platos fuertes'),
 ('Repostería',      'Postres');

INSERT INTO categorias (nombre, descripcion, id_estacion) VALUES
 ('Bebidas',        'Bebidas frías y calientes', 1),
 ('Entradas',       'Platos para compartir',     2),
 ('Platos Fuertes', 'Platos principales',        2),
 ('Postres',        'Postres de la casa',        3);

INSERT INTO productos (nombre, descripcion, precio, disponible, stock, id_categoria) VALUES
 ('Limonada Natural', 'Bebida refrescante de limón natural', 1500, 1, 25, 1),
 ('Té Frío', 'Té frío natural de durazno o limón', 1500, 1, 20, 1),
 ('Bruschettas de tomate y albahaca', 'Pan tostado con cubos de tomate fresco, albahaca picada, aceite de oliva y sal', 4000, 1, 15, 2),
 ('Dedos de Queso', 'Queso gouda empanizado acompañado de salsa marinara', 3500, 1, 18, 2),
 ('Pasta Carbonara', 'Pasta con salsa cremosa, tocino crujiente y parmesano', 6500, 1, 12, 3),
 ('Lomo Saltado', 'Trocitos de lomo salteados con cebolla y tomate', 7500, 1, 10, 3),
 ('Tres Leches', 'Tradicional pastel esponjoso bañado en tres leches', 3000, 1, 14, 4),
 ('Flan de Caramelo', 'Flan casero con salsa dulce de caramelo', 2800, 1, 16, 4);

INSERT INTO estados_pedido (nombre, orden) VALUES
 ('Recibido',1),('En preparación',2),('Listo',3),('Entregado',4),('Cancelado',5);

/* Usuario de aplicación para MySQL */
CREATE USER IF NOT EXISTS 'smartorder_app'@'localhost' IDENTIFIED BY 'SmartOrderSeguro2026';
CREATE USER IF NOT EXISTS 'smartorder_app'@'127.0.0.1' IDENTIFIED BY 'SmartOrderSeguro2026';
GRANT SELECT, INSERT, UPDATE, DELETE ON smartorder_db.* TO 'smartorder_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON smartorder_db.* TO 'smartorder_app'@'127.0.0.1';
FLUSH PRIVILEGES;