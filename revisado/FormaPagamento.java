import java.util.Locale;

/**
 * Formas de pagamento aceitas pelo {@link ProcessadorPedidos}.
 *
 * <p>Substitui as "strings mágicas" do código original ({@code "PIX"},
 * {@code "CREDITO"}). Valores desconhecidos deixam de cair silenciosamente
 * no {@code default} com acréscimo zero e passam a ser rejeitados.</p>
 */
public enum FormaPagamento {
    PIX,
    CREDITO;

    /**
     * Converte o texto recebido na forma de pagamento correspondente.
     * Espaços nas pontas são removidos e maiúsculas/minúsculas são ignoradas
     * ({@code " pix "} é aceito como {@link #PIX}).
     *
     * @param valor texto informado pelo chamador
     * @return a forma de pagamento correspondente
     * @throws IllegalArgumentException se o valor for nulo, vazio ou não suportado
     */
    public static FormaPagamento converter(String valor) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("Forma de pagamento não informada.");
        }
        String normalizado = valor.trim().toUpperCase(Locale.ROOT);
        for (FormaPagamento forma : values()) {
            if (forma.name().equals(normalizado)) {
                return forma;
            }
        }
        throw new IllegalArgumentException("Forma de pagamento não suportada: " + valor);
    }
}
