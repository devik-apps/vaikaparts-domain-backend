package com.devikapps.vaikaparts.config.sec;

import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.OPTIONS;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

import com.devikapps.vaikaparts.InfraGenerated;
import com.devikapps.vaikaparts.config.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import lombok.AllArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@InfraGenerated
@EnableWebSecurity
@Configuration
@AllArgsConstructor
public class SecurityConf {
  private static final String PING_ENDPOINT = "/ping";
  private static final String HEALTH_ENDPOINT = "/health/**";
  private static final String ACTUATOR_ENDPOINT = "/actuator/**";
  private static final String ROOT_ENDPOINT = "/";
  private static final String DOC_ENDPOINT = "/doc";
  private static final String SWAGGER_UI_ENDPOINT = "/swagger-ui/**";
  private static final String ANY_SUBPATH = "/**";
  private static final String V_3_API_DOCS = "/v3/api-docs/**";
  private static final String V_3_API_DOCS_YAML = "/v3/api-docs.yaml";
  private static final String SPB_WEBHOOK = "/v1/webhooks/**";
  private static final String SELLER_USER_ENDPOINT = "/sellers/all";
  private static final String CONTACT_UNLOCK_ADMIN_ENDPOINT = "/v1/admin/contact-unlocks/**";
  private static final String WEBSOCKET = "/ws/**";
  private final JwtAuthenticationFilter jwtAuthenticationFilter;

  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    return http.csrf(csrf -> csrf.disable())
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .cors(cors -> cors.configurationSource(corsConfigurationSource()))
        .exceptionHandling(
            exceptions ->
                exceptions.authenticationEntryPoint(
                    (request, response, authException) ->
                        response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHORIZED")))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(GET, PING_ENDPOINT)
                    .permitAll()
                    .requestMatchers(GET, HEALTH_ENDPOINT)
                    .permitAll()
                    .requestMatchers(ACTUATOR_ENDPOINT)
                    .permitAll()
                    .requestMatchers(GET, ROOT_ENDPOINT)
                    .permitAll()
                    .requestMatchers(
                        ROOT_ENDPOINT,
                        DOC_ENDPOINT,
                        DOC_ENDPOINT + ANY_SUBPATH,
                        SWAGGER_UI_ENDPOINT,
                        V_3_API_DOCS,
                        V_3_API_DOCS_YAML)
                    .permitAll()
                    .requestMatchers(SPB_WEBHOOK)
                    .permitAll()
                    .requestMatchers(WEBSOCKET)
                    .permitAll()
                    .requestMatchers(
                        SELLER_USER_ENDPOINT, "/v1/sellers/all", CONTACT_UNLOCK_ADMIN_ENDPOINT)
                    .hasRole("MANAGER")
                    .requestMatchers(GET, "/sellers/me")
                    .authenticated()
                    .requestMatchers(GET, "/sellers", "/sellers/*", "/v1/public/demands")
                    .permitAll()
                    .requestMatchers("/v1/manager/catalog", "/v1/manager/catalog/**")
                    .hasRole("MANAGER")
                    .requestMatchers(GET, "/v1/catalog/mine")
                    .authenticated()
                    .requestMatchers(GET, "/v1/catalog", "/v1/catalog/*")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
        .build();
  }

  @Bean
  public CorsConfigurationSource corsConfigurationSource() {
    var configuration = new CorsConfiguration();
    configuration.setAllowedOriginPatterns(List.of("*"));
    configuration.setAllowedMethods(
        List.of(GET.name(), POST.name(), PUT.name(), DELETE.name(), OPTIONS.name(), PATCH.name()));
    configuration.setAllowedHeaders(List.of("*"));
    configuration.setAllowCredentials(true);

    var source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration(ANY_SUBPATH, configuration);
    return source;
  }
}
