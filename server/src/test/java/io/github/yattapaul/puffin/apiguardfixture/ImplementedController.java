package io.github.yattapaul.puffin.apiguardfixture;

import org.springframework.web.bind.annotation.RestController;

/**
 * Test fixture for GeneratedApiImplementationTest. Lies outside the server package, so the
 * application's component scan never picks it up.
 */
@RestController
class ImplementedController implements ImplementedApi {
}
