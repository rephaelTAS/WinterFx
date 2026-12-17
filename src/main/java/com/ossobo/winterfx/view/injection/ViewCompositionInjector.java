package com.ossobo.winterfx.view.injection;

import com.ossobo.winterfx.di.injection.DependencyInjector;
import com.ossobo.winterfx.resources.ResourceModule;
import com.ossobo.winterfx.resources.descriptor.ViewDescriptor;
import com.ossobo.winterfx.scanner.ReflectionScanner;
import com.ossobo.winterfx.view.LazyViewProxy;
import com.ossobo.winterfx.view.StageManager;
import com.ossobo.winterfx.view.anotations.InjectView;
import com.ossobo.winterfx.view.callback.ViewLoadedListener;
import com.ossobo.winterfx.view.controller.WinterFXController;
import com.ossobo.winterfx.view.loader.LoadedView;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.*;

import java.lang.System.Logger;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * ViewCompositionInjector v5.0 — Arquitetura MVVM
 *
 * <p>Responsável pela COMPOSIÇÃO de Views (injetar View B dentro da View A).
 * No padrão MVVM do WinterFx, este injetor NÃO lida com o estado reativo dos campos,
 * mas sim com a estrutura visual em árvore das telas.</p>
 *
 * <p><b>v5.0:</b> Desacoplado de ResourceRegistry, agora usa ResourceModule (Fachada).</p>
 *
 * @version 5.0 (23/08/2026)
 */
public class ViewCompositionInjector implements DependencyInjector, ViewLoadedListener {

    private static final Logger LOGGER = System.getLogger(ViewCompositionInjector.class.getName());

    private final ReflectionScanner reflectionScanner;
    private final ResourceModule resourceModule;
    private final StageManager stageManager;
    private final ViewState parentViewState;

    private final Map<String, List<InjectionRequest>> pendingInjections = new ConcurrentHashMap<>();

    public ViewCompositionInjector(ReflectionScanner reflectionScanner,
                                   ResourceModule resourceModule,
                                   StageManager stageManager,
                                   ViewState parentViewState) {
        this.reflectionScanner = Objects.requireNonNull(reflectionScanner);
        this.resourceModule = Objects.requireNonNull(resourceModule);
        this.stageManager = Objects.requireNonNull(stageManager);
        this.parentViewState = parentViewState;
    }

    // ============================================================
    // VIEW LOADED LISTENER
    // ============================================================

    @Override
    public void onViewLoaded(String viewId) {
        retryPendingInjections(viewId);
    }

    // ============================================================
    // INJEÇÃO PRINCIPAL
    // ============================================================

    @Override
    public void inject(Object instance, Class<?> type) {
        if (resourceModule == null || stageManager == null) return;

        List<Field> viewFields = reflectionScanner.getFieldsWithAnnotation(type, InjectView.class);

        // LOG DE DEBUG: Verificar se encontrou campos @InjectView
        if (viewFields.isEmpty()) {
            LOGGER.log(Logger.Level.DEBUG,
                "ViewCompositionInjector.inject: Nenhum campo @InjectView encontrado na classe {0}",
                type.getSimpleName());
        } else {
            LOGGER.log(Logger.Level.DEBUG,
                "ViewCompositionInjector.inject: Encontrados {0} campos @InjectView na classe {1}",
                viewFields.size(), type.getSimpleName());
            for (Field f : viewFields) {
                LOGGER.log(Logger.Level.DEBUG, "  - Campo: {0} (tipo: {1})",
                    f.getName(), f.getType().getSimpleName());
            }
        }

        for (Field field : viewFields) {
            InjectView annotation = field.getAnnotation(InjectView.class);
            String viewId = annotation.value();

            try {
                LOGGER.log(Logger.Level.DEBUG,
                    "inject: Processando campo @InjectView '{0}' (viewId: {1}, newStage: {2})",
                    field.getName(), viewId, annotation.newStage());

                // ✅ Usa ResourceModule.requireView() - Fail-Fast e O(1)
                ViewDescriptor descriptor = resourceModule.requireView(viewId);

                Class<?> fieldType = field.getType();

                // Se newStage = true, abre em nova janela
                if (annotation.newStage()) {
                    injectInNewStage(instance, field, viewId, annotation);
                } else if (Parent.class.isAssignableFrom(fieldType) || Pane.class.isAssignableFrom(fieldType)) {
                    injectViewDirect(instance, field, viewId, annotation);
                } else {
                    injectControllerLazy(instance, field, viewId);
                }

            } catch (Exception e) {
                if (annotation.required()) {
                    throw new RuntimeException("Falha na composição da view: " + viewId, e);
                }
                LOGGER.log(Logger.Level.DEBUG, "View opcional não encontrada: " + viewId);
            }
        }
    }

