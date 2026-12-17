#!/bin/bash
# Script final de deploy para WinterFX 26.12.17
# ================================================

echo "=========================================="
echo "Deploy Final WinterFX v26.12.17"
echo "=========================================="

# Verificar se está na raiz do projeto
if [ ! -f "pom.xml" ]; then
    echo "ERRO: Execute este script na raiz do projeto WinterFx"
    exit 1
fi

# Verificar artefatos
if [ ! -f "target/winterfx-26.12.17.jar" ]; then
    echo "ERRO: Execute 'mvn clean package' primeiro."
    exit 1
fi

echo ""
echo "Verificando chave GPG..."
gpg --list-keys rephaeltavares@gmail.com > /dev/null 2>&1
if [ $? -ne 0 ]; then
    echo "⚠️ Chave GPG não encontrada"
fi

echo ""
echo "1. Publicando no GitHub Packages..."
mvn deploy -DskipTests
if [ $? -ne 0 ]; then
    echo "ERRO no deploy para GitHub Packages"
    exit 1
fi
echo "✅ GitHub Packages atualizado!"

echo ""
echo "2. Publicando no Maven Central (com assinatura GPG)..."
mvn -P release deploy
if [ $? -ne 0 ]; then
    echo "ERRO no deploy para Maven Central"
    exit 1
fi
echo "✅ Maven Central atualizado!"

echo ""
echo "=========================================="
echo "Deploy concluído com sucesso!"
echo "Tag Git: v26.12.17"
echo "=========================================="
