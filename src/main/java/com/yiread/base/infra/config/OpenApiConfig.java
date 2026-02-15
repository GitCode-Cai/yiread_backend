package com.yiread.base.infra.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI yireadOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("YiRead API")
                        .description("YiRead service API")
                        .version("v1"));
    }
}
