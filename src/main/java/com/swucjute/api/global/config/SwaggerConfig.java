package com.swucjute.api.global.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

  @Bean
  public OpenAPI openAPI() {
    // 공백 없는 이름: OpenAPI 생성기(Orval 등)가 식별자로 사용한다.
    String jwtSchemeName = "BearerAuth";
    SecurityRequirement securityRequirement = new SecurityRequirement().addList(jwtSchemeName);
    SecurityScheme securityScheme =
        new SecurityScheme()
            .name(jwtSchemeName)
            .type(SecurityScheme.Type.HTTP)
            .scheme("bearer")
            .bearerFormat("JWT");

    return new OpenAPI()
        .info(new Info().title("주뜨 청년부 앱 API").description("주뜨 청년부 앱 REST API 명세").version("v1"))
        .addSecurityItem(securityRequirement)
        .components(new Components().addSecuritySchemes(jwtSchemeName, securityScheme));
  }
}
