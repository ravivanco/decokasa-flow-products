package com.decokasa.seguimiento.archivos.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import com.decokasa.seguimiento.archivos.application.port.out.AdjuntoRepositorio;
import com.decokasa.seguimiento.archivos.application.port.out.AlmacenArchivos;
import com.decokasa.seguimiento.archivos.application.port.out.SesionCargaDrive;
import com.decokasa.seguimiento.archivos.domain.CargaArchivo;
import com.decokasa.seguimiento.archivos.domain.ProblemaCarga;
import com.decokasa.seguimiento.compartido.domain.CodigoError;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Diagnóstico de la confirmación en Drive (ADR-0034): las comprobaciones son las mismas de siempre, pero ahora dicen
 * cuál falló, para el registro del servidor y sin datos privados. Datos ficticios.
 */
class ComprobacionDriveDiagnosticoTest {

    private static final String DRIVE_ID = "1ArchivoFicticio0123456789abcdefghij";
    private static final String CARPETA = "1CarpetaFicticia0123456789abcdefghij";
    private static final String ENLACE = "https://drive.google.com/file/d/" + DRIVE_ID + "/view?usp=drivesdk";

    private final CargaArchivo carga = new CargaArchivo(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
            UUID.randomUUID(), 1, UUID.randomUUID(), "solicitud.pdf", "Solicitud", 887_304, 887_304,
            CargaArchivo.Estado.RECIBIENDO, UUID.randomUUID(), null, null, Instant.EPOCH, Instant.EPOCH);
    private final SesionCargaDrive.Estado estado = new SesionCargaDrive.Estado(DRIVE_ID, CARPETA, new byte[] {1});

    private AlmacenArchivos.Remoto remoto(long tamano, String adjunto, List<String> padres, boolean propietario,
            String tipo, String enlace) {
        return new AlmacenArchivos.Remoto(DRIVE_ID, tamano, enlace, adjunto, carga.pedidoId().toString(),
                carga.entradaId().toString(), padres, tipo, "", "", false, propietario, "", "", "solicitud.pdf");
    }

    private AlmacenArchivos.Remoto correcto() {
        return remoto(887_304, carga.adjuntoReservadoId().toString(), List.of(CARPETA), true, "application/pdf", ENLACE);
    }

    @Test
    void sinDiferenciasNoHayFallos() {
        assertThat(CargaADriveCasoDeUso.comprobacionesFallidas(carga, estado, correcto())).isEmpty();
    }

    @Test
    void indicaLaCarpetaCuandoDriveGuardaElArchivoEnOtra() {
        var r = remoto(887_304, carga.adjuntoReservadoId().toString(), List.of("1OtraCarpeta0123456789abcdefghijkl"),
                true, "application/pdf", ENLACE);

        assertThat(CargaADriveCasoDeUso.comprobacionesFallidas(carga, estado, r))
                .isEqualTo("carpeta(padres=1,esperada_entre_ellos=false)");
    }

    @Test
    void distingueMarcaVaciaDeMarcaDistintaYJuntaVariosFallos() {
        var r = remoto(10, "", List.of(CARPETA), false, "application/pdf", ENLACE);

        assertThat(CargaADriveCasoDeUso.comprobacionesFallidas(carga, estado, r))
                .isEqualTo("tamano(drive=10,esperado=887304),marca_adjunto(vacia),no_propietario");
        var distinta = remoto(887_304, UUID.randomUUID().toString(), List.of(CARPETA), true, "application/pdf", ENLACE);
        assertThat(CargaADriveCasoDeUso.comprobacionesFallidas(carga, estado, distinta)).isEqualTo("marca_adjunto(distinta)");
    }

    @Test
    void elEnlaceVacioOConOtroFormatoSeNombraSinCopiarloAlRegistro() {
        var vacio = remoto(887_304, carga.adjuntoReservadoId().toString(), List.of(CARPETA), true, "application/pdf", "");
        var otro = remoto(887_304, carga.adjuntoReservadoId().toString(), List.of(CARPETA), true, "application/pdf",
                "https://ejemplo.test/file/d/" + DRIVE_ID);

        assertThat(CargaADriveCasoDeUso.comprobacionesFallidas(carga, estado, vacio)).isEqualTo("enlace(vacio)");
        String fallos = CargaADriveCasoDeUso.comprobacionesFallidas(carga, estado, otro);
        assertThat(fallos).isEqualTo("enlace(otro_formato)");
        assertThat(fallos).doesNotContain(DRIVE_ID, "ejemplo.test", carga.pedidoId().toString());
    }

    @Test
    void unExcelConEnlaceDeHojasDeCalculoPasaTodasLasComprobaciones() {
        // Caso real de producción (2026-11-29): Drive devuelve docs.google.com para un .xlsx y se rechazaba.
        var excel = remoto(887_304, carga.adjuntoReservadoId().toString(), List.of(CARPETA), true,
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "https://docs.google.com/spreadsheets/d/" + DRIVE_ID + "/edit?usp=drivesdk&ouid=1&rtpof=true&sd=true");

        assertThat(CargaADriveCasoDeUso.comprobacionesFallidas(carga, estado, excel)).isEmpty();
        // El registro del documento acepta el mismo enlace (en producción fallaba aquí después del primer arreglo).
        var enDrive = new AdjuntoRepositorio.EnDrive(excel.id(), excel.enlace(), CARPETA);
        assertThat(enDrive.enlace()).startsWith("https://docs.google.com/");
    }

    @Test
    void elDiagnosticoNoCambiaElMensajeNiElCodigoParaLaPersona() {
        ProblemaCarga conDetalle = ProblemaCarga.conflicto("carpeta(padres=1,esperada_entre_ellos=false)");

        assertThat(conDetalle.codigo()).isEqualTo(CodigoError.CARGA_CONFLICTO);
        assertThat(conDetalle.getMessage()).isEqualTo(ProblemaCarga.conflicto().getMessage());
        assertThat(conDetalle.getMessage()).doesNotContain("carpeta");
        assertThat(conDetalle.diagnostico()).isEqualTo("carpeta(padres=1,esperada_entre_ellos=false)");
        assertThat(ProblemaCarga.conflicto().diagnostico()).isEmpty();
    }
}
