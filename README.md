# WinterFX

Framework Java para aplicações desktop JavaFX com injeção de dependências,
gerenciamento de views FXML, roteamento interno, eventos, cache, imagens,
notificações e interceptação declarativa por anotações.

O WinterFX não usa HTTP ou JSON internamente. Os objetos Java são transportados
diretamente na memória da aplicação.

**Versão do projeto:** `26.12.09`  
**Java:** 25  
**JavaFX:** 25.0.2  
**Build:** Maven  
**Licença:** MIT

## Recursos

- Escaneamento automático de classes com ClassGraph.
- Contêiner de injeção de dependências.
- Scopes `SINGLETON`, `PROTOTYPE` e `THREAD`.
- Ciclo de vida com `@PostConstruct` e `@PreDestroy`.
- Registro e cache de views FXML.
- Roteamento interno por canais `GET`, `PUT`, `DELETE`, `EXEC` e `UI`.
- Transporte tipado de dados com `Params` e `ResponseData`.
- Eventos por `EventBus` e `@EventListener`.
- Execução assíncrona com `@Async`.
- Janelas flutuantes e modais.
- Notificações, imagens e recursos registrados por anotações.
- Pipeline de interceptação para serviços e controllers.
- Empacotamento como módulo Java (`JPMS`).

## Instalação

Adicione o repositório GitHub Packages e a dependência ao `pom.xml`:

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
        <version>26.12.09</version>
    </dependency>
</dependencies>
```

A aplicação consumidora também deve fornecer as dependências JavaFX necessárias
combinando com os módulos da sua plataforma.

## Inicialização

### Inicialização automática pelo pacote da aplicação

```java
import com.ossobo.winterfx.bootstrap.WinterApplication;
import javafx.application.Application;
import javafx.stage.Stage;

