# Atividade de Teste de Caixa-Branca: Processamento de Pedidos (Cenário 3)

Vitor Tomirotte Hernandez, RA 251130  
Análise e Desenvolvimento de Sistemas, turma AS023TSN1  
Disciplina de UX/UI e Testes de Software  
Cenário 3: processamento de pedidos (`ProcessadorPedidos.java`)

## Sumário

1. [Introdução](#1-introdução)
2. [Como executar](#2-como-executar)
3. [Análise estática](#3-análise-estática)
4. [Grafos de fluxo de controle](#4-grafos-de-fluxo-de-controle)
5. [Complexidade ciclomática](#5-complexidade-ciclomática)
6. [Caminhos básicos](#6-caminhos-básicos)
7. [Casos de teste e resultados](#7-casos-de-teste-e-resultados)
8. [Correções e comparação antes/depois](#8-correções-e-comparação-antesdepois)
9. [Limitações](#9-limitações)
10. [Conclusão e referências](#10-conclusão-e-referências)

---

## 1. Introdução

O cenário que recebi foi o de processamento de pedidos. A classe `ProcessadorPedidos` tem dois métodos principais:

- `processar(...)` soma os preços dos itens, dá 10% de desconto para cliente VIP quando o subtotal passa de R$ 100 e guarda o resultado nos atributos `ultimoTotal` e `aprovado`;
- `calcularAcrescimo(...)` devolve o acréscimo da forma de pagamento: 0% no PIX, 3% no crédito à vista e 8% no crédito parcelado.

Os dois métodos conversam entre si. Na linha 36, `processar` chama `calcularAcrescimo` passando o subtotal já com o desconto. Se `calcularAcrescimo` lançar uma exceção (por exemplo, quando a forma de pagamento vem nula), ela sobe para o `try` de `processar` e cai num `catch` vazio. Foi olhando justamente para essa interação que encontrei o problema mais sério do código, explicado na seção 3.

Resumo do que fiz em cada etapa:

| Etapa | O que foi feito | Onde está |
|---|---|---|
| 1. Análise estática | 24 problemas encontrados e classificados | `PLANO_DE_TESTE.xlsx` (aba CAIXA BRANCA (ESTÁTICO)) e seção 3 |
| 2. Modelagem | 2 grafos, cálculo de V(G), caminhos básicos e matriz de testes | `diagramas/` e seções 4 a 7 |
| 3. Refatoração e testes | Versão corrigida e 59 testes automatizados | `revisado/`, `testes/`, `evidencias/` |
| 4. Repositório | Este README como relatório | raiz do projeto |

### Organização das pastas

```
atividade-caixa-branca/
├── original/          código-base sem nenhuma alteração
├── revisado/          versão corrigida (ProcessadorPedidos.java e FormaPagamento.java)
├── testes/            testes JUnit, o executor dos testes e um programa de demonstração
├── diagramas/         grafos em .dot (fonte), .png e .svg
├── evidencias/        prints das execuções
├── lib/               JUnit 4.13.2 e Hamcrest 1.3, para rodar sem internet
├── executar_testes.ps1    script para Windows
├── executar_testes.sh     script para Linux/macOS/Git Bash
├── PLANO_DE_TESTE.xlsx
└── README.md
```

Sobre o original: não mexi em nada no arquivo `original/ProcessadorPedidos.java`. Deixei a linha 1 em branco para que a numeração ficasse igual à do enunciado (a classe começa na linha 2 e o `return aprovado;` fica na linha 44). O hash SHA-256 do arquivo aparece no print `evidencias/evidencia_04_compilacao_e_checksum.png`.

---

## 2. Como executar

Só é preciso ter o JDK 17 ou mais novo instalado (eu testei com o Java 20 no meu notebook e com o Java 21 no Linux). Não precisa de Maven nem de internet, porque os JARs do JUnit já estão na pasta `lib/`.

No Windows (PowerShell):
```powershell
powershell -ExecutionPolicy Bypass -File .\executar_testes.ps1
```

No Linux, macOS ou Git Bash:
```bash
./executar_testes.sh
```

O script compila o original e o revisado em pastas separadas (as duas classes têm o mesmo nome, então não dá para compilar juntas), roda os testes de cada versão e mostra o resultado de cada caso no terminal.

O resultado esperado é este:

| Versão | Executados | Passaram | Falharam |
|---|---|---|---|
| Original | 28 | 19 | 9 |
| Revisado | 31 | 31 | 0 |

As 9 falhas do original não são erro do teste. São testes que escrevi de propósito esperando o comportamento correto, para mostrar que o código legado tem defeitos (o item 3.7 do enunciado permite isso). Os mesmos cenários passam na versão revisada.


No final, o script também roda o `testes/Demonstracao.java`, um programa curto que manda os mesmos seis pedidos para as duas versões. Ele usa só os métodos públicos que existem nas duas (`processar` e `getUltimoTotal`), então dá para ver a diferença lado a lado sem precisar ler os testes:

```
--- ORIGINAL
VIP, R$ 200 no crédito em 3x     -> aprovado = true  | ultimoTotal = 194.4
Sem itens (precos = null)        -> aprovado = true  | ultimoTotal = 194.4
Forma de pagamento nula          -> aprovado = true  | ultimoTotal = 194.4
Preço negativo                   -> aprovado = true  | ultimoTotal = 150.0
"credito" em minúsculo           -> aprovado = true  | ultimoTotal = 100.0
0,10 + 0,20 no PIX               -> aprovado = true  | ultimoTotal = 0.30000000000000004
--- REVISADO
VIP, R$ 200 no crédito em 3x     -> aprovado = true  | ultimoTotal = 194.4
[LOG WARNING] Pedido recusado: Pedido sem itens.
Sem itens (precos = null)        -> aprovado = false | ultimoTotal = 0.0
[LOG WARNING] Pedido recusado: Forma de pagamento não informada.
Forma de pagamento nula          -> aprovado = false | ultimoTotal = 0.0
[LOG WARNING] Pedido recusado: Preço do item 0 negativo: -5.0
Preço negativo                   -> aprovado = false | ultimoTotal = 0.0
"credito" em minúsculo           -> aprovado = true  | ultimoTotal = 103.0
0,10 + 0,20 no PIX               -> aprovado = true  | ultimoTotal = 0.3
```

No original, o segundo e o terceiro pedido deram erro e mesmo assim saíram como aprovados, com o total do primeiro pedido. No revisado eles são recusados com o motivo no log.

Para rodar só a versão corrigida, sem os testes:

```bash
javac -encoding UTF-8 -d build/demo revisado/*.java testes/Demonstracao.java
java -cp build/demo Demonstracao
```

---

## 3. Análise estática

Li o código original linha por linha procurando problemas e registrei tudo na planilha `PLANO_DE_TESTE.xlsx`, aba CAIXA BRANCA (ESTÁTICO), usando o modelo da disciplina. O modelo é um checklist (ID, item, status, artefato com erro e correção). Mantive essas colunas e acrescentei, à direita, as que o enunciado pede: descrição da ocorrência, categoria, severidade, justificativa e risco. Cada linha responde a uma pergunta do checklist; as vermelhas são problemas e as azuis são itens que conferi e estão certos. Abaixo está um resumo, com os mesmos códigos E01 a E24 da planilha.

Para a severidade, considerei crítico o que faz um pedido errado ser aprovado ou esconde um erro. Alto é quando o código aceita um dado inválido ou calcula um valor errado em uma situação comum. Média ficou para o que atrapalha a manutenção ou deixa uma regra ambígua, e baixa para estilo e redundância.

No total foram 2 problemas críticos, 7 altos, 10 médios e 5 baixos.

| ID | Método | Linhas | Categoria | Severidade | Problema |
|---|---|---|---|---|---|
| E01 | `processar` | 41–43 | Tratamento de exceções | Crítica | Captura genérica de RuntimeException com bloco vazio. NullPointerException (precos ou pagamento nulos) e qualquer erro futuro são engolidos sem log, sem relançar e sem alterar o retorno. |
| E02 | `processar` | 4, 39, 44 | Estado dos atributos / Falha lógica | Crítica | O atributo aprovado só recebe true e nunca volta a false. Após um pedido aprovado, qualquer chamada seguinte retorna true, mesmo que lance exceção antes da linha 39. |
| E03 | `processar / getUltimoTotal` | 38, 47–49 | Estado dos atributos | Alta | Quando o processamento falha, ultimoTotal mantém o valor do pedido anterior, e getUltimoTotal() devolve um total que não pertence ao último pedido. |
| E04 | `processar` | 28 | Validação de entrada | Alta | precos não é validado: null provoca NullPointerException em precos.length, que é absorvida pelo catch vazio. |
| E05 | `calcularAcrescimo` | 8 | Validação de entrada | Alta | switch sobre String chama pagamento.hashCode(); com null lança NullPointerException. Método público sem validação nem documentação do contrato. |
| E06 | `processar` | 29–31 | Falha lógica / Segurança | Alta | Preços negativos são descartados silenciosamente; o pedido segue e é aprovado como se o item não existisse. |
| E07 | `processar` | 29–30 | Condições de borda | Alta | NaN falha no teste >= 0 e é ignorado; Infinity passa no teste e gera total infinito, que é aprovado. |
| E08 | `processar` | 28, 37 | Condições de borda | Média | Carrinho vazio (ou só com itens ignorados) é aprovado com total 0. |
| E09 | `calcularAcrescimo` | 19–20 | Segurança / Falha lógica | Alta | Qualquer forma de pagamento desconhecida ("BOLETO", "pix", "") cai no default com acréscimo zero e o pedido é aprovado. A comparação também é sensível a maiúsculas e minúsculas. |
| E10 | `calcularAcrescimo` | 13 | Validação de entrada | Média | parcelas não é validado: 0, negativos e valores muito altos são aceitos. 0 e negativos são tratados como "à vista" (3%). |
| E11 | `calcularAcrescimo` | 9–11 | Regra de negócio / Validação | Baixa | PIX aceita qualquer número de parcelas sem crítica (o parâmetro é ignorado). |
| E12 | `processar / calcularAcrescimo` | 3, 7, 26, 36 | Confiabilidade / Boas práticas | Alta | Valores monetários em double (ponto flutuante binário): 0.1 + 0.2 = 0.30000000000000004, e não há arredondamento para centavos. |
| E13 | `processar` | 37 | Redundância / Código morto | Média | A condição é sempre verdadeira: subtotal ≥ 0 (negativos e NaN são filtrados) e o acréscimo ≥ 0. O ramo falso é inalcançável (caminho CP7 inviável). |
| E14 | `calcularAcrescimo` | 10, 20 | Redundância | Baixa | Atribuições redundantes: acrescimo já é inicializado com 0 na linha 7. |
| E15 | `calcularAcrescimo / processar` | 14, 16, 33, 34 | Legibilidade / Manutenção | Média | Números mágicos sem nome nem documentação de regra. |
| E16 | `calcularAcrescimo` | 9, 12 | Organização / Nomenclatura | Média | Strings mágicas espalhadas e comparação literal sensível a maiúsculas e minúsculas. |
| E17 | `Classe inteira` | 2–50 | Documentação | Média | Nenhum comentário documenta regras: limite VIP estritamente > 100, acréscimo calculado sobre o subtotal JÁ descontado, significado do retorno e de getUltimoTotal(). O único comentário (l.42) justifica uma má prática. |
| E18 | `processar` | 25–45 | Organização / Responsabilidades | Média | Método com várias responsabilidades: soma, desconto VIP, acréscimo, decisão de aprovação e atualização de estado. |
| E19 | `processar` | 25, 44 | Retornos / API | Média | Retorno boolean sem motivo: não diferencia recusa por regra de erro técnico. Não há getter para aprovado. |
| E20 | `Classe` | 3–4 | Confiabilidade / Concorrência | Média | Estado mutável compartilhado sem sincronização: o uso concorrente da mesma instância mistura resultados. |
| E21 | `processar` | 41–43 | Tratamento de exceções / Rastreabilidade | Média | Não há nenhum registro (log) de falhas ou recusas. |
| E22 | `calcularAcrescimo` | 19–21 | Boas práticas | Baixa | O default no fim, sem break, é válido hoje, mas um case adicionado depois dele herdaria fall-through. |
| E23 | `Classe` | 1–2 | Nomenclatura / Organização | Baixa | Classe sem package; nomes de parâmetros genéricos (vip como flag booleana, precos sem unidade). |
| E24 | `Classe` | - | Recursos externos | Baixa | Recursos externos: o código não abre arquivos, conexões ou streams, então não há vazamento de recurso. Porém o catch genérico (E01) engoliria falhas se uma integração (ex.: gateway de pagamento) fosse adicionada ao bloco try. |

### 3.1 Comentários por tema

Começando pela documentação: a classe não tem nenhum Javadoc, e algumas regras importantes só dá para descobrir lendo o código. Por exemplo, o desconto VIP só vale para subtotal *maior* que 100 (exatamente 100 não ganha desconto), e o acréscimo do crédito é calculado em cima do valor já com desconto. O único comentário do código (linha 42) explica uma má prática, que é ignorar a exceção. Também há números soltos no código (`0.08`, `0.03`, `0.90`, `100`) e as formas de pagamento são strings escritas direto nos `case`. O método `processar` faz coisa demais: soma, aplica desconto, calcula acréscimo, decide se aprova e ainda atualiza o estado.

Na parte de validação, nenhum parâmetro é conferido. Se `precos` ou `pagamento` vierem nulos, acontece um `NullPointerException`. Preço negativo e `NaN` são ignorados sem aviso, `Infinity` é aceito, carrinho vazio é aprovado com total zero e o número de parcelas aceita zero ou negativo. O pior é o atributo `aprovado`: ele só recebe `true` e nunca volta para `false`. Então, depois do primeiro pedido aprovado, o método pode devolver `true` para pedidos que deram erro. O `ultimoTotal` tem o mesmo problema.

Recursos externos o código não usa (não abre arquivo, conexão nem stream), então esse item ficou sem problema. Já o tratamento de exceções é ruim: o `catch (RuntimeException e)` está vazio e qualquer erro simplesmente some.

Sobre segurança e lógica: como o `default` do `switch` não reclama de nada e a comparação diferencia maiúsculas de minúsculas, quem mandar `"credito"` em minúsculo paga sem acréscimo. Preços negativos somem sem alerta. A condição `total >= 0` da linha 37 é sempre verdadeira, ou seja, é código morto que passa a impressão de que existe uma verificação. Além disso, usar `double` para dinheiro gera erro de arredondamento (`0.1 + 0.2` dá `0.30000000000000004`). E se duas threads usarem a mesma instância, os resultados se misturam.

### 3.2 O defeito mais grave

O problema mais sério aparece quando se juntam o `catch` vazio (E01), o atributo `aprovado` que nunca volta a `false` (E02) e a falta de validação do pagamento (E05):

```java
p.processar(new double[]{50}, "PIX", false, 1);   // true, correto
p.processar(null,             "PIX", false, 1);   // true, ERRADO: o NPE é engolido e "aprovado" continua true
p.processar(new double[]{999}, null, false, 1);   // true, ERRADO, e getUltimoTotal() ainda devolve 50.0
```

Os testes `def01` e `def02` mostram isso: falham no original e passam no revisado.

---

## 4. Grafos de fluxo de controle

Desenhei os grafos no Graphviz. Os arquivos-fonte (`.dot`) e as imagens (`.png` e `.svg`) estão na pasta `diagramas/`. Para gerar as imagens de novo:

```bash
dot -Tpng -Gdpi=150 diagramas/grafo_calcularAcrescimo.dot -o diagramas/grafo_calcularAcrescimo.png
dot -Tpng -Gdpi=150 diagramas/grafo_processar.dot -o diagramas/grafo_processar.png
```

### 4.1 Convenções que usei

| Item | Como representei |
|---|---|
| Versão | Os grafos são do código original, antes das correções, como o enunciado pede. |
| Nós | Comandos seguidos sem desvio viram um nó só (por exemplo, as linhas 38 e 39 formam o nó 11 de `processar`). Cada decisão é um nó separado (losango). |
| `break` | Coloquei como nó próprio (nós 4 e 8 de `calcularAcrescimo`), ligado ao fim do `switch`. Isso aumenta N e E na mesma quantidade, então não altera o V(G). |
| `return` | É o nó de saída de cada método. |
| `switch` | Um nó com uma aresta para cada `case` e para o `default`. Três saídas contam como duas decisões. Não existe *fall-through*, porque todo `case` termina em `break` ou é o último. |
| Laço `for` | A inicialização fica no nó de entrada, a condição é um nó de decisão, o `i++` é outro nó e existe uma aresta voltando para a condição. A saída do laço é a aresta "falso" da condição. |
| `vip && subtotal > 100` | Separei em duas decisões (nós 6 e 7), porque com o `&&` o Java nem avalia a segunda parte se `vip` for falso. É assim que McCabe recomenda contar condições compostas. |
| `try/catch` | O `try` não vira nó, só delimita o bloco. O `catch` é o nó 12. Só desenhei as arestas de exceção que realmente podem acontecer com as entradas do método. |

### 4.2 Exceções modeladas

| Aresta | De → Para | Exceção | Quando acontece |
|---|---|---|---|
| e4 | 2 → 12 | `NullPointerException` | `precos` nulo: o erro aparece ao ler `precos.length` (linha 28) |
| e15 | 9 → 12 | `NullPointerException` (ou qualquer `RuntimeException` vinda de `calcularAcrescimo`) | `pagamento` nulo: o `switch` da linha 8 falha, e o erro volta para `processar` pela chamada da linha 36 |

Algumas exceções eu analisei e decidi não colocar no grafo:

- `ArrayIndexOutOfBoundsException` em `precos[i]` não tem como acontecer, porque a condição do laço garante que `i` está dentro do vetor.
- `ArithmeticException` não acontece com `double`: divisão por zero e estouro viram `Infinity` ou `NaN`, sem exceção.
- `OutOfMemoryError` e outros `Error` não são `RuntimeException`, então o `catch` nem pegaria.
- `calcularAcrescimo` não tem `try/catch`. O NPE com pagamento nulo simplesmente sai do método e vai para quem chamou. Por isso ele aparece no grafo de `processar` (aresta e15) e é testado direto no caso `ct08`.

### 4.3 Grafo de `calcularAcrescimo` (linhas 6 a 23)

![Grafo de calcularAcrescimo](diagramas/grafo_calcularAcrescimo.png)

| Nó | Linha | Conteúdo |
|---|---|---|
| 1 | 6–7 | entrada, `acrescimo = 0` |
| 2 | 8 | `switch (pagamento)` |
| 3 | 10 | `acrescimo = 0` (PIX) |
| 4 | 11 | `break` |
| 5 | 13 | `parcelas > 1 ?` |
| 6 | 14 | `acrescimo = subtotal * 0.08` |
| 7 | 16 | `acrescimo = subtotal * 0.03` |
| 8 | 18 | `break` |
| 9 | 20 | `acrescimo = 0` (default) |
| 10 | 21 | fim do `switch` |
| 11 | 22 | `return acrescimo` (saída) |

Arestas (13): a1 (1→2), a2 (2→3, PIX), a3 (2→5, CREDITO), a4 (2→9, default), a5 (3→4), a6 (4→10), a7 (5→6, V), a8 (5→7, F), a9 (6→8), a10 (7→8), a11 (8→10), a12 (9→10), a13 (10→11).

### 4.4 Grafo de `processar` (linhas 25 a 45)

![Grafo de processar](diagramas/grafo_processar.png)

| Nó | Linha | Conteúdo |
|---|---|---|
| 1 | 25–28 | entrada, `subtotal = 0`, início do `try`, `i = 0` |
| 2 | 28 | `i < precos.length ?` |
| 3 | 29 | `precos[i] >= 0 ?` |
| 4 | 30 | `subtotal += precos[i]` |
| 5 | 28 | `i++` |
| 6 | 33 | `vip ?` |
| 7 | 33 | `subtotal > 100 ?` |
| 8 | 34 | `subtotal = subtotal * 0.90` |
| 9 | 36 | `total = subtotal + calcularAcrescimo(...)` |
| 10 | 37 | `total >= 0 ?` |
| 11 | 38–39 | `ultimoTotal = total; aprovado = true` |
| 12 | 41–42 | `catch (RuntimeException e) { }` |
| 13 | 44 | `return aprovado` (saída) |

Arestas (19): e1 (1→2), e2 (2→3, V), e3 (2→6, F, fim do laço), e4 (2→12, exceção), e5 (3→4, V), e6 (3→5, F), e7 (4→5), e8 (5→2, volta do laço), e9 (6→7, V), e10 (6→9, F), e11 (7→8, V), e12 (7→9, F), e13 (8→9), e14 (9→10, sem exceção), e15 (9→12, exceção), e16 (10→11, V), e17 (10→13, F, inviável), e18 (11→13), e19 (12→13).

### 4.5 Como o fluxo funciona

1. `processar` começa com subtotal zero e percorre o vetor de preços. Preços maiores ou iguais a zero são somados, os outros são ignorados (nós 2 a 5).
2. Depois do laço, se o cliente é VIP e o subtotal passa de 100, aplica 10% de desconto (nós 6 a 8).
3. No nó 9, chama `calcularAcrescimo` com o subtotal já descontado. Aí o controle vai para o outro grafo: o `switch` escolhe a taxa e o método devolve o acréscimo, ou lança NPE se o pagamento for nulo.
4. De volta em `processar`, se não houve exceção, testa `total >= 0` (sempre verdadeiro) e grava o resultado. Se houve exceção, vai para o `catch` vazio e não mexe em nada.
5. Retorna `aprovado`, que pode ser o valor de um pedido anterior.

---

## 5. Complexidade ciclomática

Usei a fórmula V(G) = E − N + 2P. Como cada método é um grafo só, conectado, P = 1.

| Método | N | E | P | V(G) |
|---|---|---|---|---|
| `calcularAcrescimo` | 11 | 13 | 1 | 13 − 11 + 2 = **4** |
| `processar` | 13 | 19 (17 normais e 2 de exceção) | 1 | 19 − 13 + 2 = **8** |

### 5.1 Conferindo pelas decisões (V(G) = D + 1)

- `calcularAcrescimo`: o `switch` tem 3 saídas, que contam como 2 decisões, e o `if (parcelas > 1)` conta 1. Dá D = 3, então V(G) = 4.
- `processar`: o nó 2 tem 3 saídas (verdadeiro, falso e exceção), que contam 2; os nós 3, 6, 7 e 10 contam 1 cada; o nó 9 tem 2 saídas (normal e exceção), que contam 1. Dá D = 7, então V(G) = 8.

Os dois valores batem com a fórmula.

### 5.2 Conferindo pelas regiões

Os grafos foram desenhados sem arestas se cruzando, então dá para contar as regiões.

`calcularAcrescimo` tem 4 regiões:
- R1, entre o ramo do PIX e o do crédito (a2, a5, a6, a11, a9, a7, a3);
- R2, dentro do `if` (a7, a9, a8, a10);
- R3, entre o ramo do crédito e o default (a3, a8, a10, a11, a12, a4);
- R4, a região de fora.

`processar` tem 8 regiões:
- R1, dentro do laço, no ramo do preço ignorado (e2, e6, e8);
- R2, no `if` dentro do laço (e5, e7, e6);
- R3, entre `vip` verdadeiro e falso (e9, e12, e10);
- R4, no `subtotal > 100` (e11, e13, e12);
- R5, no `total >= 0` (e16, e18, e17);
- R6, entre a chamada com e sem exceção (e14, e17, e19, e15);
- R7, entre a saída do laço e a exceção de `precos` (e3, e10, e15, e4);
- R8, a região de fora.

A fórmula de Euler para grafos planares (R = E − N + 2) dá os mesmos 4 e 8.

### 5.3 Decisões que mudam o resultado

O V(G) muda conforme algumas escolhas de modelagem, então deixo registrado o que eu fiz:

- `switch`: contei como (número de saídas − 1). Se contasse como uma decisão só, `calcularAcrescimo` daria 3, mas aí os três casos não seriam cobertos pelos caminhos.
- Arestas de exceção: sem e4 e e15, o nó do `catch` ficaria isolado e sairia do grafo junto com e19 (N = 12, E = 16), e o V(G) de `processar` cairia para 6. Mantive o valor 8, com as duas arestas, porque o enunciado pede para representar os desvios para o `catch`, e é justamente neles que estão os defeitos mais graves.
- `&&` separado: se a linha 33 fosse um nó só, `processar` daria 7. Separei para o grafo refletir o curto-circuito do Java.

---

## 6. Caminhos básicos

Para montar os caminhos usei o método da linha de base de McCabe: começo por um caminho "normal" e, a cada caminho novo, inverto uma decisão. Para garantir que os caminhos são mesmo independentes, montei uma matriz com as arestas que cada caminho percorre e calculei o posto: deu 4 para `calcularAcrescimo` e 8 para `processar`, igual ao V(G). O laço aparece com 0, 1 ou 2 voltas; a ideia não é listar todos os caminhos possíveis, que seriam infinitos por causa do laço.

### 6.1 `calcularAcrescimo` (4 caminhos)

| ID | Nós | Quando acontece | Teste |
|---|---|---|---|
| C1 | 1-2-3-4-10-11 | pagamento = "PIX" | ct01 |
| C2 | 1-2-5-6-8-10-11 | pagamento = "CREDITO" e parcelas > 1 | ct02, ct04 |
| C3 | 1-2-5-7-8-10-11 | pagamento = "CREDITO" e parcelas ≤ 1 | ct03, ct05 |
| C4 | 1-2-9-10-11 | qualquer outra forma ("BOLETO", "pix" minúsculo...) | ct06, ct07 |
| exceção | 1-2, NPE | pagamento nulo: o método é interrompido | ct08 |

### 6.2 `processar` (8 caminhos)

| ID | Nós | Decisão invertida | Quando acontece | Teste |
|---|---|---|---|---|
| CP1 (base) | 1-2-3-4-5-2-6-7-8-9-10-11-13 | nenhuma | 1 item válido, VIP, subtotal > 100, pagamento válido | ct09 |
| CP2 | 1-2-6-9-10-11-13 | laço não executa, não VIP | `precos = {}`, não VIP | ct10, def03 |
| CP3 | 1-2-3-5-2-3-4-5-2-6-7-8-9-10-11-13 | preço negativo | `precos = {-5, 150}`, VIP | ct11, def04 |
| CP4 | 1-2-3-4-5-2-6-7-9-10-11-13 | subtotal ≤ 100 | VIP com subtotal até 100 | ct12, ct17 |
| CP5 | 1-2-12-13 | exceção no laço (e4) | `precos` nulo | ct13, def01 |
| CP6 | 1-2-3-4-5-2-6-7-8-9-12-13 | exceção na chamada (e15) | `pagamento` nulo, ou falha simulada | ct14, ct19, def02 |
| CP7 | 1-2-3-4-5-2-6-7-8-9-10-13 | `total < 0` | impossível (ver abaixo) | ct15 |
| CP8 | 1-2-6-7-9-10-11-13 | laço não executa, VIP | `precos = {}`, VIP | ct16 |

O CP7 merece uma explicação, porque ele é impossível de executar. Para `total >= 0` ser falso, o total teria que ser negativo ou `NaN`, e isso não acontece:
- só preços maiores ou iguais a zero entram na soma, então o subtotal nunca é negativo;
- `NaN >= 0` é falso, então um `NaN` é descartado na linha 29;
- o acréscimo é o subtotal vezes uma taxa positiva, então também não é negativo;
- mesmo com `Infinity`, as contas continuam dando `Infinity`, que é maior que zero.

Para confirmar na prática, o teste `ct15` tenta 324 combinações de valores extremos (`MAX_VALUE`, `Infinity`, `NaN`, `-0.0`, parcelas negativas e gigantes, as três formas de pagamento, com e sem VIP). Em nenhuma delas o ramo falso foi alcançado. O caminho continua na lista porque faz parte da base, mas o fato de ele não poder ser executado é a prova de que aquela condição é código morto (problema E13).

### 6.3 Caminhos difíceis de testar e como simulei

| Situação | Por que é difícil | O que fiz ou faria |
|---|---|---|
| Uma exceção diferente de NPE em `calcularAcrescimo` (por exemplo, se no futuro ele consultasse um serviço de taxas que caísse) | Não dá para provocar só pelos parâmetros | Criei um *stub*: uma subclasse anônima que sobrescreve `calcularAcrescimo` e lança `IllegalStateException` (teste `ct19`). Com Maven, daria para fazer o mesmo com um *spy* do Mockito. |
| NPE em `precos` ou `pagamento` | Fácil, basta passar `null` | Testes `ct13` e `ct14`. |
| `total < 0` (CP7) | Impossível | Teste com valores extremos para mostrar que é impossível (`ct15`). |
| Duas threads usando a mesma instância (E20) | Depende do sistema operacional, o resultado muda a cada execução | Daria para usar `ExecutorService` com `CountDownLatch`, ou a ferramenta jcstress. Não automatizei (ver seção 9). |
| `OutOfMemoryError` | Depende do ambiente | Fora do escopo, porque não é `RuntimeException`. |

---

## 7. Casos de teste e resultados

Todos os testes estão automatizados em JUnit 4 e rodam com o script da seção 2. Antes de cada teste é criado um objeto novo (`@Before`), a não ser quando a pré-condição diz que houve chamadas antes. As saídas da execução estão nos prints da pasta `evidencias/` (execução de 27/11/2026).

### 7.1 Testes do código original (28 casos)

Tipos: N = normal, L = limite, E = erro/exceção, I = entrada inválida, D = defeito (o teste espera o comportamento certo e por isso falha no original).

| ID | Tipo | Método | Caminho | Entrada | Pré-condição | Esperado | Obtido | Situação | Evidência |
|---|---|---|---|---|---|---|---|---|---|
| ct01 | N | calcularAcrescimo | C1 | ("PIX", 100.0, 1) | - | 0.0 | 0.0 | Passou | teste `ct01`, prints 01 e 05 |
| ct02 | N | calcularAcrescimo | C2 | ("CREDITO", 100.0, 3) | - | 8.0 | 8.0 | Passou | teste `ct02`, prints 01 e 05 |
| ct03 | N | calcularAcrescimo | C3 | ("CREDITO", 100.0, 1) | - | 3.0 | 3.0 | Passou | teste `ct03`, prints 01 e 05 |
| ct04 | L | calcularAcrescimo | C2 | ("CREDITO", 100.0, 2) | - | 8.0 (menor número de parcelas que conta como parcelado) | 8.0 | Passou | teste `ct04`, prints 01 e 05 |
| ct05 | I | calcularAcrescimo | C3 | ("CREDITO", 100.0, 0) | - | 3.0 (o original aceita 0 parcelas) | 3.0 | Passou | teste `ct05`, prints 01 e 05 |
| ct06 | I | calcularAcrescimo | C4 | ("BOLETO", 100.0, 1) | - | 0.0 (cai no default) | 0.0 | Passou | teste `ct06`, prints 01 e 05 |
| ct07 | I | calcularAcrescimo | C4 | ("pix", 100.0, 1) | - | 0.0 (minúsculo cai no default) | 0.0 | Passou | teste `ct07`, prints 01 e 05 |
| ct08 | E | calcularAcrescimo | exceção | (null, 100.0, 1) | - | `NullPointerException` | NPE | Passou | teste `ct08`, prints 01 e 05 |
| ct09 | N | processar | CP1 | ({150}, "PIX", VIP, 1) | - | true, total 135.0 | true, 135.0 | Passou | teste `ct09`, prints 01 e 05 |
| ct10 | L | processar | CP2 | ({}, "PIX", não VIP, 1) | - | true, total 0.0 (como o original se comporta) | true, 0.0 | Passou | teste `ct10`, prints 01 e 05 |
| ct11 | I | processar | CP3 | ({-5, 150}, "PIX", VIP, 1) | - | true, 135.0 (o negativo é ignorado) | true, 135.0 | Passou | teste `ct11`, prints 01 e 05 |
| ct12 | N | processar | CP4 | ({80}, "PIX", VIP, 1) | - | true, 80.0 (sem desconto) | true, 80.0 | Passou | teste `ct12`, prints 01 e 05 |
| ct13 | E | processar | CP5 | (null, "PIX", não VIP, 1) | objeto novo | false, 0.0 | false, 0.0 | Passou | teste `ct13`, prints 01 e 05 |
| ct14 | E | processar | CP6 | ({150}, null, VIP, 1) | objeto novo | false, 0.0 | false, 0.0 | Passou | teste `ct14`, prints 01 e 05 |
| ct15 | L | processar | CP7 | 324 combinações extremas | objeto novo a cada combinação | ramo `total < 0` nunca alcançado | sempre true e total ≥ 0 | Passou | teste `ct15`, prints 01 e 05 |
| ct16 | L | processar | CP8 | ({}, "PIX", VIP, 1) | - | true, 0.0 | true, 0.0 | Passou | teste `ct16`, prints 01 e 05 |
| ct17 | L | processar | CP4 e CP1 | ({100.0}) e ({100.01}), VIP | - | 100.0 sem desconto e 90.009 com desconto | 100.0 e 90.009 | Passou | teste `ct17`, prints 01 e 05 |
| ct18 | N | os dois | CP1 + C2 | ({120, 80}, "CREDITO", VIP, 3) | - | 194.4 (180 + 8% de 180) | 194.4 | Passou | teste `ct18`, prints 01 e 05 |
| ct19 | E | processar | CP6 | ({150}, "PIX", VIP, 1) | stub: `calcularAcrescimo` lança `IllegalStateException` | false, 0.0 (exceção engolida) | false, 0.0 | Passou | teste `ct19`, prints 01 e 05 |
| def01 | D | processar | CP1 → CP5 | 1º ({50}, "PIX"), 2º (null, "PIX") | 1º pedido aprovado | 2º retorna false | true | Falhou (E01 + E02) | teste `def01`, prints 01, 03 e 05 |
| def02 | D | processar | CP1 → CP6 | 1º ({50}, "PIX"), 2º ({999}, null) | 1º pedido aprovado | `getUltimoTotal()` = 0.0 | 50.0 | Falhou (E03) | teste `def02`, prints 01, 03 e 05 |
| def03 | D | processar | CP2 | ({}, "PIX") | - | false | true | Falhou (E08) | teste `def03`, prints 01, 03 e 05 |
| def04 | D | processar | CP3 | ({-5, 150}, "PIX") | - | false | true | Falhou (E06) | teste `def04`, prints 01, 03 e 05 |
| def05 | D | processar | C4 | ({100}, "BOLETO") | - | false | true | Falhou (E09) | teste `def05`, prints 01, 03 e 05 |
| def06 | D | processar | C3 | ({100}, "CREDITO", 0 parcelas) | - | false | true | Falhou (E10) | teste `def06`, prints 01, 03 e 05 |
| def07 | D | processar | CP1 sem VIP, 2 voltas | ({0.1, 0.2}, "PIX") | - | total exatamente 0.30 | 0.30000000000000004 | Falhou (E12) | teste `def07`, prints 01, 03 e 05 |
| def08 | D | processar | CP1 | ({Infinity}, "PIX") | - | false | true | Falhou (E07) | teste `def08`, prints 01, 03 e 05 |
| def09 | D | processar | CP3 | ({NaN, 10}, "PIX") | - | false | true | Falhou (E07) | teste `def09`, prints 01, 03 e 05 |

Com esses testes passei pelos 4 caminhos de `calcularAcrescimo` e por 7 dos 8 caminhos de `processar`; o oitavo (CP7) é impossível. Em arestas, cobri as 13 do primeiro grafo e 18 das 19 do segundo. A única que faltou foi a e17, que é a do caminho impossível.

### 7.2 Testes da versão revisada (31 casos, todos passaram)

Os IDs `ct` e `def` repetem as entradas do original, agora com o resultado que a regra corrigida exige. Os `rev` cobrem as validações novas. Como a versão revisada tem outra estrutura, a coluna "Regra / caminho" indica o trecho exercitado em vez dos caminhos CP do grafo original.

| ID | Método | Regra / caminho | Entrada | Pré-condição | Esperado | Obtido | Situação | Evidência |
|---|---|---|---|---|---|---|---|---|
| ct01 | calcularAcrescimo | C1 | ("PIX", 100.0, 1) | - | 0.0 | 0.0 | Passou | teste `ct01`, prints 02 e 05 |
| ct02 | calcularAcrescimo | C2 | ("CREDITO", 100.0, 3) | - | 8.0 | 8.0 | Passou | teste `ct02`, prints 02 e 05 |
| ct03 | calcularAcrescimo | C3 | ("CREDITO", 100.0, 1) | - | 3.0 | 3.0 | Passou | teste `ct03`, prints 02 e 05 |
| ct04 | calcularAcrescimo | C2 (limite) | ("CREDITO", 100.0, 2) | - | 8.0 | 8.0 | Passou | teste `ct04`, prints 02 e 05 |
| ct05 | calcularAcrescimo | validação de parcelas | ("CREDITO", 100.0, 0) | - | `IllegalArgumentException` | lançada | Passou | teste `ct05`, prints 02 e 05 |
| ct06 | calcularAcrescimo | validação da forma | ("BOLETO", 100.0, 1) | - | `IllegalArgumentException` com "não suportada" | lançada | Passou | teste `ct06`, prints 02 e 05 |
| ct07 | calcularAcrescimo | normalização | (" pix ", ...) e ("credito", ...) | - | 0.0 e 3.0 | 0.0 e 3.0 | Passou | teste `ct07`, prints 02 e 05 |
| ct08 | calcularAcrescimo | validação da forma | (null, 100.0, 1) | - | `IllegalArgumentException` (não NPE) | lançada | Passou | teste `ct08`, prints 02 e 05 |
| ct09 | processar | VIP acima do limite | ({150}, "PIX", VIP, 1) | objeto novo | true, 135.00 | true, 135.00 | Passou | teste `ct09`, prints 02 e 05 |
| ct12 | processar | VIP abaixo do limite | ({80}, "PIX", VIP, 1) | objeto novo | true, 80.00 | true, 80.00 | Passou | teste `ct12`, prints 02 e 05 |
| ct13 | processar | recusa: sem itens | (null, "PIX", não VIP, 1) | objeto novo | false, "Pedido sem itens." | false, mesma mensagem | Passou | teste `ct13`, prints 02 e 05 |
| ct14 | processar | recusa: forma nula | ({150}, null, VIP, 1) | objeto novo | false, "Forma de pagamento não informada." | false, mesma mensagem | Passou | teste `ct14`, prints 02 e 05 |
| ct17 | processar | limite VIP | ({100.00}) e ({100.01}), VIP | objeto novo | 100.00 e 90.01 | 100.00 e 90.01 | Passou | teste `ct17`, prints 02 e 05 |
| ct18 | processar + acrescimoPara | VIP + crédito parcelado | ({120, 80}, "CREDITO", VIP, 3) | objeto novo | 194.40 | 194.40 | Passou | teste `ct18`, prints 02 e 05 |
| def01 | processar | reinício do estado | 1º ({50}, "PIX"), 2º (null, "PIX") | 1º pedido aprovado | 2º retorna false | false | Passou | teste `def01`, prints 02 e 05 |
| def02 | processar | reinício do estado | 1º ({50}, "PIX"), 2º ({999}, null) | 1º pedido aprovado | `getUltimoTotal()` = 0.0 | 0.0 | Passou | teste `def02`, prints 02 e 05 |
| def03 | processar | recusa: carrinho vazio | ({}, "PIX") | objeto novo | false | false | Passou | teste `def03`, prints 02 e 05 |
| def04 | processar | recusa: preço negativo | ({-5, 150}, "PIX") | objeto novo | false, motivo com "negativo" | false, idem | Passou | teste `def04`, prints 02 e 05 |
| def05 | processar | recusa: forma desconhecida | ({100}, "BOLETO") | objeto novo | false | false | Passou | teste `def05`, prints 02 e 05 |
| def06 | processar | recusa: parcelas | ({100}, "CREDITO", 0) | objeto novo | false | false | Passou | teste `def06`, prints 02 e 05 |
| def07 | processar | BigDecimal | ({0.1, 0.2}, "PIX") | objeto novo | total exatamente 0.30 | 0.30 | Passou | teste `def07`, prints 02 e 05 |
| def08 | processar | recusa: Infinity | ({Infinity}, "PIX") | objeto novo | false | false | Passou | teste `def08`, prints 02 e 05 |
| def09 | processar | recusa: NaN | ({NaN, 10}, "PIX") | objeto novo | false | false | Passou | teste `def09`, prints 02 e 05 |
| rev01 | processar | limite de parcelas | ({100}, "CREDITO", 12) | objeto novo | true, 108.00 | true, 108.00 | Passou | teste `rev01`, prints 02 e 05 |
| rev02 | processar | limite de parcelas | ({100}, "CREDITO", 13) | objeto novo | false, motivo cita "parcelas" | false, idem | Passou | teste `rev02`, prints 02 e 05 |
| rev03 | processar | PIX parcelado | ({100}, "PIX", 2) | objeto novo | false | false | Passou | teste `rev03`, prints 02 e 05 |
| rev04 | processar | total zero | ({0, 0}, "PIX") | objeto novo | false, "Pedido com valor total zero." | false, idem | Passou | teste `rev04`, prints 02 e 05 |
| rev05 | processar | item grátis | ({0, 10}, "PIX") | objeto novo | true, 10.00 | true, 10.00 | Passou | teste `rev05`, prints 02 e 05 |
| rev06 | processar + acrescimoPara | arredondamento | ({33.33}, "CREDITO", 1) | objeto novo | 34.33 (33.33 + 1.00) | 34.33 | Passou | teste `rev06`, prints 02 e 05 |
| rev07 | calcularAcrescimo | validação do subtotal | ("CREDITO", -10.0, 1) | - | `IllegalArgumentException` | lançada | Passou | teste `rev07`, prints 02 e 05 |
| rev08 | processar | recuperação após recusa | 1º (null, "PIX"), 2º ({10}, "PIX") | objeto novo | 2º aprovado, motivo nulo, 10.00 | idem | Passou | teste `rev08`, prints 02 e 05 |

### 7.3 Evidências

Rodei os testes em dois ambientes: no Linux com Java 21 e no meu notebook com Windows e Java 20. Os resultados foram exatamente os mesmos nos dois (comparei linha por linha); só mudaram a data, a hora e o tempo em milissegundos.

| Evidência | Print |
|---|---|
| Testes do original: 19 passaram, 9 falharam (os defeitos) | ![Testes original](evidencias/evidencia_01_testes_original.png) |
| Testes do revisado: 31 de 31 passaram | ![Testes revisado](evidencias/evidencia_02_testes_revisado.png) |
| Só as 9 falhas do original | ![Falhas original](evidencias/evidencia_03_falhas_original.png) |
| Compilação sem avisos (`-Xlint:all`) e hash do original | ![Compilação e checksum](evidencias/evidencia_04_compilacao_e_checksum.png) |
| Execução no meu notebook (Windows PowerShell, Java 20.0.2) | ![Execução Windows](evidencias/evidencia_05_execucao_windows.png) |

---

## 8. Correções e comparação antes/depois

### 8.1 O que corrigi

Corrigi todos os problemas críticos e altos, e também a maior parte dos médios e baixos.

| Problema | Severidade | Correção | Teste que comprova |
|---|---|---|---|
| E01, `catch` vazio | Crítica | Tirei o `catch (RuntimeException)`. Agora só trato a `IllegalArgumentException` que a própria validação lança, e quando isso acontece registro no log e guardo o motivo. Qualquer outro erro sobe normalmente. | def01, def02, ct13, ct14 |
| E02, `aprovado` que nunca volta a false | Crítica | O método `reiniciarEstado()` zera tudo no começo de cada `processar()` | def01, rev08 |
| E03, `ultimoTotal` do pedido anterior | Alta | Volta a zero sempre que o pedido é recusado | def02 |
| E04 e E05, parâmetros nulos | Alta | Validação com mensagem explicando o problema | ct08, ct13, ct14 |
| E06, preço negativo ignorado | Alta | O pedido é recusado e a mensagem diz qual item está errado | def04 |
| E07, `NaN` e `Infinity` | Alta | Verifico com `Double.isNaN` e `Double.isInfinite` | def08, def09 |
| E09, `default` silencioso | Alta | Criei o `enum FormaPagamento`, que aceita maiúsculas e minúsculas e recusa formas desconhecidas. O `switch` não tem mais `default`. | ct06, ct07, def05 |
| E12, `double` para dinheiro | Alta | `BigDecimal` com 2 casas e arredondamento `HALF_EVEN` | def07, ct17, rev06 |
| E08, E10 e E11 | Média/Baixa | Recuso carrinho vazio, total zero e parcelas fora de 1 a 12; PIX só à vista | def03, def06, rev01 a rev04 |
| E13, `total >= 0` sempre verdadeiro | Média | Removi a condição, já que a validação garante que o total é válido | ct15 |
| E14 a E18, E21 e E22 | Média/Baixa | Constantes com nome, Javadoc, métodos menores (`somarItens`, `aplicarDescontoVip`, `acrescimoPara`, `validar...`), log e `switch` com setas | revisão do código |
| E19, retorno sem motivo | Média | Novos métodos `isAprovado()` e `getMotivoRecusa()` | ct13, ct14, def04 |
| E20, concorrência | Média | `processar()` agora é `synchronized` | sem teste automatizado (seção 9) |

Alguém pode estranhar que ainda exista um `catch` em `processar`. O enunciado proíbe esconder erros com capturas vazias. O que ficou só pega `IllegalArgumentException`, que é a exceção da própria validação, e não está vazio: registra no log e guarda o motivo da recusa. Erros inesperados, como um `NullPointerException` interno, não são capturados.

Mantive as assinaturas públicas iguais (`calcularAcrescimo`, `processar` e `getUltimoTotal`), então quem já usa a classe não precisa mudar nada. O que mudou foi o comportamento com entradas inválidas.

O enunciado não pede para mudar as regras de negócio, então mantive o desconto VIP só para subtotal acima de 100 (exatamente 100 não ganha) e o acréscimo calculado sobre o valor já com desconto. As duas regras agora estão documentadas no Javadoc.

Algumas regras o enunciado não define, então eu decidi que o pedido precisa ter pelo menos um item e total maior que zero, que o crédito vai de 1 a 12 parcelas e que o PIX é só à vista.

### 8.2 Comparação entre as versões

| Critério | Original | Revisado |
|---|---|---|
| Segurança | Dá para fugir do acréscimo escrevendo "credito" em minúsculo; preço negativo some sem aviso; `Infinity` é aprovado | Toda entrada é normalizada e validada; qualquer valor inválido recusa o pedido |
| Confiabilidade | O resultado depende do pedido anterior; `0.1 + 0.2` não dá `0.3`; não é seguro com várias threads | O estado é zerado a cada pedido; `BigDecimal` com 2 casas; método `synchronized` |
| Legibilidade | Números e strings soltos no código, sem Javadoc, um método fazendo tudo | Constantes com nome, enum, Javadoc e métodos pequenos com nomes claros |
| Tratamento de erros | `catch` vazio, sem log e com retorno errado | Captura específica, log, motivo disponível e erros inesperados não são escondidos |
| Testabilidade | Os erros ficam invisíveis; existe um caminho impossível de testar | Cada recusa tem uma mensagem que dá para verificar; sem código morto |
| Resultado dos testes | 19 de 28 (9 defeitos encontrados) | 31 de 31 |

### 8.3 O que aconteceu com a complexidade

Na versão revisada contei o V(G) pelas decisões (cada parte de um `&&` ou `||` e cada operador ternário contam como uma):

| Método (revisado) | Decisões | V(G) |
|---|---|---|
| `calcularAcrescimo` | nenhuma, só chama a validação e o cálculo | 1 |
| `processar` | o `catch` da validação | 2 |
| `somarItens` | `== null`, `length == 0`, `for`, `signum == 0` | 5 |
| `aplicarDescontoVip` | `vip`, `> LIMITE` | 3 |
| `acrescimoPara` | `switch` com 2 casos e um ternário | 3 |
| `validarValorMonetario` | `isNaN`, `isInfinite`, `< 0` | 4 |
| `validarParcelas` | `PIX`, `!= 1`, `< MIN`, `> MAX` | 5 |
| `FormaPagamento.converter` | `null`, `isBlank`, `for`, `equals` | 5 |
| Total da classe | | 28 |

| | Original | Revisado |
|---|---|---|
| V(G) de `calcularAcrescimo` | 4 | 1 (a lógica foi para `acrescimoPara`, que tem V(G) = 3) |
| V(G) de `processar` | 8 | 2 |
| Maior V(G) entre os métodos | 8 | 5 |
| Soma da classe | 12 | 28 |

A complexidade total subiu de 12 para 28. Isso faz sentido, porque a versão nova faz várias validações que o original simplesmente não fazia, e cada validação é um caminho a mais. Por outro lado, ela ficou espalhada: nenhum método passa de 5, e o `processar`, que era o mais complicado, caiu de 8 para 2. É o caso que o item 3.5 do enunciado comenta, de melhorar o código sem diminuir o V(G).

---

## 9. Limitações

1. Concorrência: deixei o `processar()` como `synchronized`, mas não criei um teste com várias threads, porque esse tipo de teste não dá sempre o mesmo resultado. Daria para fazer com jcstress ou com `ExecutorService` e `CountDownLatch`.
2. Cobertura: conferi a cobertura de caminhos e arestas na mão, pela matriz da seção 7, ligando cada teste a um caminho. Não usei JaCoCo para não depender de Maven ou Gradle. Com Maven, bastaria adicionar o plugin `jacoco-maven-plugin`.
3. O CP7 não tem como ser executado; mostrei isso pela análise do código e pelo teste `ct15`.
4. Regras novas: o limite de 12 parcelas, o PIX só à vista e a recusa de pedido com total zero foram decisões minhas, porque o enunciado não define essas regras.
5. Exceções inesperadas no revisado: não fiz um teste que force uma `RuntimeException` inesperada dentro do `processar` revisado, porque os métodos auxiliares são privados e não dá para substituí-los sem mudar o projeto. Pela leitura do código, o único `catch` que existe é o de `IllegalArgumentException`.
6. Usei o JUnit 4.13.2 em vez do 5 porque ele roda com só dois JARs, sem internet.

---

## 10. Conclusão e referências

O código é pequeno (V(G) de 4 e 8) e à primeira vista parece correto. Os dois problemas críticos só aparecem quando se acompanha o fluxo de controle de um método para o outro. O `catch` vazio, junto com o atributo `aprovado` que nunca volta a `false`, faz um pedido com erro ser informado como aprovado. Testando uma chamada isolada isso passa despercebido, porque o erro depende do pedido anterior.

Montar o grafo também mostrou que a condição `total >= 0` cria um caminho impossível de executar, o que indica código morto. Nos testes, usei as mesmas entradas nas duas versões: os nove casos `def01` a `def09` falham no original e passam no revisado.

### Referências

- McCABE, T. J. A Complexity Measure. *IEEE Transactions on Software Engineering*, v. SE-2, n. 4, p. 308–320, 1976.
- WATSON, A. H.; McCABE, T. J. *Structured Testing: A Testing Methodology Using the Cyclomatic Complexity Metric*. NIST Special Publication 500-235, 1996.
- PRESSMAN, R. S.; MAXIM, B. R. *Engenharia de Software: uma abordagem profissional*. 9. ed. Porto Alegre: AMGH, 2021.
- BLOCH, J. *Effective Java*. 3. ed. Addison-Wesley, 2018 (itens 60 e 77).
- Documentação do JUnit 4 (junit.org/junit4), do Graphviz (graphviz.org) e da API do Java SE 17 (classe `BigDecimal`).
