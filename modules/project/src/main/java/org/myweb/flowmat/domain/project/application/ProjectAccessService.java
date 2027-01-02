package org.myweb.flowmat.domain.project.application;

import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.myweb.flowmat.domain.project.application.publicapi.EditionModule;
import org.myweb.flowmat.domain.project.application.publicapi.ProjectAccess;
import org.myweb.flowmat.global.exception.BusinessException;
import org.myweb.flowmat.global.exception.ErrorCode;
import org.myweb.flowmat.global.flowmat.FlowMatUser;
import org.myweb.flowmat.global.web.EntryContext;
import org.springframework.stereotype.Service;

/** {@link ProjectAccess} by FlowMat's answers and with its refusals. No answer is a refusal too (502). */
@Service
@RequiredArgsConstructor
public class ProjectAccessService implements ProjectAccess {
    private static final Set<String> WRITERS = Set.of(FlowMatProjects.OWNER, "editor");

    private final FlowMatUser user;
    private final FlowMatProjects projects;

    @Override
    public String requireCurrentUserId() {
        return user.requireUserId();
    }

    @Override
    public void requireProjectReadAccess(String projectId) {
        requireProjectReadAccess(projectId, requireCurrentUserId());
    }

    @Override
    public void requireProjectReadAccess(String projectId, String userId) {
        role(projectId, userId);
        requireEntryModule(projectId);
    }

    @Override
    public void requireProjectWriteAccess(String projectId) {
        requireProjectWriteAccess(projectId, requireCurrentUserId());
    }

    @Override
    public void requireProjectWriteAccess(String projectId, String userId) {
        if (!WRITERS.contains(role(projectId, userId))) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Project write access is required.");
        }
        requireEntryModule(projectId);
    }

    @Override
    public void requireProjectOwnerAccess(String projectId) {
        if (!FlowMatProjects.OWNER.equals(role(projectId, requireCurrentUserId()))) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "Project owner access is required.");
        }
        requireEntryModule(projectId);
    }

    @Override
    public String resolveCurrentUserRole(String projectId) {
        return role(projectId, requireCurrentUserId());
    }

    private String role(String projectId, String userId) {
        if (userId == null || userId.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        projects.facts(projectId);
        return projects.members(projectId).roleOf(userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN, "Project membership is required."));
    }

    /** Refuses a request that came in through a module the project's edition leaves out (FlowMat ADR-059 decision 3). */
    private void requireEntryModule(String projectId) {
        EditionModule module = EntryContext.current().flatMap(EditionModule::of).orElse(null);
        if (module != null && !projects.edition(projectId).on(module)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "This project's edition leaves out " + module.label()
                + "; the project owner can turn it on in the project settings.");
        }
    }
}
