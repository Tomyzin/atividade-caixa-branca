import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.logging.Logger;

/**
 * Processa pedidos: soma os itens, aplica desconto VIP e acréscimo conforme a
 * forma de pagamento, e registra o resultado do último processamento.
 *
 * <p><b>Versão revisada</b> do código legado (pasta {@code original/}).
 * Principais mudanças (detalhadas no README, seção 8):</p>
 * <ul>
 *   <li>Valores monetários calculados com {@link BigDecimal} (2 casas, HALF_EVEN).</li>
 *   <li>Entradas validadas antes do cálculo (preços, forma de pagamento, parcelas).</li>
 *   <li>Estado reiniciado a cada chamada: um pedido recusado nunca herda a aprovação anterior.</li>
 *   <li>Sem captura genérica e vazia: só {@link IllegalArgumentException} de validação é tratada,
 *       e o motivo fica disponível em {@link #getMotivoRecusa()} e no log.</li>
 *   <li>Constantes nomeadas no lugar dos números mágicos.</li>
 * </ul>
 *
 * <p>Regras de negócio preservadas do original: desconto VIP de 10% somente quando o
 * subtotal é <b>estritamente maior</b> que R$ 100,00; acréscimo do crédito calculado sobre o
 * subtotal já com desconto (3% à vista, 8% parcelado); PIX sem acréscimo.</p>
 *
 * <p>Premissas adicionadas (documentadas no README): pedido precisa ter pelo menos um item e
 * valor maior que zero; PIX somente em 1 parcela; crédito de 1 a {@value #PARCELAS_MAXIMAS} parcelas.</p>
 */
public class ProcessadorPedidos {

    private static final Logger LOGGER = Logger.getLogger(ProcessadorPedidos.class.getName());

    /** Quantidade de casas decimais usada para valores em reais. */
    private static final int ESCALA_MONETARIA = 2;
    /** Arredondamento bancário, evita viés acumulado em muitos pedidos. */
    private static final RoundingMode ARREDONDAMENTO = RoundingMode.HALF_EVEN;

    static final BigDecimal TAXA_CREDITO_A_VISTA = new BigDecimal("0.03");
    static final BigDecimal TAXA_CREDITO_PARCELADO = new BigDecimal("0.08");
    static final BigDecimal FATOR_DESCONTO_VIP = new BigDecimal("0.90");
    static final BigDecimal LIMITE_DESCONTO_VIP = new BigDecimal("100.00");
    static final int PARCELAS_MINIMAS = 1;
    static final int PARCELAS_MAXIMAS = 12;

    private BigDecimal ultimoTotal = BigDecimal.ZERO;
    private boolean aprovado = false;
    private String motivoRecusa = null;

    /**
     * Calcula o acréscimo de um subtotal conforme a forma de pagamento.
     *
     * @param pagamento "PIX" ou "CREDITO" (sem diferenciar maiúsculas/minúsculas)
     * @param subtotal  valor base, finito e maior ou igual a zero
     * @param parcelas  1 para PIX; de 1 a 12 para crédito
     * @return acréscimo arredondado em 2 casas decimais
     * @throws IllegalArgumentException se algum argumento for inválido
     */
    public double calcularAcrescimo(String pagamento, double subtotal, int parcelas) {
        FormaPagamento forma = FormaPagamento.converter(pagamento);
        validarValorMonetario(subtotal, "Subtotal");
        validarParcelas(forma, parcelas);
        return acrescimoPara(forma, paraMoeda(BigDecimal.valueOf(subtotal)), parcelas).doubleValue();
    }

