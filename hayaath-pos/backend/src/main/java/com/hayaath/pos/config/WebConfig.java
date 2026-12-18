package com.hayaath.pos.config;

import com.hayaath.pos.auth.AuthInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final AuthInterceptor auth;

    public WebConfig(AuthInterceptor auth) { this.auth = auth; }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(auth).addPathPatterns("/api/**").excludePathPatterns("/api/auth/login");
    }

    /** Lets the React app's own pages (/counter, /captain, /kitchen ...) load when opened directly. */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        for (String p : new String[]{"/login", "/counter", "/counter/**", "/captain", "/captain/**", "/kitchen", "/print/**"})
            registry.addViewController(p).setViewName("forward:/index.html");
    }

    /** Allows the React dev server (npm run dev) to call the API. */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**").allowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*").allowedMethods("*");
    }
}
