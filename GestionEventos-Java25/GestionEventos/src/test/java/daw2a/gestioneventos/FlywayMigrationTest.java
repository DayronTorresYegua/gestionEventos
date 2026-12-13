package daw2a.gestioneventos;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlywayMigrationTest {

    @TempDir
    Path directorio;

    @Test
    void migraDesdeUnaBaseVaciaYConservaLosDatosAlActualizar() throws SQLException {
        String url = "jdbc:h2:file:" + directorio.resolve("eventos");
        var configuracion = Flyway.configure().dataSource(url, "sa", "");
        assertEquals(1, configuracion.target("1").load().migrate().migrationsExecuted);

        try (var conn = DriverManager.getConnection(url, "sa", "");
             var sql = conn.createStatement()) {
            sql.executeUpdate("INSERT INTO organizador (id, nombre) VALUES (10, 'Organizador de prueba')");
            sql.executeUpdate("""
                    INSERT INTO evento (id, nombre, descripcion, organizador_id, tipo)
                    VALUES (20, 'Congreso de prueba', 'Descripción', 10, 'CONGRESO')
                    """);
            sql.executeUpdate("""
                    INSERT INTO participante (id, nombre, usuario, contrasenia, evento_id)
                    VALUES (30, 'Participante de prueba', 'pruebas', 'dato ficticio', 20)
                    """);
        }

        var flyway = Flyway.configure().dataSource(url, "sa", "").load();
        assertEquals(1, flyway.migrate().migrationsExecuted);
        assertEquals("2", flyway.info().current().getVersion().getVersion());
        assertEquals(0, flyway.migrate().migrationsExecuted);

        try (var conn = DriverManager.getConnection(url, "sa", "");
             var sql = conn.createStatement();
             var datos = sql.executeQuery("""
                     SELECT e.nombre, o.nombre, p.usuario
                     FROM evento e
                     JOIN organizador o ON o.id = e.organizador_id
                     JOIN participante p ON p.evento_id = e.id
                     WHERE e.id = 20
                     """)) {
            assertTrue(datos.next());
            assertEquals("Congreso de prueba", datos.getString(1));
            assertEquals("Organizador de prueba", datos.getString(2));
            assertEquals("pruebas", datos.getString(3));
            assertFalse(datos.next());
        }

        try (var conn = DriverManager.getConnection(url, "sa", "");
             var sql = conn.createStatement()) {
            assertEquals(1, sql.executeUpdate("""
                    INSERT INTO usuario (username, password_hash, rol)
                    VALUES ('pruebas', 'hash ficticio', 'PARTICIPANTE')
                    """));
            assertThrows(SQLException.class, () -> sql.executeUpdate("""
                    INSERT INTO usuario (username, password_hash, rol)
                    VALUES ('otro_usuario', 'hash ficticio', 'ADMIN')
                    """));
        }
    }
}
