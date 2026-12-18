package io.github.yattapaul.puffin.server.version;

import java.util.regex.Pattern;

import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.Resource;

/**
 * The API specification that the server implements, read from {@code api/openapi.yaml}, which the build puts on
 * the classpath.
 *
 * @param version the specification's {@code info.version}, in Semantic Versioning
 */
record ApiSpecification(String version) {

    static final String CLASSPATH_LOCATION = "openapi/openapi.yaml";

    private static final Pattern VERSION_WITH_MAJOR = Pattern.compile("(0|[1-9][0-9]*)\\..*");

    ApiSpecification {
        if (version == null || !VERSION_WITH_MAJOR.matcher(version).matches()) {
            throw new IllegalArgumentException("Not a version of the API specification: " + version);
        }
    }

    static ApiSpecification load(Resource specification) {
        var yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(specification);
        String version = yaml.getObject().getProperty("info.version");
        if (version == null) {
            throw new IllegalStateException(specification.getDescription() + " has no info.version");
        }
        return new ApiSpecification(version);
    }

    /** The major version as the API's path writes it, for example {@code v1} for {@code /api/v1} (E-60). */
    String pathVersion() {
        return "v" + version.substring(0, version.indexOf('.'));
    }
}
