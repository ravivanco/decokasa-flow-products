package com.decokasa.seguimiento.archivos;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.decokasa.seguimiento.compartido.application.port.out.Reloj;
import com.decokasa.seguimiento.compartido.domain.CodigoPais;
import com.decokasa.seguimiento.compartido.domain.CodigoRol;
import com.decokasa.seguimiento.compartido.domain.DatoDuplicado;
import com.decokasa.seguimiento.compartido.domain.SinPermiso;
import com.decokasa.seguimiento.compartido.domain.Solicitante;
import com.decokasa.seguimiento.embarques.adapter.out.persistence.ProveedoresSql;
import com.decokasa.seguimiento.embarques.application.port.in.GestionarProveedores;
import com.decokasa.seguimiento.embarques.application.usecase.ProveedoresCasoDeUso;
import com.decokasa.seguimiento.usuarios.application.port.in.ConsultarResponsables;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Proveedores del BL (V44, 2026-11-29): catálogo de la admin. SQL real; datos ficticios. */
@Testcontainers
class ProveedoresIT {
    @Container static final PostgreSQLContainer PG = new PostgreSQLContainer("postgres:17");
    DatosB1 d;
    TransactionTemplate tx;
    ProveedoresCasoDeUso caso;
    final ConsultarResponsables usuarios = mock(ConsultarResponsables.class);
    final UUID adminId = UUID.randomUUID();
    final UUID chinaId = UUID.randomUUID();
    final Solicitante admin = new Solicitante(adminId, Set.of(new CodigoRol("admin")));
    final Solicitante china = new Solicitante(chinaId, Set.of(new CodigoRol("compras_china")));

    @BeforeEach void preparar() {
        d = new DatosB1(PG, null);
        d.poblar(1, "0".repeat(64), "ficticio/clave");
        tx = new TransactionTemplate(new DataSourceTransactionManager(d.ds));
        Reloj reloj = () -> Instant.parse("2026-11-29T15:00:00Z");
        caso = new ProveedoresCasoDeUso(new ProveedoresSql(d.ds), usuarios, reloj);
        when(usuarios.estado(adminId)).thenReturn(Optional.of(new ConsultarResponsables.EstadoVigente(adminId, true,
                Set.of(new CodigoRol("admin")), Set.of(CodigoPais.EC))));
        when(usuarios.estado(chinaId)).thenReturn(Optional.of(new ConsultarResponsables.EstadoVigente(chinaId, true,
                Set.of(new CodigoRol("compras_china")), Set.of(CodigoPais.EC))));
    }

    <T> T enTx(Supplier<T> accion) { return tx.execute(s -> accion.get()); }

    @Test void empiezaConDecokasaYLatinoamericaYCualquieraLaConsulta() {
        assertThat(enTx(() -> caso.listar(china))).extracting(GestionarProveedores.Proveedor::nombre)
                .containsExactly("DECOKASA", "Latinoamérica");
    }

    @Test void laAdminCreaRenombraYEliminaSinRepetirNombres() {
        var nuevo = enTx(() -> caso.crear(admin, "  Fábrica   Ficticia  "));
        assertThat(nuevo.nombre()).isEqualTo("Fábrica Ficticia");
        assertThatThrownBy(() -> enTx(() -> caso.crear(admin, "fábrica ficticia"))).isInstanceOf(DatoDuplicado.class);
        assertThatThrownBy(() -> enTx(() -> caso.renombrar(admin, nuevo.id(), "decokasa"))).isInstanceOf(DatoDuplicado.class);

        enTx(() -> caso.renombrar(admin, nuevo.id(), "Fábrica Renombrada"));
        tx.executeWithoutResult(s -> caso.eliminar(admin, nuevo.id()));

        assertThat(enTx(() -> caso.listar(admin))).extracting(GestionarProveedores.Proveedor::nombre)
                .containsExactly("DECOKASA", "Latinoamérica");
        // Eliminado, el nombre vuelve a estar libre.
        assertThatCode(() -> enTx(() -> caso.crear(admin, "Fábrica Renombrada"))).doesNotThrowAnyException();
    }

    @Test void soloLaAdminGestionaLaLista() {
        assertThatThrownBy(() -> enTx(() -> caso.crear(china, "Otra"))).isInstanceOf(SinPermiso.class);
        var decokasa = enTx(() -> caso.listar(china)).getFirst();
        assertThatThrownBy(() -> enTx(() -> caso.renombrar(china, decokasa.id(), "Otra"))).isInstanceOf(SinPermiso.class);
        assertThatThrownBy(() -> tx.executeWithoutResult(s -> caso.eliminar(china, decokasa.id()))).isInstanceOf(SinPermiso.class);
    }

    @Test void renombrarActualizaLosBlQueLoUsanYEliminarNoLosToca() {
        UUID bl = UUID.randomUUID();
        d.sql.update("""
            insert into embarque_bl(id,pais_codigo,codigo,codigo_normalizado,creado_por,creado_en,actualizado_en,importadora)
            values (?,'EC','BL-FICTICIO','BL-FICTICIO',?,now(),now(),'Latinoamérica')""", bl, d.usuario);
        var latinoamerica = enTx(() -> caso.listar(admin)).get(1);

        enTx(() -> caso.renombrar(admin, latinoamerica.id(), "Latinoamérica World"));
        assertThat(d.sql.queryForObject("select importadora from embarque_bl where id=?", String.class, bl))
                .isEqualTo("Latinoamérica World");

        tx.executeWithoutResult(s -> caso.eliminar(admin, latinoamerica.id()));
        assertThat(d.sql.queryForObject("select importadora from embarque_bl where id=?", String.class, bl))
                .isEqualTo("Latinoamérica World");
    }
}
