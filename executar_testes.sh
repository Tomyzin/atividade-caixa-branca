#!/usr/bin/env bash
# Compila original/ e revisado/ separadamente (as duas classes têm o mesmo nome)
# e executa as suítes JUnit 4. A saída aparece no terminal e também é gravada em build/ (pasta temporária).
set -euo pipefail
cd "$(dirname "$0")"

CP_LIB="lib/junit-4.13.2.jar:lib/hamcrest-core-1.3.jar"
rm -rf build && mkdir -p build/original build/revisado

echo ">> Compilando versão ORIGINAL + testes"
javac -encoding UTF-8 -d build/original -cp "$CP_LIB" \
  original/ProcessadorPedidos.java testes/original/ProcessadorPedidosOriginalTest.java testes/ExecutorTestes.java

echo ">> Compilando versão REVISADA + testes"
javac -encoding UTF-8 -Xlint:all -d build/revisado -cp "$CP_LIB" \
  revisado/*.java testes/revisado/ProcessadorPedidosRevisadoTest.java testes/ExecutorTestes.java

echo ">> Executando testes"
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 '-Djava.util.logging.SimpleFormatter.format=[LOG %4$s] %5$s%n' -cp "build/original:$CP_LIB" ExecutorTestes ORIGINAL ProcessadorPedidosOriginalTest \
  2>&1 | tee build/saida_testes_original.txt
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 '-Djava.util.logging.SimpleFormatter.format=[LOG %4$s] %5$s%n' -cp "build/revisado:$CP_LIB" ExecutorTestes REVISADO ProcessadorPedidosRevisadoTest \
  2>&1 | tee build/saida_testes_revisado.txt

echo
echo ">> Demonstração: o mesmo programa rodando nas duas versões"
mkdir -p build/demo_original build/demo_revisado
javac -encoding UTF-8 -d build/demo_original original/ProcessadorPedidos.java testes/Demonstracao.java
javac -encoding UTF-8 -d build/demo_revisado revisado/*.java testes/Demonstracao.java
echo "--- ORIGINAL"
java -Dstdout.encoding=UTF-8 -cp build/demo_original Demonstracao
echo "--- REVISADO"
java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 '-Djava.util.logging.SimpleFormatter.format=[LOG %4$s] %5$s%n' -cp build/demo_revisado Demonstracao 2>&1
