package bo.prollajta.citas.mensajeria;

public interface Correos {

    /**
     * Envía en segundo plano. Dentro de una transacción espera a que se confirme, para no avisar de algo que al final
     * no ocurrió. Un fallo se registra en el log y no afecta a quien llama.
     */
    void enviar(Correo correo);

    record Correo(String para, String asunto, String texto) {
        @Override
        public String toString() {
            return "Correo[asunto=" + asunto + "]";
        }
    }
}
