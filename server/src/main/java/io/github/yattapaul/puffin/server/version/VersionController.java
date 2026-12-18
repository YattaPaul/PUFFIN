package io.github.yattapaul.puffin.server.version;

import java.util.List;

import org.springframework.boot.info.BuildProperties;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import io.github.yattapaul.puffin.server.api.VersionApi;
import io.github.yattapaul.puffin.server.api.model.VersionInfo;

/**
 * Tells clients which server version runs and which API versions it supports, so they can detect an incompatible
 * server (E-32). The endpoint is public, so it reports these versions and nothing else about the server.
 */
@RestController
class VersionController implements VersionApi {

    private final String serverVersion;
    private final ApiSpecification specification;

    VersionController(BuildProperties build, ApiSpecification specification) {
        this.serverVersion = build.getVersion();
        this.specification = specification;
    }

    @Override
    public ResponseEntity<VersionInfo> getVersion() {
        return ResponseEntity.ok(new VersionInfo(serverVersion, List.of(specification.pathVersion()),
                specification.version()));
    }
}
