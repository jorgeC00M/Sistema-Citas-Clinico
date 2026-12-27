package bo.prollajta.citas.plataforma.dominio;

public enum Periodo {
    MENSUAL(1),
    ANUAL(12);

    private final int meses;

    Periodo(int meses) {
        this.meses = meses;
    }

    int meses() {
        return meses;
    }
}
