package com.ossobo.winterfx.view.anotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface NewScene {
    String view();              // ID da view
    double width() default -1;  // -1 = usa tamanho da view
    double height() default -1; // -1 = usa tamanho da view
    boolean closeCurrent() default true;
    String title() default "";
    boolean centered() default true;
}