package com.swucjute.api.global.config;

import java.lang.annotation.*;
import org.hibernate.annotations.AttributeBinderType;

/** YouTube identifiers are case sensitive, regardless of the database default collation. */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@AttributeBinderType(binder = CaseSensitiveVideoIdBinder.class)
public @interface CaseSensitiveVideoId {}
