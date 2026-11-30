package com.decokasa.seguimiento.embarques.adapter.out.persistence;

import com.decokasa.seguimiento.compartido.domain.DatoDuplicado;
import com.decokasa.seguimiento.embarques.application.port.out.ProveedoresRepositorio;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Proveedores del BL (V44). Las transacciones las abre la configuración del módulo (ADR-0012). */
@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class ProveedoresSql implements ProveedoresRepositorio {

    private static final String YA_EXISTE = "Ya hay un proveedor con ese nombre.";
    private final NamedParameterJdbcTemplate sql;

    public ProveedoresSql(DataSource fuente) {
        sql = new NamedParameterJdbcTemplate(fuente);
    }

    @Override
    public List<Proveedor> activos() {
        return sql.query("select id, nombre from proveedor where activo order by lower(nombre)", Map.of(),
                (r, n) -> new Proveedor(r.getObject("id", UUID.class), r.getString("nombre")));
    }

    @Override
    public Optional<Proveedor> activoPorNombre(String nombre) {
        return sql.query("select id, nombre from proveedor where activo and lower(nombre) = lower(:nombre)",
                Map.of("nombre", nombre), (r, n) -> new Proveedor(r.getObject("id", UUID.class), r.getString("nombre")))
                .stream().findFirst();
    }

    @Override
    public Optional<Proveedor> activoPorId(UUID id) {
        return sql.query("select id, nombre from proveedor where activo and id = :id for update", Map.of("id", id),
                (r, n) -> new Proveedor(r.getObject("id", UUID.class), r.getString("nombre"))).stream().findFirst();
    }

    @Override
    public void insertar(UUID id, String nombre, Instant ahora) {
        try {
            sql.update("insert into proveedor (id, nombre, creado_en, actualizado_en) values (:id, :nombre, :ahora, :ahora)",
                    new MapSqlParameterSource("id", id).addValue("nombre", nombre).addValue("ahora", Timestamp.from(ahora)));
        } catch (DuplicateKeyException repetido) {
            throw new DatoDuplicado("nombre", YA_EXISTE);
        }
    }

    @Override
    public boolean renombrar(UUID id, String nuevo, Instant ahora) {
        var parametros = new MapSqlParameterSource("id", id).addValue("nuevo", nuevo).addValue("ahora", Timestamp.from(ahora));
        String anterior = sql.query("select nombre from proveedor where activo and id = :id for update", parametros,
                (r, n) -> r.getString("nombre")).stream().findFirst().orElse(null);
        if (anterior == null) {
            return false;
        }
        try {
            sql.update("update proveedor set nombre = :nuevo, actualizado_en = :ahora where id = :id", parametros);
        } catch (DuplicateKeyException repetido) {
            throw new DatoDuplicado("nombre", YA_EXISTE);
        }
        // Los BL vigentes siguen al proveedor; la foto de cada envío (solo inserción) conserva lo presentado.
        sql.update("""
                update embarque_bl set importadora = :nuevo, actualizado_en = :ahora, version = version + 1
                where importadora = :anterior""",
                parametros.addValue("anterior", anterior));
        return true;
    }

    @Override
    public boolean desactivar(UUID id, Instant ahora) {
        return sql.update("update proveedor set activo = false, actualizado_en = :ahora where id = :id and activo",
                new MapSqlParameterSource("id", id).addValue("ahora", Timestamp.from(ahora))) == 1;
    }
}
