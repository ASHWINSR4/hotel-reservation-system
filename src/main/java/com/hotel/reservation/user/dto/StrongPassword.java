package com.hotel.reservation.user.dto;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/** A password must be 8 to 72 characters with an uppercase letter, a lowercase letter and a number. */
@Documented
@Constraint(validatedBy = StrongPasswordValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER })
@Retention(RetentionPolicy.RUNTIME)
public @interface StrongPassword {

    String RULES = "Use 8 to 72 characters with an uppercase letter, a lowercase letter and a number.";

    String message() default RULES;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