public class MainApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        WinterApplication.getInstance().autoStart(primaryStage);
    }

    public static void main(String[] args) {
        WinterApplication.run(MainApp.class);
    }
}
```

`WinterApplication.run(...)` obtém o pacote da classe, configura o escaneamento
e chama `Application.launch(...)`. Por padrão, a view inicial é a view cujo ID
é `main`.

### Inicialização com configuração explícita

```java
public class MainApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        WinterApplication app = WinterApplication.getInstance()
                .withScanPackages("com.exemplo.app")
                .withMainView("login")
                .withDiagnostics(true);

        app.autoStart(primaryStage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
```

Também é possível inicializar com um callback de progresso:

```java
WinterApplication app = WinterApplication.getInstance()
        .withScanPackages("com.exemplo.app")
        .withMainView("login");

app.initializeWithProgress(progress -> {
    if (progress >= 0 && progress < 1) {
        // Atualizar uma tela de carregamento.
    } else if (progress == 1) {
        app.autoStart(primaryStage);
    }
});
```

## Views FXML

Uma controller pode ser registrada com `@Controller` e `@RegisterView`:

```java
import com.ossobo.winterfx.anotations.Controller;
import com.ossobo.winterfx.view.anotations.RegisterView;
import com.ossobo.winterfx.view.controller.WinterFXController;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Label;

@Controller(proxy = false)
@RegisterView(
        id = "login",
        fxml = "/com/exemplo/app/login.fxml",
        title = "Login",
        width = 420,
        height = 320,
        centered = true
)
public class LoginController implements WinterFXController {

    @FXML
    private Label statusLabel;

    public void entrar(ActionEvent event) {
        statusLabel.setText("Login iniciado");
    }
}
```

O FXML não precisa declarar `fx:controller` nem `onAction`. O
`RebindButtonsService` procura o botão cujo `fx:id` tenha o mesmo nome do método
que aceita `ActionEvent`.

```xml
<VBox xmlns="http://javafx.com/javafx"
      xmlns:fx="http://javafx.com/fxml">

    <Label fx:id="statusLabel"/>
    <Button fx:id="entrar" text="Entrar"/>
</VBox>
```

Os campos declarados com `fx:id` são injetados pelo FXMLLoader. Implementar
`WinterFXController` é recomendado para controllers que usam o pipeline de
anotações; sem essa interface, os métodos continuam podendo ser vinculados
diretamente ao botão.

## Injeção de dependências

```java
import com.ossobo.winterfx.anotations.Inject;
import com.ossobo.winterfx.anotations.Service;

@Service
public class UsuarioService {

    public boolean autenticar(String usuario, String senha) {
        return !usuario.isBlank() && !senha.isBlank();
    }
}
```

```java
@Controller(proxy = false)
@RegisterView(id = "login", fxml = "/com/exemplo/app/login.fxml")
public class LoginController implements WinterFXController {

    @Inject
    private UsuarioService usuarioService;
}
```

Estereótipos disponíveis:

| Anotação | Uso |
|---|---|
| `@Component` | Componente gerenciado |
| `@Service` | Serviço de negócio |
| `@Repository` | Componente de persistência |
| `@Controller` | Controller JavaFX |
| `@Configuration` | Classe de configuração |
| `@Scope` | Define `SINGLETON`, `PROTOTYPE` ou `THREAD` |
| `@PostConstruct` | Executado depois da construção e das injeções |
| `@PreDestroy` | Executado durante o descarte do bean ou view |

Exemplo de escopo:

```java
@Service
@Scope(com.ossobo.winterfx.scanner.enums.ScopeType.PROTOTYPE)
public class ServicoTemporario {
}
```

## Roteamento interno

O WinterFX possui cinco canais independentes:

| Canal | Anotação | Fachada | Uso |
|---|---|---|---|
| GET | `@GetMapping` | `Rotas.get(...)` | Consultas e transporte de dados para views |
| PUT | `@PutMapping` | `Rotas.put(...)` | Escrita ou atualização |
| DELETE | `@DeleteMapping` | `Rotas.delete(...)` | Remoção |
| EXEC | `@ExecMapping` | `Rotas.exec(...)` | Comando ou processo |
| UI | `@UiMapping` | `Rotas.ui(...)` | Transporte de componentes JavaFX |

### Controller

```java
import com.ossobo.winterfx.anotations.Controller;
import com.ossobo.winterfx.anotations.GetMapping;
import com.ossobo.winterfx.anotations.Inject;
import com.ossobo.winterfx.anotations.Payload;
import com.ossobo.winterfx.anotations.PutMapping;
import com.ossobo.winterfx.anotations.RequestMapping;
import com.ossobo.winterfx.anotations.RouteVar;
import com.ossobo.winterfx.router.model.ResponseData;
import com.ossobo.winterfx.view.anotations.RegisterView;

@Controller(proxy = false)
@RequestMapping("usuarios")
@RegisterView(id = "usuarios", fxml = "/com/exemplo/app/usuarios.fxml")
public class UsuarioController {

    @Inject
    private UsuarioService usuarioService;

    @GetMapping("buscar")
    public ResponseData buscar(@RouteVar("id") Long id) {
        Usuario usuario = usuarioService.buscarPorId(id);

        return ResponseData.success()
                .withData("usuario", usuario);
    }

    @PutMapping("salvar")
    public ResponseData salvar(@Payload("usuario") Usuario usuario) {
        Usuario salvo = usuarioService.salvar(usuario);

        return ResponseData.success()
                .withData("usuario", salvo)
                .withMessage("Usuário salvo");
    }
}
```

### Envio de parâmetros

```java
import com.ossobo.winterfx.router.Rotas;
import com.ossobo.winterfx.router.model.Params;
import com.ossobo.winterfx.router.model.ResponseData;

ResponseData resposta = Rotas.get(
        "usuarios/buscar",
        Params.withLong("id", 10L)
);

ResponseData salvo = Rotas.put(
        "usuarios/salvar",
        Params.with("usuario", usuario)
);
```

Os métodos de `Params` permitem construir valores com nomes explícitos:

```java
Params params = Params.empty()
        .andString("termo", "winter")
        .andInt("pagina", 1)
        .andLong("categoriaId", 7L)
        .andBool("ativo", true);
```

Um handler pode receber todos os parâmetros com `@AllParams`:

```java
@GetMapping("pesquisar")
public ResponseData pesquisar(@AllParams Params params) {
    String termo = params.getString("termo");
    int pagina = params.getInt("pagina", 1);
    return ResponseData.success();
}
```

### Leitura da resposta

```java
if (resposta.isSuccess()) {
    Usuario usuario = resposta.getData("usuario", Usuario.class);
    String mensagem = resposta.getMessage();
} else {
    String erro = resposta.getFirstError();
}
```

Métodos tipados também estão disponíveis, como `getDataString`,
`getDataInt`, `getDataLong`, `getDataBool`, `getDataDouble`,
`getDataList`, `requireData` e `requireDataList`.

## Componentes JavaFX nas rotas

Use `@UiMapping` e `@UI` para transportar componentes JavaFX pelo canal UI:

```java
@UiMapping("atualizar")
public ResponseData atualizar(@UI("tabela") TableView<Usuario> tabela) {
    tabela.refresh();
    return ResponseData.success();
}
```

O despacho deve acontecer na JavaFX Application Thread:

```java
Rotas.ui(
        "tabela-usuarios/atualizar",
        Params.with("tabela", tabela)
);
```

## Eventos

Publique eventos pelo `EventBus`, injetando-o na classe gerenciada:

```java
@Service
public class PedidoService {

    @Inject
    private EventBus eventBus;

    public void finalizar(Pedido pedido) {
        eventBus.publish(new PedidoFinalizadoEvent(pedido));
    }
}
```

Escute eventos com `@EventListener`:

```java
@Service
public class NotificacaoService {

    @EventListener
    @Async
    public void quandoPedidoFinalizar(PedidoFinalizadoEvent event) {
        // Processamento em background.
    }
}
```

Listeners de controllers podem atualizar a interface na JavaFX Application
Thread.

## Recursos visuais

### Imagens

```java
import com.ossobo.winterfx.imagemanager.anotations.InjectImage;
import javafx.scene.image.ImageView;

@InjectImage("logo")
private ImageView logo;
```

### Troca de view em um container

```java
@SwapFxml(container = "areaConteudo", viewId = "detalhes")
public void abrirDetalhes(ActionEvent event) {
}
```

### Nova cena

```java
@NewScene(
        view = "dashboard",
        closeCurrent = true,
        width = 1200,
        height = 800
)
public void abrirDashboard(ActionEvent event) {
}
```

### Janela flutuante

```java
import com.ossobo.winterfx.view.floatingwindow.anotations.FloatingWindow;

@FloatingWindow(
        viewId = "detalhes",
        singleton = true,
        modality = com.ossobo.winterfx.resources.enums.Modality.WINDOW_MODAL
)
private Object janelaDetalhes;
```

## Pipeline de métodos

Os métodos podem usar anotações de antes e depois da execução.

Anotações disponíveis:

- `@OnSuccess`
- `@OnError`
- `@OnException`
- `@OnInfo`
- `@OnWarning`
- `@OnCritical`
- `@OnConfirmation`
- `@NewScene`
- `@SwapFxml`
- `@SwapImage`

Exemplo:

```java
@OnConfirmation(titulo = "Excluir usuário",
        descricao = "Deseja excluir este usuário?")
@OnSuccess(titulo = "Concluído",
        descricao = "Usuário removido")
@OnError(titulo = "Erro",
        descricao = "Não foi possível remover o usuário")
public void excluir(ActionEvent event) {
    usuarioService.excluir();
}
```

## Arquitetura

```text
WinterApplication
        |
        +-- ScannerEngine / ClassGraph
        |       +-- BeanRegistry
        |       +-- ResourceRegistry
        |
        +-- DiContainer
        |       +-- Instantiation
        |       +-- Injection
        |       +-- Scopes
        |       +-- Lifecycle
        |
        +-- StageManager
        |       +-- FXML loading
        |       +-- View cache
        |       +-- Button binding
        |
        +-- ApiDispatcher
        |       +-- GET / PUT / DELETE / EXEC / UI
        |
        +-- EventBus
        +-- Pipeline / ByteBuddy
        +-- NotificationManager
        +-- ImageManager
        +-- FloatingWindowManager
```

## Dependências principais

| Biblioteca | Versão no POM |
|---|---:|
| JavaFX Controls/FXML/Graphics/Base | 25.0.2 |
| JavaFX Media/Web/Swing | 25.0.2 |
| ClassGraph | 4.8.168 |
| Byte Buddy | 1.14.12 |
| ControlsFX | 11.2.0 |
| ValidatorFX | 0.4.0 |
| Ikonli | 12.3.1 |
| BootstrapFX | 0.4.0 |
| TilesFX | 21.0.9 |
| JUnit Jupiter | 5.10.2 |
| Mockito | 5.11.0 |
| TestFX | 4.0.18 |

As bibliotecas JavaFX e de UI opcionais são configuradas como `provided` ou
`optional` no POM.

## Compilação

```bash
mvn clean test
```

O projeto já compila com Java 25 e Maven. Atualmente não existem testes
incluídos na pasta `src/test`.

## Publicação

O projeto está configurado para publicar artefatos no GitHub Packages e no
Maven Central.

### GitHub Packages

```text
https://maven.pkg.github.com/rephaelTAS/WinterFx
```

Configure em `~/.m2/settings.xml` um servidor Maven com ID `github`:

```xml
<settings>
    <servers>
        <server>
            <id>github</id>
            <username>SEU_USUARIO_GITHUB</username>
            <password>SEU_PERSONAL_ACCESS_TOKEN</password>
        </server>
    </servers>
</settings>
```

O token precisa da permissão `write:packages` e do acesso `read:packages`
quando necessário. Para publicar sem assinatura GPG:

```bash
mvn clean deploy
```

### Maven Central

A publicação usa o perfil `release` e o
`central-publishing-maven-plugin`.

Antes da primeira publicação:

1. Crie uma conta no Central Publishing Portal.
2. Use o namespace `io.github.rephaeltas`, associado à conta GitHub
   `rephaelTAS`.
3. Gere um User Token no portal.
4. Configure o servidor `central` em `~/.m2/settings.xml`, sem salvar o token
   no repositório.
5. Gere ou importe uma chave GPG e publique a chave pública em um servidor de
   chaves.

Exemplo privado de `~/.m2/settings.xml`:

```xml
<settings>
    <servers>
        <server>
            <id>central</id>
            <username>SEU_TOKEN_USERNAME</username>
            <password>SEU_TOKEN_PASSWORD</password>
        </server>
    </servers>
</settings>
```

Com as credenciais configuradas:

```bash
mvn -P release clean deploy
```

O deploy gera o JAR principal, JAR de fontes, Javadoc e assinaturas GPG.
Por padrão, o deployment fica aguardando validação/publicação no Central
Publisher Portal.

O `groupId` Maven é `io.github.rephaeltas`. Os nomes de pacote Java existentes
continuam sendo `com.ossobo.winterfx`; alterar o `groupId` não renomeia as APIs
Java do framework.

## Licença

Este projeto está licenciado sob a MIT License. Consulte o arquivo
[LICENSE](LICENSE).
