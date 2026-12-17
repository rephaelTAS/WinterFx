#!/bin/bash
# Script de deploy para WinterFX 26.12.17
# Execute na sua máquina com acesso à internet

echo "=========================================="
echo "Deploy WinterFX v26.12.17"
echo "=========================================="

# Verificar se está na raiz do projeto
if [ ! -f "pom.xml" ]; then
    echo "ERRO: Execute este script na raiz do projeto WinterFx"
    exit 1
fi

# Verificar se os artefatos existem
if [ ! -f "target/winterfx-26.12.17.jar" ]; then
    echo "ERRO: Artefatos não encontrados. Execute 'mvn clean package' primeiro."
    exit 1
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
echo "2. Para publicar no Maven Central, execute:"
echo "   mvn -P release clean deploy"
echo ""
echo "   (Certifique-se de ter a chave GPG configurada e token do Central)"

echo ""
echo "=========================================="
echo "Deploy concluído!"
echo "Tag Git: v26.12.17"
echo "=========================================="
