package bo.prollajta.citas.profesionales.dominio;

import java.time.LocalDate;

/**
 * @param departamento nulo = nacional
 * @param atiende si esta clínica trabaja ese día (PRO-17)
 */
public record Feriado(int id, LocalDate fecha, String nombre, Departamento departamento, boolean atiende) {

    public boolean aplicaEn(Sede sede) {
        return departamento == null || departamento == sede.departamento();
    }
}
