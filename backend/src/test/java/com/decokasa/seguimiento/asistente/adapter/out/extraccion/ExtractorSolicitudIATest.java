package com.decokasa.seguimiento.asistente.adapter.out.extraccion;

import static org.assertj.core.api.Assertions.assertThat;

import com.decokasa.seguimiento.asistente.application.port.out.AsistenteIA;
import com.decokasa.seguimiento.asistente.domain.SolicitudLeida;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** ADR-0037: la salida de la IA se interpreta con cuidado y las sumas se comprueban en código. */
class ExtractorSolicitudIATest {

    private static final String SALIDA = """
            {"productos":[
              {"codigo":"EXT10","codigo_proveedor":"EXT 02 /10","descripcion":null,
               "cantidades":[{"concepto":"Paneles","cantidad":640},{"concepto":"Ángulos","cantidad":192}]},
              {"codigo":"EXT20","codigo_proveedor":"EXT 02 /20","descripcion":null,
               "cantidades":[{"concepto":"Paneles","cantidad":880},{"concepto":"Ángulos","cantidad":264}]},
              {"codigo":"  ","codigo_proveedor":null,"descripcion":null,"cantidades":[]}],
             "totales":[{"concepto":"Paneles","cantidad":1520},{"concepto":"ángulos","cantidad":456}],
             "avisos":["El código chino de EXT10 no coincide entre hojas."]}
            """;

    private final ExtractorSolicitudIA extractor = new ExtractorSolicitudIA(new SinProveedor(),
            JsonMapper.builder().build());

    @Test
    void interpretaProductosYCantidades() {
        SolicitudLeida leida = extractor.interpretar(SALIDA).orElseThrow();

        assertThat(leida.productos()).extracting(SolicitudLeida.Producto::codigo).containsExactly("EXT10", "EXT20");
        assertThat(leida.totalesCalculados()).containsExactly(
                new SolicitudLeida.Cantidad("Paneles", new BigDecimal("1520")),
                new SolicitudLeida.Cantidad("Ángulos", new BigDecimal("456")));
        assertThat(leida.avisos()).containsExactly("El código chino de EXT10 no coincide entre hojas.");
        assertThat(leida.avisosDeTotales()).isEmpty();
    }

    @Test
    void avisaCuandoElTotalDeclaradoNoCuadra() {
        SolicitudLeida leida = extractor.interpretar(SALIDA.replace("\"cantidad\":1520", "\"cantidad\":1600"))
                .orElseThrow();

        assertThat(leida.avisosDeTotales())
                .containsExactly("El total de Paneles dice 1600, pero la suma de los productos da 1520.");
    }

    @Test
    void descartaSalidaInvalida() {
        assertThat(extractor.interpretar("")).isEmpty();
        assertThat(extractor.interpretar("{\"productos\": ")).isEmpty();
        assertThat(extractor.interpretar("{\"otra\": 1}")).isEmpty();
    }

    @Test
    void extraerUsaLaSalidaDelProveedor() {
        var resultado = extractor.extraer("29: B=EXT10", 1000);
        assertThat(resultado.solicitud().orElseThrow().productos()).hasSize(2);
        assertThat(resultado.fin()).isEqualTo(AsistenteIA.Fin.COMPLETA);
    }

    /** Este test no llama al proveedor. */
    private static final class SinProveedor implements AsistenteIA {

        @Override
        public Respuesta responder(Consulta consulta) {
            throw new UnsupportedOperationException();
        }

        @Override
        public long contarTokens(Consulta consulta) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Extraccion extraer(String instrucciones, String contenido, Map<String, Object> esquema, int maxTokens) {
            return new Extraccion(SALIDA, Fin.COMPLETA, Consumo.NINGUNO, "prueba");
        }
    }
}
