package io.github.jmcjm.bte.config.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.FIELD)
@Setting
public @interface BooleanSetting {
    boolean DEFAULT_VALUE = false;
    boolean value() default DEFAULT_VALUE;
}
