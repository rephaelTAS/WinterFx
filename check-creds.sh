#!/bin/bash
echo "=========================================="
echo "Diagnóstico de Credenciais - WinterFX"
echo "=========================================="
echo ""
echo "1. Verificando chave GPG..."
gpg --list-keys rephaeltavares@gmail.com 2>/dev/null || echo "   ⚠️ Chave GPG não encontrada"

echo ""
echo "2. Verificando settings.xml..."
if [ -f ~/.m2/settings.xml ]; then
    echo "   ✅ settings.xml encontrado"
    echo "   Servidores configurados:"
    grep -A1 "<id>" ~/.m2/settings.xml | grep -v "^--$"
else
    echo "   ⚠️ settings.xml não encontrado"
fi

echo ""
echo "3. Verificando artefatos..."
ls -la target/*.jar 2>/dev/null | awk '{print "   " $9 " - " $5 " bytes"}' || echo "   ⚠️ Artefatos não encontrados"

echo ""
echo "=========================================="
echo "Próximos passos:"
echo "1. Recriar token do GitHub com permissão write:packages"
echo "2. Atualizar username do Maven Central com ID da sua conta"
echo "3. Executar: mvn deploy -DskipTests"
echo "=========================================="
