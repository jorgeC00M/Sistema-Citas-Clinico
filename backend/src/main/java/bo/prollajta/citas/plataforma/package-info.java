/** Clínicas y consultorios. En M0 solo sus datos básicos; planes y suscripciones llegan en M1. */
@ApplicationModule(allowedDependencies = {"compartido", "auditoria", "mensajeria"})
package bo.prollajta.citas.plataforma;

import org.springframework.modulith.ApplicationModule;
