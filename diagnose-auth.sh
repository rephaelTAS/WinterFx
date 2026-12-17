#!/bin/bash
echo "=========================================="
echo "Diagnóstico de Autenticação GitHub"
echo "=========================================="

# Verificar token atual
echo ""
echo "1. Verificando se token está no settings.xml..."
if grep -q "github_pat" ~/.m2/settings.xml; then
    echo "   ✅ Token encontrado no settings.xml"
else
    echo "   ❌ Token não encontrado"
fi

# Verificar se o usuário está correto
echo ""
echo "2. Verificando username..."
if grep -q "<username>rephaelTAS</username>" ~/.m2/settings.xml; then
    echo "   ✅ Username: rephaelTAS"
else
    echo "   ⚠️ Username não está como 'rephaelTAS'"
fi

# Verificar profile GitHub
echo ""
echo "3. Verificando profile GitHub..."
if grep -q "<id>github</id>" ~/.m2/settings.xml; then
    echo "   ✅ Profile GitHub configurado"
else
    echo "   ❌ Profile GitHub não configurado"
fi

echo ""
echo "=========================================="
echo "Possíveis causas do 401 Unauthorized:"
echo "=========================================="
echo "1. Token expirado ou revogado"
echo "2. Token sem escopo 'write:packages'"
echo "3. Username diferente do login GitHub"
echo "4. Usar password em vez de username:token"
echo ""
echo "SOLUÇÃO: Verifique o token em GitHub → Settings → Developer settings →"
echo "         Personal access tokens → Tokens (classic)"
echo "         Certifique-se que tem: write:packages, read:packages"
echo "=========================================="
