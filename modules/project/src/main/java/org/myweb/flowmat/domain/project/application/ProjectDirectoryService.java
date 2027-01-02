package org.myweb.flowmat.domain.project.application;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.myweb.flowmat.domain.project.application.publicapi.EditionModule;
import org.myweb.flowmat.domain.project.application.publicapi.ProjectDirectory;
import org.myweb.flowmat.global.flowmat.CallerToken;
import org.springframework.stereotype.Service;

/**
 * FlowMat is asked as the caller, so for work outside a request no organization is known and every module counts as off.
 */
@Service
@RequiredArgsConstructor
public class ProjectDirectoryService implements ProjectDirectory {
    private final FlowMatProjects projects;

    @Override
    public Optional<String> organizationOf(String projectId) {
        return CallerToken.present() ? Optional.ofNullable(projects.facts(projectId).organizationId()) : Optional.empty();
    }

    @Override
    public boolean moduleOn(String projectId, EditionModule module) {
        return CallerToken.present() && projects.edition(projectId).on(module);
    }
}
