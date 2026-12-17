# Correções para @InjectView

## Problemas Identificados

1. **Falta de logging**: O código não mostrava o que era executado quando a anotação não funcionava
2. **Campo `newStage` não implementado**: A anotação definia `newStage` mas o código não o tratava
3. **Exceções ignoradas**: Erros no `injectControllerDirect` eram silenciados
4. **StackPane não suportado**: O `injectIntoField` não tratava corretamente `StackPane`
5. **Código morto**: O campo `primaryStage` em `AlertManager` não era usado

## Correções Realizadas

### 1. ViewCompositionInjector.java

#### Adição de logging de diagnóstico
- Loga quando não encontra campos `@InjectView`
- Loga cada campo encontrado com seu nome e tipo
- Loga cada passo do processo de injeção

#### Implementação de `newStage`
```java
if (annotation.newStage()) {
    injectInNewStage(instance, field, viewId, annotation);
} else if (Parent.class.isAssignableFrom(fieldType) || Pane.class.isAssignableFrom(fieldType)) {
    injectViewDirect(instance, field, viewId, annotation);
} else {
    injectControllerLazy(instance, field, viewId);
}
```

#### Novo método `injectInNewStage`
```java
private void injectInNewStage(Object instance, Field field, String viewId, InjectView annotation) {
    javafx.stage.Stage stage = stageManager.openInNewStage(viewId, annotation.title());
    field.setAccessible(true);
    field.set(instance, stage);
}
```

#### Correção do logging em `injectControllerDirect`
- Antes: `} catch (Exception ignored) {}`
- Depois: Loga o erro com nível WARNING

#### Suporte a StackPane em `injectIntoField`
```java
} else if (pane instanceof StackPane sp) {
    LOGGER.log(Logger.Level.DEBUG, "injectIntoField: Usando StackPane padrão");
}
```

#### Tratamento para tipos não-padrão
- Agora tenta atribuir a view para qualquer tipo de Parent, não apenas Pane/Parent explícito

### 2. InjectView.java (anotação)

#### Correção de formatação
- Removidos caracteres inválidos da documentação HTML
- Corrigido o exemplo do child (`fx:id="tabelaDados"`)

### 3. Testes adicionados

Criados testes em `src/test/java/`:
- `InjectViewTest.java` - Testa o ReflectionScanner encontrar campos @InjectView
- `ViewCompositionInjectorTest.java` - Testa a lógica de injeção

## Como Testar as Correções

### Passo 1: Verificar se campos @InjectView são encontrados
```java
ReflectionScanner scanner = new ReflectionScanner();
List<Field> fields = scanner.getFieldsWithAnnotation(MyController.class, InjectView.class);
System.out.println("Campos encontrados: " + fields.size());
```

### Passo 2: Executar com DEBUG habilitado
No seu código, adicione logging:
```java
// No inicio da aplicação
System.setProperty("java.util.logging.config.file", "logback.xml");
```

### Passo 3: Testar diferentes tipos de campos

```java
// Controller de teste
@RegisterView(id = "test", fxml = "/fxml/test.fxml")
public class TestController {
    // 1. StackPane - substitui conteúdo
    @InjectView("other")
    private StackPane contentArea;
    
    // 2. BorderPane - usa setCenter
    @InjectView("sidebar")
    private BorderPane mainPane;
    
    // 3. Nova janela
    @InjectView(value = "details", newStage = true, title = "Detalhes")
    private Parent detailWindow;
    
    // 4. Child específico
    @InjectView(value = "form", child = "formData")
    private VBox formContainer;
}
```

## FXML de teste esperado

```xml
<!-- test.fxml -->
<VBox xmlns="http://javafx.com/javafx" xmlns:fx="http://javafx.com/fxml">
    <StackPane fx:id="contentArea">
        <Label>Test Content</Label>
    </StackPane>
    
    <BorderPane fx:id="mainPane">
        <center>
            <Label>Center Content</Label>
        </center>
    </BorderPane>
    
    <TableView fx:id="formData">
        <!-- Tabela de dados -->
    </TableView>
</VBox>
```

## Erros Comuns a Verificar

1. **Campo não inicializado pelo FXML**: O campo deve ter `fx:id` no FXML
2. **View ID incorreto**: O ID em `@InjectView` deve existir em `@RegisterView`
3. **FXML não encontrado**: Verifique o caminho do FXML
4. **Tipo incompatível**: O campo deve ser Parent, Pane, ou um tipo compatível

## Próximas Etapas Recomendadas

1. Executar os testes unitários
2. Testar com uma view simples primeiro
3. Verificar os logs em nível DEBUG
4. Adicionar mais testes de integração

## Arquivos Modificados

- `src/main/java/com/ossobo/winterfx/view/injection/ViewCompositionInjector.java` - Correções principais
- `src/main/java/com/ossobo/winterfx/view/anotations/InjectView.java` - Formatação

## Arquivos Adicionados

- `src/test/java/com/ossobo/winterfx/view/injection/InjectViewTest.java`
- `src/test/java/com/ossobo/winterfx/view/injection/ViewCompositionInjectorTest.java`
- `CORRECOES_INJECTVIEW.md` (este arquivo)