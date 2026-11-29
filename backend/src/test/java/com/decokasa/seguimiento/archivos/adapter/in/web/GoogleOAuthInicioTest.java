package com.decokasa.seguimiento.archivos.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** A dónde vuelve la persona tras conectar Google Drive (2026-11-29): al Inicio de la URL pública configurada. */
class GoogleOAuthInicioTest {

    @Test
    void conLaUrlPublicaDeProduccionVuelveASuInicio() {
        assertThat(GoogleOAuthController.inicioDecokasa("https://decokasa.ejemplo.test"))
                .isEqualTo("https://decokasa.ejemplo.test/inicio");
        assertThat(GoogleOAuthController.inicioDecokasa("https://decokasa.ejemplo.test/"))
                .isEqualTo("https://decokasa.ejemplo.test/inicio");
    }

    @Test
    void enDesarrolloAceptaLocalhostConPuerto() {
        assertThat(GoogleOAuthController.inicioDecokasa("http://localhost:3000")).isEqualTo("http://localhost:3000/inicio");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
        "http://decokasa.ejemplo.test",
        "https://usuario@decokasa.ejemplo.test",
        "https://decokasa.ejemplo.test/?siguiente=otro",
        "https://decokasa.ejemplo.test/#x",
        "javascript:alert(1)",
        "no es una url",
    })
    void sinUnaUrlPublicaSeguraNoRedirige(String url) {
        assertThat(GoogleOAuthController.inicioDecokasa(url)).isEmpty();
    }
}
