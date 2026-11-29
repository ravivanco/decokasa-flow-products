package com.decokasa.seguimiento.asistente.adapter.out.openai;

/**
 * Clave de API de OpenAI de la empresa (DECOKASA_OPENAI_API_KEY; ADR-0036). Nunca se registra, se devuelve ni se busca en
 * otra fuente (no se lee OPENAI_API_KEY del equipo): {@link #toString()} la oculta.
 */
public record CredencialOpenAI(String valor) {

    public CredencialOpenAI {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("Falta la clave de API de OpenAI de Decokasa");
        }
        valor = valor.strip();
    }

    @Override
    public String toString() {
        return "CredencialOpenAI[PROTEGIDA]";
    }
}
