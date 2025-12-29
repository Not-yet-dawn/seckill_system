package com.wsj.seckill.auth.config;

import com.wsj.seckill.auth.filter.JwtFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;

import org.springframework.http.HttpMethod;

/**
 * 安全配置类 - 负责配置Spring Security的安全策略
 * 包括认证管理、密码加密、CORS配置、JWT过滤器等
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // JWT过滤器，用于验证请求中的JWT令牌
    private final JwtFilter jwtFilter;

    // 密码加密强度配置，从配置文件读取，默认值为10
    @Value("${auth.password.strength:10}")
    private int passwordStrength;

    /**
     * 构造函数，注入JWT过滤器
     * @param jwtFilter JWT过滤器实例
     */
    public SecurityConfig(JwtFilter jwtFilter) {
        this.jwtFilter = jwtFilter;
    }

    /**
     * 配置密码加密器
     * 使用BCrypt算法对密码进行加密，加密强度从配置文件中读取
     * @return BCryptPasswordEncoder实例
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(passwordStrength);
    }

    /**
     * 配置认证管理器
     * 用于处理用户认证请求
     * @param authenticationConfiguration 认证配置
     * @return AuthenticationManager实例
     * @throws Exception 配置异常
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    /**
     * 配置安全过滤器链
     * 定义HTTP请求的安全策略，包括CORS、会话管理、权限控制等
     * @param http HttpSecurity配置对象
     * @return SecurityFilterChain实例
     * @throws Exception 配置异常
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 禁用CSRF保护，因为使用JWT进行认证
                .csrf(csrf -> csrf.disable())
                // 配置CORS跨域支持
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                // 配置无状态会话管理（使用JWT，不需要session）
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 配置请求授权规则
                .authorizeHttpRequests(authorize -> authorize
                        // 公开端点不需要认证
                        .requestMatchers(publicEndpoints()).permitAll()
                        // OPTIONS请求允许跨域预检
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // 其他所有请求都需要认证
                        .anyRequest().authenticated()
                )
                // 在UsernamePasswordAuthenticationFilter之前添加JWT过滤器
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * 定义公开端点（不需要认证的URL）
     * 这些端点允许匿名访问
     * @return 公开端点的URL模式数组
     */
    private String[] publicEndpoints() {
        return new String[]{
                "/",                    // 根路径
                "/auth/**",             // 认证相关的所有路径
                "/static/**",           // 静态资源路径
                "/index.html"           // 首页
        };
    }

    /**
     * 配置CORS跨域资源共享
     * 允许前端应用跨域访问后端API
     * @return CorsConfigurationSource实例
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        // 允许所有来源的跨域请求
        configuration.setAllowedOriginPatterns(Arrays.asList("*"));
        // 允许的HTTP方法
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        // 允许携带凭证（如cookies）
        configuration.setAllowCredentials(true);
        // 允许的请求头
        configuration.setAllowedHeaders(Arrays.asList("Authorization", "Cache-Control", "Content-Type"));
        
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        // 对所有路径应用CORS配置
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
    
    /**
     * 配置Web MVC
     * 主要用于视图控制器配置
     * @return WebMvcConfigurer实例
     */
    @Bean
    public WebMvcConfigurer webMvcConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addViewControllers(ViewControllerRegistry registry) {
                // 将根路径重定向到index.html
                registry.addViewController("/").setViewName("redirect:/index.html");
            }
        };
    }
}