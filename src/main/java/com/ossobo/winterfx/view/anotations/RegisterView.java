package com.ossobo.winterfx.view.anotations;

import com.ossobo.winterfx.resources.enums.*;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Documented
public @interface RegisterView {

    String id();
    String description() default "";
    String[] tags() default {};
    String fxml();
    String resourceBundle() default "";
    String encoding() default "UTF-8";
    ResourceOrigin origin() default ResourceOrigin.APPLICATION;
    Class<?> controllerClass() default void.class;
    String initMethod() default "initialize";
    boolean managedController() default false;
    ViewType viewType() default ViewType.STATIC;
    boolean eager() default false;
    int loadOrder() default 0;
    CssMode cssMode() default CssMode.NONE;
    String primaryCss() default "";
    String[] additionalCss() default {};
    String[] styleClasses() default {};
    ModeUse modeUse() default ModeUse.VIEW;
    String title() default "";
    String icon() default "";
    int width() default -1;
    int height() default -1;
    boolean resizable() default true;
    boolean centered() default true;
    boolean alwaysOnTop() default false;
    boolean maximized() default false;
    StageStyle stageStyle() default StageStyle.DECORATED;
    AlertType alertType() default AlertType.INFO;
    Modality modality() default Modality.NONE;
    String sound() default "";
    String alertIcon() default "";
    String confirmText() default "OK";
    String cancelText() default "Cancelar";
    boolean confirmationRequired() default false;
    long autoCloseMillis() default 0;
    String[] rolesAllowed() default {};
    boolean authenticated() default false;
    String[] publishes() default {};
    String[] subscribes() default {};

    /**
     * Define o comportamento de cache da view.
     *
     * <ul>
     *   <li>{@code true} (padrão) — a view é carregada uma única vez e
     *       reutilizada em todas as aberturas. Ideal para telas principais,
     *       dashboards, views estáticas.</li>
     *   <li>{@code false} — a view é carregada em cada nova "sessão de uso".
     *       O cache temporário é limpo quando a janela fecha (ou quando
     *       {@code evictTemporary} é chamado explicitamente). Ideal para
     *       formulários que precisam de estado limpo a cada abertura.</li>
     * </ul>
     *
     * <p><b>Nota:</b> não confundir com {@code @FloatingWindow.singleton}, que
     * controla quantas janelas podem estar abertas em simultâneo. Este campo
     * controla <b>como a view é carregada</b>, não como é exibida.</p>
     */
    boolean singleton() default true;
}