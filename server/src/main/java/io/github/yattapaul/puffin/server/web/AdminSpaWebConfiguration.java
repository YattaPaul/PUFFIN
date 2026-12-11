package io.github.yattapaul.puffin.server.web;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serves the admin SPA, which the build puts on the classpath under {@code static/admin} (E-31).
 */
@Configuration(proxyBeanMethods = false)
class AdminSpaWebConfiguration implements WebMvcConfigurer {

    static final String ADMIN_PATH = "/admin/";

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/admin", ADMIN_PATH);
        registry.addViewController(ADMIN_PATH).setViewName("forward:" + ADMIN_PATH + "index.html");
    }
}