    // ============================================================
    // INJEÇÃO EM NOVA JANELA
    // ============================================================

    private void injectInNewStage(Object instance, Field field, String viewId, InjectView annotation) {
        try {
            LOGGER.log(Logger.Level.DEBUG,
                "injectInNewStage: Abrindo view '{0}' em nova janela", viewId);

            // Abre a view em uma nova Stage usando StageManager
            javafx.stage.Stage stage = stageManager.openInNewStage(viewId, annotation.title());
            field.setAccessible(true);
            field.set(instance, stage);

            LOGGER.log(Logger.Level.INFO,
                "Stage aberta com sucesso para view '{0}'", viewId);
        } catch (Exception e) {
            LOGGER.log(Logger.Level.WARNING,
                "Falha ao abrir view '{0}' em nova janela", viewId, e);
            if (annotation.required()) {
                throw new RuntimeException("Falha ao abrir view em nova janela: " + viewId, e);
            }
        }
    }

    // ============================================================
    // INJEÇÃO DIRETA (Parent/Pane)
    // ============================================================

    private void injectViewDirect(Object instance, Field field, String viewId, InjectView annotation) {
        try {
            LOGGER.log(Logger.Level.DEBUG,
                "injectViewDirect: Carregando view '{0}' para campo '{1}'",
                viewId, field.getName());

            // O StageManager.loadView() JÁ verifica o cache internamente.
            // Se tiver no cache, ele retorna do cache. Se não tiver, ele carrega do FXML.
            LoadedView<?> loadedView = stageManager.loadView(viewId);

            LOGGER.log(Logger.Level.DEBUG,
                "injectViewDirect: View '{0}' carregada, tentando injetar em campo '{1}'",
                viewId, field.getName());

            injectIntoField(instance, field, loadedView.root(), annotation.child());

            LOGGER.log(Logger.Level.INFO,
                "View '{0}' injetada com sucesso no campo '{1}'",
                viewId, field.getName());

        } catch (Exception e) {
            LOGGER.log(Logger.Level.WARNING, "Falha ao injetar view '" + viewId + "' no campo '" + field.getName() + "'", e);
        }
    }

    // ============================================================
    // INJEÇÃO LAZY (Controller Proxy)
    // ============================================================

    @SuppressWarnings("unchecked")
    private void injectControllerLazy(Object instance, Field field, String viewId) {
        try {
            Class<?> fieldType = field.getType();

            if (!WinterFXController.class.isAssignableFrom(fieldType)) {
                injectControllerDirect(instance, field, viewId);
                return;
            }

            // Usa o LazyViewProxy que você já tinha no projeto
            Object proxy = Proxy.newProxyInstance(
                    fieldType.getClassLoader(),
                    new Class<?>[]{WinterFXController.class},
                    new LazyViewProxy<>(stageManager, viewId)
            );

            field.setAccessible(true);
            field.set(instance, proxy);

        } catch (Exception e) {
            throw new RuntimeException("Falha ao criar proxy para composição @InjectView: " + viewId, e);
        }
    }

    private void injectControllerDirect(Object instance, Field field, String viewId) {
        try {
            LOGGER.log(Logger.Level.DEBUG,
                "injectControllerDirect: Injetando controller '{0}' no campo '{1}'",
                viewId, field.getName());

            LoadedView<?> loaded = stageManager.loadView(viewId);
            Object controller = loaded.controller();
            if (controller != null) {
                field.setAccessible(true);
                field.set(instance, controller);
                LOGGER.log(Logger.Level.INFO,
                    "Controller '{0}' injetado com sucesso no campo '{1}'",
                    viewId, field.getName());
            } else {
                LOGGER.log(Logger.Level.WARNING,
                    "Controller para view '{0}' é null", viewId);
            }
        } catch (Exception e) {
            LOGGER.log(Logger.Level.WARNING,
                "Falha ao injetar controller '{0}' no campo '{1}'",
                viewId, field.getName(), e);
        }
    }

    // ============================================================
    // INJEÇÃO TARDIA
    // ============================================================

