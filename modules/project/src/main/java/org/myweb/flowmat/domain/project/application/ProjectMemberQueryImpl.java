package org.myweb.flowmat.domain.project.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.myweb.flowmat.domain.project.application.publicapi.ProjectMemberQuery;
import org.myweb.flowmat.global.exception.BusinessException;
import org.myweb.flowmat.global.exception.ErrorCode;
import org.myweb.flowmat.global.flowmat.CallerToken;
import org.springframework.stereotype.Service;

/**
 * A project's members, which FlowMat keeps and tells only someone in the project. For a caller who is not, and for work outside a
 * request, the project has no members. FlowMat not answering is not "no": that refuses (502).
 */
@Service
@RequiredArgsConstructor
public class ProjectMemberQueryImpl implements ProjectMemberQuery {
    private static final Set<String> WRITERS = Set.of(FlowMatProjects.OWNER, "editor");

    private final FlowMatProjects projects;

    @Override
    public boolean isActiveMember(String projectId, String userId) {
        return roleOf(projectId, userId).isPresent();
    }

    @Override
    public boolean canRead(String projectId, String userId) {
        return roleOf(projectId, userId).isPresent();
    }

    @Override
    public boolean canWrite(String projectId, String userId) {
        return roleOf(projectId, userId).filter(WRITERS::contains).isPresent();
    }

    @Override
    public String ownerOf(String projectId) {
        return roles(projectId).entrySet().stream().filter(one -> FlowMatProjects.OWNER.equals(one.getValue())).map(Map.Entry::getKey)
            .findFirst().orElse(null);
    }

    @Override
    public List<String> readers(String projectId) {
        String owner = ownerOf(projectId);
        if (owner == null) {
            return List.of();
        }
        List<String> readers = new ArrayList<>(List.of(owner));
        roles(projectId).keySet().stream().filter(userId -> !owner.equals(userId)).forEach(readers::add);
        return List.copyOf(readers);
    }

    private Optional<String> roleOf(String projectId, String userId) {
        return Optional.ofNullable(userId == null ? null : roles(projectId).get(userId));
    }

    private Map<String, String> roles(String projectId) {
        if (projectId == null || !CallerToken.present()) {
            return Map.of();
        }
        try {
            return projects.members(projectId).roles();
        } catch (BusinessException e) {
            if (e.getErrorCode() == ErrorCode.FORBIDDEN || e.getErrorCode() == ErrorCode.NOT_FOUND) {
                return Map.of();
            }
            throw e;
        }
    }
}