    /**
     * Processa um pedido e atualiza o estado do processador.
     *
     * <p>O estado é sempre reiniciado no início: se o pedido for recusado,
     * {@link #isAprovado()} passa a ser {@code false}, {@link #getUltimoTotal()} volta a
     * zero e {@link #getMotivoRecusa()} informa o motivo. Exceções que não sejam de
     * validação <b>não</b> são capturadas e chegam ao chamador.</p>
     *
     * @param precos    preços dos itens (não nulo, não vazio, cada preço finito e &gt;= 0)
     * @param pagamento forma de pagamento
     * @param vip       se o cliente é VIP
     * @param parcelas  quantidade de parcelas
     * @return {@code true} se o pedido foi aprovado; {@code false} se foi recusado
     */
    public synchronized boolean processar(double[] precos, String pagamento, boolean vip, int parcelas) {
        reiniciarEstado();
        try {
            FormaPagamento forma = FormaPagamento.converter(pagamento);
            validarParcelas(forma, parcelas);
            BigDecimal subtotal = somarItens(precos);
            subtotal = aplicarDescontoVip(subtotal, vip);
            BigDecimal total = subtotal.add(acrescimoPara(forma, subtotal, parcelas));

            ultimoTotal = total;
            aprovado = true;
            return true;
        } catch (IllegalArgumentException e) {
            // Captura ESPECÍFICA e não vazia: o pedido é recusado de forma explícita,
            // o estado fica consistente e o motivo é registrado e exposto ao chamador.
            motivoRecusa = e.getMessage();
            LOGGER.warning("Pedido recusado: " + motivoRecusa);
            return false;
        }
    }

    /** @return total do último pedido aprovado na última chamada, ou 0 se ela foi recusada */
    public double getUltimoTotal() {
        return ultimoTotal.doubleValue();
    }

    /** @return se a última chamada a {@link #processar} aprovou o pedido */
    public boolean isAprovado() {
        return aprovado;
    }

    /** @return motivo da recusa da última chamada, ou {@code null} se foi aprovada */
    public String getMotivoRecusa() {
        return motivoRecusa;
    }

    // ------------------------------------------------------------------ auxiliares

    private void reiniciarEstado() {
        ultimoTotal = BigDecimal.ZERO;
        aprovado = false;
        motivoRecusa = null;
    }

    /** Soma os itens validando cada preço; antes, preços negativos eram ignorados em silêncio. */
    private BigDecimal somarItens(double[] precos) {
        if (precos == null || precos.length == 0) {
            throw new IllegalArgumentException("Pedido sem itens.");
        }
        BigDecimal soma = BigDecimal.ZERO;
        for (int i = 0; i < precos.length; i++) {
            validarValorMonetario(precos[i], "Preço do item " + i);
            soma = soma.add(BigDecimal.valueOf(precos[i]));
        }
        if (soma.signum() == 0) {
            throw new IllegalArgumentException("Pedido com valor total zero.");
        }
        return paraMoeda(soma);
    }

    private BigDecimal aplicarDescontoVip(BigDecimal subtotal, boolean vip) {
        if (vip && subtotal.compareTo(LIMITE_DESCONTO_VIP) > 0) {
            return paraMoeda(subtotal.multiply(FATOR_DESCONTO_VIP));
        }
        return subtotal;
    }

    private BigDecimal acrescimoPara(FormaPagamento forma, BigDecimal subtotal, int parcelas) {
        // switch sobre enum é exaustivo: não existe mais "default" silencioso.
        BigDecimal taxa = switch (forma) {
            case PIX -> BigDecimal.ZERO;
            case CREDITO -> parcelas > 1 ? TAXA_CREDITO_PARCELADO : TAXA_CREDITO_A_VISTA;
        };
        return paraMoeda(subtotal.multiply(taxa));
    }

    private static void validarValorMonetario(double valor, String descricao) {
        if (Double.isNaN(valor) || Double.isInfinite(valor)) {
            throw new IllegalArgumentException(descricao + " não é um número finito: " + valor);
        }
        if (valor < 0) {
            throw new IllegalArgumentException(descricao + " negativo: " + valor);
        }
    }

    private static void validarParcelas(FormaPagamento forma, int parcelas) {
        if (forma == FormaPagamento.PIX && parcelas != 1) {
            throw new IllegalArgumentException("PIX deve ser pago em 1 parcela; recebido: " + parcelas);
        }
        if (parcelas < PARCELAS_MINIMAS || parcelas > PARCELAS_MAXIMAS) {
            throw new IllegalArgumentException("Quantidade de parcelas fora do intervalo "
                    + PARCELAS_MINIMAS + ".." + PARCELAS_MAXIMAS + ": " + parcelas);
        }
    }

    private static BigDecimal paraMoeda(BigDecimal valor) {
        return valor.setScale(ESCALA_MONETARIA, ARREDONDAMENTO);
    }
}
