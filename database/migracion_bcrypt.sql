/* =====================================================================
   Migración de seguridad: contraseñas SHA-256 -> BCrypt
   Ejecutar UNA sola vez sobre smartorder_db existente.
   ===================================================================== */
USE smartorder_db;

/* BCrypt genera 60 caracteres. CHAR(64) los rellenaría con espacios y
   la verificación fallaría. VARCHAR(100) lo evita. */
ALTER TABLE usuarios MODIFY contrasena_hash VARCHAR(100) NOT NULL;

/* Hashes BCrypt (costo 12) de la contraseña de prueba 1234 */
UPDATE usuarios SET contrasena_hash = '$2a$12$KUvahZCtp.NCo.nw8vA5SecaA8apqi2Tf9syaYIob/N.heCwyITsK' WHERE correo = 'admin@smartorder.com';
UPDATE usuarios SET contrasena_hash = '$2a$12$JWBgCGOd57Lz05UOGKJFouApVwC4SfRMldbfdJrps174SftXLk39e' WHERE correo = 'maria@smartorder.com';
UPDATE usuarios SET contrasena_hash = '$2a$12$Mm5HJeNrV/zFUhxlsFXjWOkuBwU/Y7J.u87De57eLyLEZ6bd.kB36' WHERE correo = 'mariela@smartorder.com';
UPDATE usuarios SET contrasena_hash = '$2a$12$zB7CDhcKsNB/hn.Ws3HQt.ZB1xcmgovdY7rpCmJxqdyO.MadfmQdm' WHERE correo = 'alejandro@smartorder.com';

/* Cambie la contraseña del usuario de aplicación (la anterior quedó en el repositorio) */
ALTER USER 'smartorder_app'@'localhost'  IDENTIFIED BY 'SmartOrderSeguro2026';
ALTER USER 'smartorder_app'@'127.0.0.1'  IDENTIFIED BY 'SmartOrderSeguro2026';

/* Opcional: registrar los logs con LIMIT (MySQL) — ver LogDAO */
FLUSH PRIVILEGES;
