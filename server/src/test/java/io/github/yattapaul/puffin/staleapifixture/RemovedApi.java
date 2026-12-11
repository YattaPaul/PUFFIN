package io.github.yattapaul.puffin.staleapifixture;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/** Test fixture for GeneratedApiMatchesSpecificationTest: left over from an older fixture specification. */
@RequestMapping("/api/v1")
public interface RemovedApi {

    @RequestMapping(method = RequestMethod.GET, value = "/removed")
    void removed();
}
