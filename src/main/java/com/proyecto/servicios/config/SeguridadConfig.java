package com.proyecto.servicios.config;

import com.proyecto.servicios.enums.Rol;
import com.proyecto.servicios.security.JwtAuthenticationFilter;
import com.proyecto.servicios.security.JwtService;
import com.proyecto.servicios.security.ManejadorErroresSeguridad;
import com.proyecto.servicios.service.SesionService;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.time.Duration;
import java.util.List;

/**
 * Seguridad de la API: sin sesiones (JWT en cada petición), denegar por defecto y abrir solo lo
 * indispensable: login, alta de clientes, catálogos de productos, países y estados, documentación y salud.
 *
 * <p>Autorización en dos niveles: aquí, por rol y ruta (lo que solo hace un {@link Rol#EJECUTIVO} o un
 * {@link Rol#CLIENTE}); en los servicios, por dueño del dato (un cliente solo ve y modifica lo suyo).</p>
 */
@Configuration
@EnableWebSecurity
public class SeguridadConfig {

    /**
     * Content Security Policy: es la defensa vigente contra XSS e inyección de contenido. Se permite
     * {@code 'unsafe-inline'} solo en estilos porque Swagger UI los aplica en línea; los scripts
     * deben venir del propio origen. No se envía {@code X-XSS-Protection}: es un header obsoleto.
     */
    static final String CONTENT_SECURITY_POLICY = "default-src 'self'; script-src 'self'; "
            + "style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self' data:; connect-src 'self'; "
            + "object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

    private static final String[] RUTAS_PUBLICAS = {
            "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
            "/actuator/health", "/actuator/health/**", "/actuator/info",
            "/productos/**",
            "/error"
    };

    /*
     * S4502: CSRF se desactiva porque la API es stateless: el JWT viaja en el encabezado Authorization,
     * que el navegador no adjunta por sí solo, y no hay cookies ni sesión que un sitio ajeno pueda usar.
     */
    @SuppressWarnings("java:S4502")
    @Bean
    public SecurityFilterChain filtroSeguridad(HttpSecurity http,
                                               JwtAuthenticationFilter jwtAuthenticationFilter,
                                               ManejadorErroresSeguridad manejadorErrores,
                                               CorsConfigurationSource corsConfigurationSource) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(sesion -> sesion.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .xssProtection(HeadersConfigurer.XXssConfig::disable))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/auth/login", "/auth/segundo-factor", "/auth/segundo-factor/codigo-correo",
                                "/auth/sesion/reemplazo", "/auth/contrasena/recuperacion",
                                "/auth/contrasena/restablecimiento", "/clientes").permitAll()
                        // Antes de las rutas públicas: sincronizar consume una de las 3 llamadas diarias
                        // que GestoPago permite a getProductList.do.
                        .requestMatchers(HttpMethod.POST, "/productos/gestopago/sincronizar").hasRole(Rol.EJECUTIVO.name())
                        .requestMatchers(RUTAS_PUBLICAS).permitAll()
                        // Catálogos fijos (países y estados) que el formulario de registro necesita sin sesión.
                        .requestMatchers(HttpMethod.POST, "/catalogos/**").permitAll()
                        // Administración: abrir cuentas (con saldo inicial), cambiar su estatus, crear usuarios
                        // y el módulo de personas. Un cliente no puede darse saldo ni desbloquear su cuenta.
                        .requestMatchers(HttpMethod.POST, "/cuentas").hasRole(Rol.EJECUTIVO.name())
                        .requestMatchers(HttpMethod.PATCH, "/cuentas").hasRole(Rol.EJECUTIVO.name())
                        .requestMatchers(HttpMethod.POST, "/cuentas/abonos").hasRole(Rol.EJECUTIVO.name())
                        .requestMatchers(HttpMethod.PUT, "/usuarios/agregar").hasRole(Rol.EJECUTIVO.name())
                        .requestMatchers(HttpMethod.POST, "/usuarios/segundo-factor/reinicio").hasRole(Rol.EJECUTIVO.name())
                        .requestMatchers("/personas", "/personas/**").hasRole(Rol.EJECUTIVO.name())
                        // Los pagos se cargan a las cuentas del titular: solo un cliente paga.
                        .requestMatchers("/pagos", "/pagos/**").hasRole(Rol.CLIENTE.name())
                        // Consultas y actualización de datos: ambos roles; el servicio limita al cliente a lo suyo.
                        .anyRequest().authenticated())
                .exceptionHandling(errores -> errores
                        .authenticationEntryPoint(manejadorErrores)
                        .accessDeniedHandler(manejadorErrores))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public JwtAuthenticationFilter jwtAuthenticationFilter(JwtService jwtService, SesionService sesionService) {
        return new JwtAuthenticationFilter(jwtService, sesionService);
    }

    /** Evita que Spring Boot registre el filtro JWT también como filtro de servlet (se ejecutaría dos veces). */
    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> registroFiltroJwt(JwtAuthenticationFilter filtro) {
        FilterRegistrationBean<JwtAuthenticationFilter> registro = new FilterRegistrationBean<>(filtro);
        registro.setEnabled(false);
        return registro;
    }

    @Bean
    public PasswordEncoder passwordEncoder(SeguridadProperties seguridadProperties) {
        return new BCryptPasswordEncoder(seguridadProperties.bcryptCosto());
    }

    /** CORS cerrado por defecto; se abre solo a los orígenes de {@code CORS_ORIGENES_PERMITIDOS}. */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(SeguridadProperties seguridadProperties) {
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        List<String> origenes = seguridadProperties.cors().origenesPermitidos();
        if (!origenes.isEmpty()) {
            CorsConfiguration configuracion = new CorsConfiguration();
            configuracion.setAllowedOrigins(origenes);
            // Todos los métodos que usa la API (DELETE /personas incluido); sin él el navegador bloquea la llamada.
            configuracion.setAllowedMethods(List.of("GET", "POST", "PATCH", "PUT", "DELETE", "OPTIONS"));
            configuracion.setAllowedHeaders(List.of("Authorization", "Content-Type"));
            // Cabeceras que el front necesita leer: cuándo reintentar (429/503) y el motivo de un 401.
            configuracion.setExposedHeaders(List.of(HttpHeaders.RETRY_AFTER, HttpHeaders.WWW_AUTHENTICATE));
            configuracion.setAllowCredentials(false);
            configuracion.setMaxAge(Duration.ofHours(1));
            source.registerCorsConfiguration("/**", configuracion);
        }
        return source;
    }
}
