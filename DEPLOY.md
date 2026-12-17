# Guia de Deploy - WinterFX

## 📋 Passo a Passo

### 1. Preparar Credenciais

#### GitHub Packages
Crie um Personal Access Token com escopos:
- `write:packages`
- `read:packages`

Configure em `~/.m2/settings.xml`:
```xml
<server>
    <id>github</id>
    <username>rephaelTAS</username>
    <password>YOUR_TOKEN</password>
</server>
```

#### Maven Central
1. Crie conta no [Central Publishing Portal](https://central.sonatype.com/)
2. Gere um User Token
3. Configure em `~/.m2/settings.xml`:
```xml
<server>
    <id>central</id>
    <username>SEU_ID</username>
    <password>SEU_TOKEN</password>
</server>
```

### 2. Gerar Chave GPG (se necessário)
```bash
gpg --full-generate-key
# RSA, 4096 bits, sem expiração
# Nome: seu_nome
# Email: seu_email
```

### 3. Executar o Deploy

#### GitHub Packages
```bash
mvn deploy -DskipTests
```

#### Maven Central (com assinatura)
```bash
mvn -P release deploy
```

---

## 🔧 Solução de Problemas

### Erro 401 Unauthorized
1. Verifique o token no GitHub
2. Certifique-se de ter `write:packages`
3. Tente usar `~/.netrc`:
```bash
echo "machine maven.pkg.github.com
login rephaelTAS
password YOUR_TOKEN" > ~/.netrc
chmod 600 ~/.netrc
```

### Erro GPG
1. Verifique a chave: `gpg --list-keys`
2. Adicione ao settings.xml:
```xml
<properties>
    <gpg.keyname>C21B7904DF03B2098A04409A64D234E3C41A25A1</gpg.keyname>
</properties>
```

---

## 📊 Verificar Deploy

### GitHub Packages
https://maven.pkg.github.com/rephaelTAS/WinterFx

### Maven Central
https://search.maven.org/artifact/io.github.rephaeltas/winterfx
