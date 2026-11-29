package com.decokasa.seguimiento.archivos.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Enlaces que Drive devuelve (webViewLink). Identificadores ficticios. */
class EnlaceDriveTest {

    @Test
    void aceptaElEnlaceDeUnPdfOUnaImagen() {
        assertThat(EnlaceDrive.valido("https://drive.google.com/file/d/1Ficticio0123/view?usp=drivesdk")).isTrue();
    }

    @Test
    void aceptaElEnlaceDeUnExcelQueDriveAbreConHojasDeCalculo() {
        // Así lo devolvió Drive en producción para un .xlsx (2026-11-29); antes se rechazaba y la carga no terminaba.
        assertThat(EnlaceDrive.valido(
                "https://docs.google.com/spreadsheets/d/1Ficticio0123/edit?usp=drivesdk&ouid=1&rtpof=true&sd=true")).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        "   ",
        "http://drive.google.com/file/d/1Ficticio0123/view",
        "https://drive.google.com.ejemplo.test/file/d/1Ficticio0123",
        "https://ejemplo.test/drive.google.com/file/d/1",
        "https://usuario@drive.google.com/file/d/1Ficticio0123",
        "https://drive.google.com:8443/file/d/1Ficticio0123",
        "https://drive.google.com/",
        "https://drive.google.com/file/d/1 con espacio",
        "javascript:alert(1)",
    })
    void rechazaCualquierOtroDestinoOFormato(String enlace) {
        assertThat(EnlaceDrive.valido(enlace)).isFalse();
    }

    @Test
    void rechazaUnEnlaceDemasiadoLargo() {
        assertThat(EnlaceDrive.valido("https://drive.google.com/file/d/" + "a".repeat(2100))).isFalse();
    }
}
