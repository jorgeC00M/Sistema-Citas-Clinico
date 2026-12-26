/** Quién entra y qué puede hacer: login, sesiones y membresías. */
@ApplicationModule(allowedDependencies = {"compartido", "auditoria", "plataforma", "mensajeria"})
package bo.prollajta.citas.identidad;

import org.springframework.modulith.ApplicationModule;
