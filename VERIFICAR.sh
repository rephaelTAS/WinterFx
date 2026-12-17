#!/bin/bash
# Script de verificação para correções WinterFx
# Executar: ./VERIFICAR.sh

set -e

echo "=========================================="
echo "VERIFICAÇÃO DO WINTERFX"
echo "=========================================="

# Verificar se está no diretório correto
if [ ! -f "pom.xml" ]; then
    echo "ERRO: Execute este script a partir da pasta do projeto WinterFx"
    exit 1
fi

echo ""
echo "[1/4] Limpando e compilando..."
mvn clean compile -q

echo "[2/4] Executando testes de InjectView..."
mvn test -Dtest=InjectViewTest -q 2>&1 || echo "Aviso: Alguns testes falharam"

echo "[3/4] Executando testes do ViewCompositionInjector..."
mvn test -Dtest=ViewCompositionInjectorTest -q 2>&1 || echo "Aviso: Alguns testes falharam"

echo "[4/4] Verificando estrutura de arquivos..."
echo ""
echo "Novos arquivos de cache central:"
ls -la src/main/java/com/ossobo/winterfx/cache/central/ 2>/dev/null || echo "  (sem novos arquivos)"

echo ""
echo "Novos arquivos de teste:"
ls -la src/test/java/com/ossobo/winterfx/view/injection/ 2>/dev/null || echo "  (sem novos arquivos)"

echo ""
echo "=========================================="
echo "VERIFICAÇÃO CONCLUÍDA"
echo "=========================================="
echo ""
echo "Documentação disponível:"
echo "  - CACHE_CENTRALIZADO.md"
echo "  - CORRECOES_INJECTVIEW.md"
echo "  - ANALISE_PROJETO.md"
echo "  - VERIFICACAO.md"