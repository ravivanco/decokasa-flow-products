package com.decokasa.seguimiento.archivos;

import static org.assertj.core.api.Assertions.*;

import com.decokasa.seguimiento.archivos.adapter.out.persistence.CuotaSqlRepositorio;
import com.decokasa.seguimiento.archivos.domain.CuotaAlmacenamientoExcedida;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * 2026-11-29: en producción, dos cargas que se quedaron sin terminar el 25 de noviembre ocupaban para siempre los dos
 * cupos de la persona y ninguna carga nueva entraba (409 CUOTA_ALMACENAMIENTO). Ahora una carga sin bytes nuevos desde
 * hace más del plazo de abandono deja de contar. SQL real; datos ficticios.
 */
@Testcontainers
class CuotaCargaAbandonadaIT {
    @Container static final PostgreSQLContainer PG = new PostgreSQLContainer("postgres:17");
    DatosB1 d;
    TransactionTemplate tx;
    CuotaSqlRepositorio cuotas;

    @BeforeEach void preparar() {
        d = new DatosB1(PG, null);
        d.poblar(1, "0".repeat(64), "ficticio/clave");
        tx = new TransactionTemplate(new DataSourceTransactionManager(d.ds));
        cuotas = new CuotaSqlRepositorio(d.ds, 1_000, 1_000, 10, 2, Duration.ofHours(24));
    }

    /** Una carga RECIBIENDO con su reserva, cuyo último byte llegó hace las horas indicadas. */
    UUID cargaSinTerminar(long horasSinBytes) {
        UUID reservado = UUID.randomUUID();
        d.sql.update("""
            insert into carga_archivo(id,usuario_id,clave_idempotencia,pedido_id,etapa,entrada_id,nombre,tipo_documento,
              tamano_bytes,adjunto_reservado_id,creada_en,actualizada_en)
            values(?,?,?,?,1,?,'solicitud.xlsx','Solicitud',10,?,now() - make_interval(hours => ?),now() - make_interval(hours => ?))
            """, UUID.randomUUID(), d.usuario, UUID.randomUUID(), d.pedido, d.entrada, reservado, (int) horasSinBytes, (int) horasSinBytes);
        reservar(reservado);
        return reservado;
    }

    void reservar(UUID adjunto) { tx.executeWithoutResult(s -> cuotas.reservar(adjunto, d.usuario, 10)); }

    @Test void conDosCargasRecientesSinTerminarNoAdmiteUnaTercera() {
        cargaSinTerminar(1);
        cargaSinTerminar(2);

        assertThatThrownBy(() -> reservar(UUID.randomUUID())).isInstanceOf(CuotaAlmacenamientoExcedida.class);
    }

    @Test void unaCargaSinBytesDesdeHaceMasDe24HorasDejaDeOcuparCupo() {
        cargaSinTerminar(30);
        cargaSinTerminar(2);

        assertThatCode(() -> reservar(UUID.randomUUID())).doesNotThrowAnyException();
        // No se borró nada: la reserva abandonada sigue ahí y se puede reanudar sin duplicarse.
        assertThat(d.sql.queryForObject("select count(*) from archivo_cuota", Long.class)).isEqualTo(3);
    }

    @Test void reanudarUnaCargaAbandonadaNoCreaOtraReserva() {
        UUID abandonada = cargaSinTerminar(30);

        assertThatCode(() -> reservar(abandonada)).doesNotThrowAnyException();
        assertThat(d.sql.queryForObject("select count(*) from archivo_cuota where adjunto_id=?", Long.class, abandonada))
                .isEqualTo(1);
    }

    @Test void elPlazoDeAbandonoDebeSerPositivo() {
        assertThatThrownBy(() -> new CuotaSqlRepositorio(d.ds, 1_000, 1_000, 10, 2, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
