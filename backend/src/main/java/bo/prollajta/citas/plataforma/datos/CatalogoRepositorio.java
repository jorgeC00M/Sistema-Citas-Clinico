package bo.prollajta.citas.plataforma.datos;

import bo.prollajta.citas.plataforma.dominio.Especialidad;
import bo.prollajta.citas.plataforma.dominio.Fila;
import bo.prollajta.citas.plataforma.dominio.Filtro;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Consultas de solo lectura que no son de una clínica en particular. */
@Repository
@Transactional(readOnly = true)
public class CatalogoRepositorio {

    private final JdbcClient db;

    CatalogoRepositorio(JdbcClient db) {
        this.db = db;
    }

    public List<Especialidad> especialidades() {
        return db.sql("select codigo, nombre from especialidad order by orden").query(Especialidad.class).list();
    }

    /** La función de la base devuelve filas solo si el usuario del contexto es superadministrador. */
    public List<Fila> clinicas(Filtro f, int limite) {
        return db.sql("""
                        select * from plataforma_organizaciones()
                        where (:texto::text is null or unaccent(nombre) ilike '%' || unaccent(:texto) || '%' or slug ilike '%' || :texto || '%')
                          and (:estado::text is null or estado = :estado) and (:plan::text is null or plan = :plan)
                          and (:ciudad::text is null or unaccent(ciudad) ilike unaccent(:ciudad))
                          and (:especialidad::text is null or especialidad = :especialidad)
                          and (not :conPago or pago_en_revision)
                          and (:antesDe::timestamptz is null or (creado_en, id) < (:antesDe::timestamptz, :antesDeId::uuid))
                        order by creado_en desc, id desc limit :limite
                        """)
                .param("texto", f.texto()).param("estado", f.estado() == null ? null : f.estado().name())
                .param("plan", f.plan()).param("ciudad", f.ciudad()).param("especialidad", f.especialidad())
                .param("conPago", f.conPago())
                .param("antesDe", f.antesDe() == null ? null : f.antesDe().atOffset(ZoneOffset.UTC))
                .param("antesDeId", f.antesDeId()).param("limite", limite)
                .query(Fila.class).list();
    }
}
