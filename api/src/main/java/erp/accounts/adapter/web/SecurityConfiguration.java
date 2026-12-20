package erp.accounts.adapter.web;

import erp.accounts.application.Sessions;
import erp.shared.application.RefusedException;
import erp.shared.domain.GeneralErrors;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Everything is closed unless listed here. Permissions are checked closer to the controller. */
@Configuration
class SecurityConfiguration implements WebMvcConfigurer {

    private static final String API_DESCRIPTION = "/v3/api-docs/**";

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new PermissionInterceptor())
                .excludePathPatterns("/error", API_DESCRIPTION);
    }

    @Bean
    SecurityFilterChain api(
            HttpSecurity http,
            Sessions sessions,
            @Value("${erp.public-origin}") String publicOrigin,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver problems) {
        return http.csrf(AbstractHttpConfigurer::disable) // replaced by OriginFilter
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // The origin is checked first, so a foreign page does not even prolong the session.
                .addFilterBefore(
                        new SessionFilter(sessions, problems), AnonymousAuthenticationFilter.class)
                .addFilterBefore(new OriginFilter(publicOrigin, problems), SessionFilter.class)
                .authorizeHttpRequests(requests ->
                        // Spring repeats the chain for its own error page, which must stay
                        // reachable.
                        requests.dispatcherTypeMatchers(DispatcherType.ERROR)
                                .permitAll()
                                .requestMatchers(
                                        "/actuator/health/**", API_DESCRIPTION, "/api/auth/sign-in")
                                .permitAll()
                                .requestMatchers("/api/**")
                                .authenticated()
                                .anyRequest()
                                .denyAll())
                .exceptionHandling(handling ->
                        handling.authenticationEntryPoint((request, response, e) ->
                                        problems.resolveException(
                                                request,
                                                response,
                                                null,
                                                closed(request.getRequestURI(), e)))
                                .accessDeniedHandler((request, response, e) ->
                                        problems.resolveException(
                                                request,
                                                response,
                                                null,
                                                new RefusedException(GeneralErrors.NOT_FOUND, e))))
                .build();
    }

    /** There is nothing outside the API, so signing in would not help. */
    private static RefusedException closed(String path, Exception cause) {
        return new RefusedException(
                path.startsWith("/api/") ? GeneralErrors.NOT_SIGNED_IN : GeneralErrors.NOT_FOUND,
                cause);
    }
}
