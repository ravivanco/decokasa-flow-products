package com.decokasa.seguimiento.archivos;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** V43 (2026-11-29): la etapa de llegada estima 35 días corridos de tránsito; el resto de referencias no cambia. */
@Testcontainers
class Transito35DiasIT {
    @Container static final PostgreSQLContainer PG = new PostgreSQLContainer("postgres:17");

    @Test void laLlegadaUsa35DiasYFabricacionSigueEn31() {
        var d = new DatosB1(PG, null);

        List<Map<String, Object>> llegadas = d.sql.queryForList("""
            select estimacion_cantidad, estimacion_tipo, estimacion_fuente from definicion_etapa
            where registra_llegada and estimacion_cantidad is not null""");
        assertThat(llegadas).isNotEmpty().allSatisfy(fila -> {
            assertThat(fila.get("estimacion_cantidad")).isEqualTo(35);
            assertThat(fila.get("estimacion_tipo")).isEqualTo("DIAS_CORRIDOS");
            assertThat(fila.get("estimacion_fuente")).isEqualTo("DECISION_2026_11_29");
        });
        List<Integer> fabricacion = d.sql.queryForList(
                "select estimacion_cantidad from definicion_etapa where nombre = 'Fabricación' and estimacion_cantidad is not null",
                Integer.class);
        assertThat(fabricacion).isNotEmpty().containsOnly(31);
    }
}
