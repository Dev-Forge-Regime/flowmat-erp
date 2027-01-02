package org.myweb.flowmat.domain.project.application;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.myweb.flowmat.domain.project.application.publicapi.EditionModule;
import org.myweb.flowmat.global.exception.BusinessException;
import org.myweb.flowmat.global.flowmat.FlowMatUser;
import org.myweb.flowmat.global.util.StorableText;
import org.myweb.flowmat.global.web.EntryContext;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

/**
 * Asks FlowMat about the caller and the project before a request reaches its service. The services came from FlowMat with their
 * access checks inside their transactions; what is asked here is kept for the request, so those checks wait for no network while
 * they hold a connection or a lock. Only someone not signed in is refused here. Any other refusal is kept too, and the service
 * gives it where it checks, in FlowMat's order.
 */
@RestControllerAdvice
@RequiredArgsConstructor
class ProjectPreparation extends RequestBodyAdviceAdapter implements HandlerInterceptor {
    private final FlowMatUser user;
    private final FlowMatProjects projects;
    private final ProjectsOfIds ids;

    /** The ids in the path and the parameters. */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method) || !ofTheErp(method.getBeanType())) {
            return true;
        }
        // First, so that someone not signed in cannot tell an id that exists from one that does not.
        user.requireUserId();
        Map<String, Set<String>> found = new LinkedHashMap<>();
        if (request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> path) {
            path.forEach((name, value) -> add(found, String.valueOf(name), value));
        }
        request.getParameterMap().forEach((name, values) -> add(found, name, List.of(values)));
        prepare(found);
        return true;
    }

    @Override
    public boolean supports(MethodParameter parameter, Type type, Class<? extends HttpMessageConverter<?>> converter) {
        return ofTheErp(parameter.getContainingClass());
    }

    /** The ids in the body; those of its lines only when the body itself names nothing. */
    @Override
    public Object afterBodyRead(Object body, HttpInputMessage message, MethodParameter parameter, Type type,
                                Class<? extends HttpMessageConverter<?>> converter) {
        Map<String, Set<String>> found = new LinkedHashMap<>();
        eachField(body, (name, value) -> add(found, name, value));
        if (found.isEmpty()) {
            eachField(body, (name, value) -> eachElement(value, line -> eachField(line, (inner, id) -> add(found, inner, id))));
        }
        prepare(found);
        return body;
    }

    private void prepare(Map<String, Set<String>> found) {
        Set<String> of = new LinkedHashSet<>();
        found.forEach((id, values) -> of.addAll(ids.of(id, values)));
        of.forEach(this::prepare);
    }

    private void prepare(String projectId) {
        try {
            projects.facts(projectId);
            projects.members(projectId);
            if (EntryContext.current().flatMap(EditionModule::of).isPresent()) {
                projects.edition(projectId);
            }
        } catch (BusinessException kept) {
            // The service gives this refusal where it checks.
        }
    }

    /** Keeps the value, or the values of a list such as {@code shipmentIds}, under the id the name stands for. */
    private void add(Map<String, Set<String>> found, String name, Object value) {
        String one = name.endsWith("Ids") ? name.substring(0, name.length() - 1) : name;
        eachElement(value, element -> keep(found, one, text(element)));
        keep(found, name, text(value));
    }

    private void keep(Map<String, Set<String>> found, String name, String value) {
        String id = value == null || value.isBlank() ? null : ids.idIn(name);
        // Trimmed as the services do, and nothing the database would refuse to compare.
        if (id != null && storable(value)) {
            found.computeIfAbsent(id, unused -> new LinkedHashSet<>()).add(value.trim());
        }
    }

    private static String text(Object value) {
        return value instanceof String text ? text : value instanceof JsonNode node && node.isTextual() ? node.textValue() : null;
    }

    private static boolean storable(String id) {
        try {
            StorableText.require(id, "id");
            return true;
        } catch (BusinessException e) {
            return false;
        }
    }

    private static void eachField(Object body, BiConsumer<String, Object> use) {
        if (body instanceof JsonNode node && node.isObject()) {
            node.properties().forEach(one -> use.accept(one.getKey(), one.getValue()));
        } else if (body instanceof Record) {
            for (RecordComponent component : body.getClass().getRecordComponents()) {
                try {
                    component.getAccessor().setAccessible(true);
                    use.accept(component.getName(), component.getAccessor().invoke(body));
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
    }

    private static void eachElement(Object value, Consumer<Object> use) {
        if (value instanceof JsonNode node && node.isArray()) {
            node.forEach(use);
        } else if (value instanceof List<?> list) {
            list.forEach(use);
        }
    }

    private static boolean ofTheErp(Class<?> controller) {
        return controller.getPackageName().startsWith("org.myweb.flowmat.domain.");
    }
}
