package com.decokasa.seguimiento.archivos;

import static org.assertj.core.api.Assertions.*;

import com.decokasa.seguimiento.archivos.adapter.out.almacen.VerificadorFormatoEnDisco;
import com.decokasa.seguimiento.archivos.domain.FormatoArchivo;
import com.decokasa.seguimiento.archivos.domain.TipoArchivoNoAceptado;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** V42 (2026-11-29): ZIP y RAR solo donde la etapa los admite (Codificación), comprobados por su firma. Ficticios. */
class ComprimidosV42Test {
    @TempDir Path disco;

    static byte[] zipValido() throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("codificacion-ficticia.txt"));
            zip.write("contenido ficticio".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return bytes.toByteArray();
    }

    static final byte[] RAR5 = {0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x01, 0x00, 0x33, (byte) 0x92, (byte) 0xB5, (byte) 0xE5};
    static final byte[] RAR4 = {0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x00, (byte) 0xCF, (byte) 0x90, 0x73, 0x00, 0x00};

    void verificar(byte[] contenido, String nombre) throws IOException {
        Files.write(disco.resolve("recibido"), contenido);
        new VerificadorFormatoEnDisco(disco).verificar("recibido", FormatoArchivo.desdeNombre(nombre, true));
    }

    @ParameterizedTest @ValueSource(strings = {"codificacion.zip", "CODIFICACION.ZIP", "fotos.rar", "FOTOS.RAR"})
    void fueraDeCodificacionLosComprimidosSeRechazan(String nombre) {
        assertThatThrownBy(() -> FormatoArchivo.desdeNombre(nombre)).isInstanceOf(TipoArchivoNoAceptado.class);
        assertThatThrownBy(() -> FormatoArchivo.desdeNombre(nombre, false)).isInstanceOf(TipoArchivoNoAceptado.class);
    }

    @Test void enCodificacionSeAdmitenConSuTipoCanonico() {
        assertThat(FormatoArchivo.desdeNombre("codificacion.zip", true)).isEqualTo(FormatoArchivo.ZIP);
        assertThat(FormatoArchivo.ZIP.mime()).isEqualTo("application/zip");
        assertThat(FormatoArchivo.desdeNombre("fotos.rar", true)).isEqualTo(FormatoArchivo.RAR);
        assertThat(FormatoArchivo.RAR.mime()).isEqualTo("application/vnd.rar");
        // Los formatos de siempre siguen igual en cualquier etapa.
        assertThat(FormatoArchivo.desdeNombre("solicitud.xlsx", true)).isEqualTo(FormatoArchivo.XLSX);
        assertThat(FormatoArchivo.desdeNombre("solicitud.pdf", false)).isEqualTo(FormatoArchivo.PDF);
    }

    @Test void unZipYUnRarDeVerdadPasanLaComprobacion() throws IOException {
        assertThatCode(() -> verificar(zipValido(), "codificacion.zip")).doesNotThrowAnyException();
        assertThatCode(() -> verificar(RAR5, "fotos.rar")).doesNotThrowAnyException();
        assertThatCode(() -> verificar(RAR4, "fotos-antiguo.rar")).doesNotThrowAnyException();
    }

    @Test void unArchivoRenombradoAZipORarSeRechaza() throws IOException {
        byte[] ejecutable = {0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00};
        byte[] pdf = "%PDF-1.7 ficticio".getBytes(StandardCharsets.US_ASCII);

        assertThatThrownBy(() -> verificar(ejecutable, "programa.zip")).isInstanceOf(TipoArchivoNoAceptado.class);
        assertThatThrownBy(() -> verificar(pdf, "documento.rar")).isInstanceOf(TipoArchivoNoAceptado.class);
        assertThatThrownBy(() -> verificar(zipValido(), "zip-renombrado.rar")).isInstanceOf(TipoArchivoNoAceptado.class);
        assertThatThrownBy(() -> verificar(RAR5, "rar-renombrado.zip")).isInstanceOf(TipoArchivoNoAceptado.class);
    }
}
