package com.mfalab;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "mfalab.auth.jwt-secret=Yb5oj0RWYIGZSyNChvDeyc9Dzsf8IPElCUrnKpV/5YY=",
                "mfalab.auth.refresh-cookie-secure=false"
        })
@Import(TestcontainersConfig.class)
public @interface IntegrationTest {
}
