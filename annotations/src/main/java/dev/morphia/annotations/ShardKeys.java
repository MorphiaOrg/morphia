package dev.morphia.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Defines the properties used in the shard key.
 *
 * @since 2.3
 */
@Documented
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.TYPE })
public @interface ShardKeys {
    /**
     * The sharding options to apply.
     *
     * @return the options
     */
    ShardOptions options() default @ShardOptions();

    /**
     * The shard keys
     *
     * @return the keys
     */
    ShardKey[] value();
}
