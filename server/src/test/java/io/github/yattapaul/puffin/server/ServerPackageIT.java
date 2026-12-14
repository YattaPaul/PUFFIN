package io.github.yattapaul.puffin.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarInputStream;

import org.junit.jupiter.api.Test;

/** Checks the server package that the build produces: it contains the admin SPA (E-31). */
class ServerPackageIT {

    private static final String SERVER_JAR_PROPERTY = "puffin.server.jar";
    private static final String INDEX_HTML = "static/admin/index.html";

    @Test
    void serverPackageContainsTheAdminSpa() throws IOException {
        Set<String> files = new HashSet<>();
        String indexHtml = null;
        try (var serverJar = new JarFile(serverJarPath().toFile());
                var adminSpaJar = new JarInputStream(serverJar.getInputStream(adminSpaLibrary(serverJar)))) {
            for (JarEntry entry; (entry = adminSpaJar.getNextJarEntry()) != null;) {
                files.add(entry.getName());
                if (entry.getName().equals(INDEX_HTML)) {
                    indexHtml = new String(adminSpaJar.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }

        assertThat(files).contains(INDEX_HTML).anyMatch(name -> name.matches("static/admin/main-[^/]+\\.js"));
        assertThat(indexHtml).contains("<base href=\"/admin/\">", "<app-root");
    }

    private static Path serverJarPath() {
        String serverJar = System.getProperty(SERVER_JAR_PROPERTY);
        if (serverJar == null) {
            throw new IllegalStateException("System property " + SERVER_JAR_PROPERTY + " is not set. Run this test"
                    + " with ./mvnw verify, which builds the server jar and sets the property,"
                    + " or set the property to a built server jar.");
        }
        return Path.of(serverJar);
    }

    private static JarEntry adminSpaLibrary(JarFile serverJar) {
        return serverJar.stream()
                .filter(entry -> entry.getName().matches("BOOT-INF/lib/puffin-admin-spa-[^/]+\\.jar"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No admin SPA library in " + serverJar.getName()));
    }
}
