package com.decokasa.seguimiento.archivos;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** V42: solo las etapas de Codificación (A2 y B3, todas las versiones y países) admiten ZIP y RAR. SQL real. */
@Testcontainers
class ComprimidosEnCodificacionIT {
    @Container static final PostgreSQLContainer PG = new PostgreSQLContainer("postgres:17");

    @Test void soloCodificacionAdmiteComprimidos() {
        var d = new DatosB1(PG, null);

        List<String> conComprimidos = d.sql.queryForList("""
            select f.pais_codigo || '-' || f.tipo_flujo || f.version || '-' || e.numero || '-' || e.nombre
            from definicion_etapa e join definicion_flujo f on f.id = e.flujo_id
            where e.admite_comprimidos order by 1
            """, String.class);

        assertThat(conComprimidos).isNotEmpty().allSatisfy(etapa -> assertThat(etapa).endsWith("-Codificación"));
        assertThat(conComprimidos).allSatisfy(etapa -> assertThat(etapa).matches("..-(A\\d+-2|B\\d+-3)-Codificación"));
        assertThat(conComprimidos).contains("EC-A2-2-Codificación", "EC-B2-3-Codificación");
        Long codificacionSinMarca = d.sql.queryForObject(
                "select count(*) from definicion_etapa where nombre = 'Codificación' and not admite_comprimidos", Long.class);
        assertThat(codificacionSinMarca).isZero();
    }
}
