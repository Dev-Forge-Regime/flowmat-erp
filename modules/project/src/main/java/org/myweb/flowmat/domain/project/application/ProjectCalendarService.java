package org.myweb.flowmat.domain.project.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.myweb.flowmat.domain.project.application.publicapi.ProjectCalendarQuery;
import org.myweb.flowmat.global.flowmat.CallerToken;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * The project's time zone, which FlowMat keeps. Work of the service's own, such as the sweep of stock alerts, has no caller to ask
 * as, so its days are those of {@code erp.zone}.
 */
@Service
public class ProjectCalendarService implements ProjectCalendarQuery {
    private final FlowMatProjects projects;
    private final Clock projectClock;
    private final ZoneId ownZone;

    ProjectCalendarService(FlowMatProjects projects, Clock projectClock, @Value("${erp.zone:Asia/Seoul}") ZoneId ownZone) {
        this.projects = projects;
        this.projectClock = projectClock;
        this.ownZone = ownZone;
    }

    @Override
    public ZoneId zone(String projectId) {
        return CallerToken.present() ? projects.facts(projectId).zone() : ownZone;
    }

    @Override
    public LocalDate today(String projectId) {
        return date(projectId, projectClock.instant());
    }

    @Override
    public LocalDate date(String projectId, Instant instant) {
        return instant.atZone(zone(projectId)).toLocalDate();
    }
}
