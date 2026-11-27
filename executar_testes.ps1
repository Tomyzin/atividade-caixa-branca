# Versão Windows (PowerShell) do executar_testes.sh
# Uso: powershell -ExecutionPolicy Bypass -File .\executar_testes.ps1
# Compila original/ e revisado/ separadamente (as classes têm o mesmo nome) e executa as suítes JUnit 4.

# "Continue" (e não "Stop"): no Windows PowerShell 5.1, qualquer linha que o Java escreve em stderr
# (ex.: os logs WARNING da versão revisada) viraria erro fatal com "Stop" e interromperia o script.
$ErrorActionPreference = "Continue"
Set-Location $PSScriptRoot
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$CP_LIB = "lib/junit-4.13.2.jar;lib/hamcrest-core-1.3.jar"
$JVM_OPTS = @("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8",
              "-Djava.util.logging.SimpleFormatter.format=[LOG %4`$s] %5`$s%n")

if (Test-Path build) { Remove-Item -Recurse -Force build }
New-Item -ItemType Directory -Force build/original, build/revisado | Out-Null

Write-Host ">> Compilando versão ORIGINAL + testes"
javac -encoding UTF-8 -d build/original -cp $CP_LIB original/ProcessadorPedidos.java testes/original/ProcessadorPedidosOriginalTest.java testes/ExecutorTestes.java
if ($LASTEXITCODE -ne 0) { Write-Host "Falha ao compilar a versão ORIGINAL." -ForegroundColor Red; exit 1 }

Write-Host ">> Compilando versão REVISADA + testes"
javac -encoding UTF-8 -Xlint:all -d build/revisado -cp $CP_LIB revisado/FormaPagamento.java revisado/ProcessadorPedidos.java testes/revisado/ProcessadorPedidosRevisadoTest.java testes/ExecutorTestes.java
if ($LASTEXITCODE -ne 0) { Write-Host "Falha ao compilar a versão REVISADA." -ForegroundColor Red; exit 1 }

Write-Host ">> Executando testes"
# ForEach-Object { "$_" } converte as linhas de stderr em texto comum (sem o bloco vermelho de erro do PowerShell)
& java @JVM_OPTS -cp "build/original;$CP_LIB" ExecutorTestes ORIGINAL ProcessadorPedidosOriginalTest 2>&1 |
    ForEach-Object { "$_" } | Tee-Object -FilePath build/saida_testes_original.txt
& java @JVM_OPTS -cp "build/revisado;$CP_LIB" ExecutorTestes REVISADO ProcessadorPedidosRevisadoTest 2>&1 |
    ForEach-Object { "$_" } | Tee-Object -FilePath build/saida_testes_revisado.txt

Write-Host ""
Write-Host ">> Demonstração: o mesmo programa rodando nas duas versões"
New-Item -ItemType Directory -Force build/demo_original, build/demo_revisado | Out-Null
javac -encoding UTF-8 -d build/demo_original original/ProcessadorPedidos.java testes/Demonstracao.java
javac -encoding UTF-8 -d build/demo_revisado revisado/FormaPagamento.java revisado/ProcessadorPedidos.java testes/Demonstracao.java
Write-Host "--- ORIGINAL"
& java @JVM_OPTS -cp build/demo_original Demonstracao 2>&1 | ForEach-Object { "$_" }
Write-Host "--- REVISADO"
& java @JVM_OPTS -cp build/demo_revisado Demonstracao 2>&1 | ForEach-Object { "$_" }
