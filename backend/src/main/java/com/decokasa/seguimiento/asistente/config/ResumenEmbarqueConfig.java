package com.decokasa.seguimiento.asistente.config;

import com.decokasa.seguimiento.asistente.adapter.in.tareas.TareaLecturaSolicitudes;
import com.decokasa.seguimiento.asistente.application.port.in.ResumenesDeEmbarque;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * ADR-0037: lectura automática de Solicitudes. Activa por defecto; si la IA está apagada o sin tarifa validada, cada
 * pasada no hace nada (las lecturas esperan sin gastar). Se apaga con {@code decokasa.ia.lecturas.automatico=false}.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "decokasa.ia.lecturas.automatico", havingValue = "true", matchIfMissing = true)
public class ResumenEmbarqueConfig {

    @Bean
    TareaLecturaSolicitudes tareaLecturaSolicitudes(ResumenesDeEmbarque resumenes) {
        return new TareaLecturaSolicitudes(resumenes);
    }
}