    private void registerPendingViewInjection(Object instance, Field field, String viewId, String childId) {
        pendingInjections.computeIfAbsent(viewId, k -> new CopyOnWriteArrayList<>())
                .add(new InjectionRequest(instance, field, childId));
    }

    private void retryPendingInjections(String viewId) {
        List<InjectionRequest> requests = pendingInjections.remove(viewId);
        if (requests == null || requests.isEmpty()) return;

        LoadedView<?> loaded = stageManager.loadView(viewId);
        for (InjectionRequest req : requests) {
            try {
                injectIntoField(req.instance, req.field, loaded.root(), req.childId);
            } catch (Exception ignored) {}
        }
    }

    // ============================================================
    // INJEÇÃO NO CAMPO (Lógica de Layout original preservada)
    // ============================================================

    private void injectIntoField(Object instance, Field field, Parent view, String childId)
            throws IllegalAccessException {

        Class<?> fieldType = field.getType();
        field.setAccessible(true);

        LOGGER.log(Logger.Level.DEBUG,
            "injectIntoField: Injetando view no campo '{0}' do tipo {1}",
            field.getName(), fieldType.getSimpleName());

        Parent targetView = view;
        if (childId != null && !childId.isEmpty()) {
            LOGGER.log(Logger.Level.DEBUG,
                "injectIntoField: Buscando child '{0}' no FXML", childId);
            Node child = view.lookup("#" + childId);
            if (child instanceof Parent p) {
                targetView = p;
                LOGGER.log(Logger.Level.DEBUG, "injectIntoField: Child encontrado");
            } else {
                LOGGER.log(Logger.Level.WARNING,
                    "injectIntoField: Child '{0}' não encontrado ou não é Parent", childId);
            }
        }

        // Verificar se o campo é um Pane (Container) - substitui o conteúdo
        if (Pane.class.isAssignableFrom(fieldType)) {
            Pane pane = (Pane) field.get(instance);
            if (pane != null) {
                LOGGER.log(Logger.Level.DEBUG,
                    "injectIntoField: Limpar e adicionar child ao Pane");
                pane.getChildren().clear();
                pane.getChildren().add(targetView);

                // Configurações de layout específicas
                if (pane instanceof AnchorPane) {
                    AnchorPane.setTopAnchor(targetView, 0.0);
                    AnchorPane.setBottomAnchor(targetView, 0.0);
                    AnchorPane.setLeftAnchor(targetView, 0.0);
                    AnchorPane.setRightAnchor(targetView, 0.0);
                } else if (pane instanceof BorderPane bp) {
                    bp.setCenter(targetView);
                } else if (pane instanceof StackPane sp) {
                    // StackPane já adiciona como último child automaticamente
                    LOGGER.log(Logger.Level.DEBUG, "injectIntoField: Usando StackPane padrão");
                }

                if (targetView instanceof Region region) {
                    region.prefWidthProperty().bind(pane.widthProperty());
                    region.prefHeightProperty().bind(pane.heightProperty());
                }
            } else {
                LOGGER.log(Logger.Level.WARNING,
                    "injectIntoField: Campo '{0}' ainda é null (não foi inicializado pelo FXML)",
                    field.getName());
            }
        } else if (Parent.class.isAssignableFrom(fieldType)) {
            // Campo é um Parent - atribui diretamente
            field.set(instance, targetView);
            LOGGER.log(Logger.Level.DEBUG,
                "injectIntoField: View atribuída diretamente ao campo '{0}'",
                field.getName());
        } else {
            // Para outros tipos (StackPane, Region, etc.), tentar atribuir como Parent
            try {
                field.set(instance, targetView);
                LOGGER.log(Logger.Level.DEBUG,
                    "injectIntoField: View atribuída ao campo '{0}' (tipo não Pane/Parent padrão)",
                    field.getName());
            } catch (Exception e) {
                LOGGER.log(Logger.Level.WARNING,
                    "injectIntoField: Não foi possível injetar view no campo '{0}' do tipo {1}",
                    field.getName(), fieldType.getSimpleName(), e);
            }
        }
    }

    // ============================================================
    // INNER CLASS
    // ============================================================

    private static class InjectionRequest {
        final Object instance;
        final Field field;
        final String childId;

        InjectionRequest(Object instance, Field field, String childId) {
            this.instance = instance;
            this.field = field;
            this.childId = childId;
        }
    }
}