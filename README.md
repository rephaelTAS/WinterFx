# WinterFX

[![Maven Central](https://img.shields.io/maven-central/v/io.github.rephaeltas/winterfx.svg)](https://search.maven.org/artifact/io.github.rephaeltas/winterfx)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Java Version](https://img.shields.io/badge/Java-25-%3E.svg)](https://www.oracle.com/java/technologies/downloads/)

Framework Java para aplicações desktop JavaFX com injeção de dependências, gerenciamento de views FXML, roteamento interno, eventos, cache, imagens, notificações e interceptação declarativa por anotações.

**Versão:** 26.12.17  
**Java:** 25  
**JavaFX:** 25.0.2  
**Build:** Maven  
**Licença:** MIT

---

## 📦 Instalação

### Maven Central
```xml
<dependency>
    <groupId>io.github.rephaeltas</groupId>
    <artifactId>winterfx</artifactId>
    <version>26.12.17</version>
</dependency>
```

### GitHub Packages
Adicione o repositório GitHub Packages:

```xml
<repositories>
    <repository>
        <id>github</id>
        <name>GitHub Packages</name>
        <url>https://maven.pkg.github.com/rephaelTAS/WinterFx</url>
    </repository>
</repositories>

<dependencies>
    <dependency>
        <groupId>io.github.rephaeltas</groupId>
        <artifactId>winterfx</artifactId>
        <version>26.12.17</version>
    </dependency>
</dependencies>
```

Configure o `~/.m2/settings.xml`:
```xml
<settings>
    <servers>
        <server>
            <id>github</id>
            <username>rephaelTAS</username>
            <password>SEU_TOKEN_AQUI</password>
        </server>
    </servers>
</settings>
```

---

## 🚀 Releases

### v26.12.17 - 2026-12-17
- ✅ Atualização de versão
- ✅ Correções de build
- ✅ Chave GPG criada

### v26.12.09 - 2026-12-09
- Versão inicial do framework
- Funcionalidades core implementadas

---

## 🔧 Uso Básico

```java
public class MainApp extends Application {
    @Override
    public void start(Stage primaryStage) {
        WinterApplication.getInstance()
                .withScanPackages("com.seuapp")
                .withMainView("main")
                .autoStart(primaryStage);
    }

    public static void main(String[] args) {
        WinterApplication.run(MainApp.class);
    }
}
```

---

## 📖 Documentação

- **README.md** - Guia rápido de uso
- **RELEASES.md** - Histórico de releases
- **DEPLOY.md** - Guia de deploy
- **ANALISE_PROJETO.md** - Análise completa do projeto

---

## 📚 Links Úteis

- **GitHub:** https://github.com/rephaelTAS/WinterFx
- **GitHub Packages:** https://maven.pkg.github.com/rephaelTAS/WinterFx
- **Maven Central:** https://search.maven.org/artifact/io.github.rephaeltas/winterfx
- **Issues:** https://github.com/rephaelTAS/WinterFx/issues

---

## License

MIT License - veja o arquivo `LICENSE` para mais detalhes.
