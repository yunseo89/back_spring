package com.umc.movie;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("prod")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:prod_config;MODE=MySQL;DB_CLOSE_DELAY=-1;INIT=RUNSCRIPT FROM 'classpath:week8-schema.sql'",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "JWT_SECRET=production-config-test-only-secret-at-least-32-bytes",
        "FRONTEND_ORIGIN=https://frontend.example"
})
class ProductionConfigIntegrationTest {
    @LocalServerPort int port;
    @Autowired Environment environment;
    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    @DisplayName("운영 프로필은 스키마 validate와 SQL 자동 초기화 never를 유지한다")
    void productionSchemaPolicy() {
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
        assertThat(environment.getProperty("spring.sql.init.mode")).isEqualTo("never");
        assertThat(environment.getProperty("server.address")).isEqualTo("0.0.0.0");
    }

    @Test
    @DisplayName("운영 Origin의 인증 헤더 사전 요청은 허용하고 다른 Origin은 거부한다")
    void productionCors() throws Exception {
        var allowed = preflight("https://frontend.example");
        assertThat(allowed.statusCode()).isEqualTo(200);
        assertThat(allowed.headers().firstValue("Access-Control-Allow-Origin")).contains("https://frontend.example");
        var rejected = preflight("https://other.example");
        assertThat(rejected.statusCode()).isEqualTo(403);
        assertThat(rejected.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
    }

    @Test
    @DisplayName("운영에서도 Swagger 명세는 공개되고 내 정보 조회는 401이다")
    void productionAuthRoutes() throws Exception {
        assertThat(get("/v3/api-docs").statusCode()).isEqualTo(200);
        var response = get("/members/me");
        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(response.body()).contains("AUTH401_2");
    }

    private HttpResponse<String> preflight(String origin) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/favorites"))
                .header("Origin", origin)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "authorization,content-type")
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody()).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
