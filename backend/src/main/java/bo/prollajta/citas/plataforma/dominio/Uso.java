package bo.prollajta.citas.plataforma.dominio;

/** Consumo del mes, para compararlo con los límites del plan. */
public record Uso(int citasCreadas, int whatsappEnviados) {}
