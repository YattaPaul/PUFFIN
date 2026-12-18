package io.github.yattapaul.puffin.server.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(AdminSpaWebConfiguration.class)
class AdminSpaWebConfigurationTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void adminWithoutTrailingSlashRedirects() {
        assertThat(mvc.get().uri("/admin")).hasStatus3xxRedirection().hasRedirectedUrl("/admin/");
    }

    @Test
    void adminRootForwardsToSpaIndex() {
        assertThat(mvc.get().uri("/admin/")).hasStatusOk().hasForwardedUrl("/admin/index.html");
    }
}
