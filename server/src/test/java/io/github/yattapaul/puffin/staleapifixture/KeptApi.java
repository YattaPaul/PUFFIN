package io.github.yattapaul.puffin.staleapifixture;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/** Test fixture for GeneratedApiMatchesSpecificationTest: its operation is in the fixture specification. */
@RequestMapping("/api/v1")
public interface KeptApi {

    @RequestMapping(method = RequestMethod.GET, value = "/kept")
    void kept();
}
