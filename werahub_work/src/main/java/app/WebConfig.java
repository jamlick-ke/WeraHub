package app;

import controller.ForgotPasswordServlet;
import controller.LoginServlet;
import controller.PostCasualGigServlet;
import controller.PostGigServlet;
import controller.RegisterServlet;
import filter.SecurityFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registers the legacy Jakarta servlets and the {@link SecurityFilter} with the embedded servlet
 * container. This replaces the old {@code WEB-INF/web.xml} declarations while keeping the servlet
 * classes (and their unit tests) unchanged.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Bean
    public ServletRegistrationBean<RegisterServlet> registerServlet() {
        return new ServletRegistrationBean<>(new RegisterServlet(), "/RegisterServlet");
    }

    @Bean
    public ServletRegistrationBean<LoginServlet> loginServlet() {
        return new ServletRegistrationBean<>(new LoginServlet(), "/LoginServlet");
    }

    @Bean
    public ServletRegistrationBean<PostCasualGigServlet> postCasualGigServlet() {
        return new ServletRegistrationBean<>(new PostCasualGigServlet(), "/PostCasualGigServlet");
    }

    @Bean
    public ServletRegistrationBean<PostGigServlet> postGigServlet() {
        return new ServletRegistrationBean<>(new PostGigServlet(), "/PostGigServlet");
    }

    @Bean
    public ServletRegistrationBean<ForgotPasswordServlet> forgotPasswordServlet() {
        return new ServletRegistrationBean<>(new ForgotPasswordServlet(), "/ForgotPasswordServlet");
    }

    @Bean
    public FilterRegistrationBean<SecurityFilter> securityFilter() {
        FilterRegistrationBean<SecurityFilter> registration =
                new FilterRegistrationBean<>(new SecurityFilter());
        registration.addUrlPatterns("/*");
        registration.setName("SecurityFilter");
        return registration;
    }

    /** Serves {@code login.html} as the landing page (the old {@code welcome-file}). */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/", "/login.html");
    }
}
