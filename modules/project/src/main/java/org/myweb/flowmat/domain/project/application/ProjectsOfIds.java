package org.myweb.flowmat.domain.project.application;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.SingularAttribute;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.myweb.flowmat.global.util.InBatches;
import org.springframework.stereotype.Component;

/**
 * Which project a row belongs to, from the name and the value of its id: {@code salesOrderId} is looked up in the entities whose id
 * has that name, and a row without a project of its own (a receipt) through the row it points at (its purchase order). Names such as
 * {@code paymentId} stand for several tables; ids are unique over all of them, so each is asked.
 */
@Component
class ProjectsOfIds {
    private static final String PROJECT = "projectId";

    /** An entity by the name of its id: {@code points} is where its project is, either in itself or through another id. */
    private record Row(String entity, String id, List<String> points) {
    }

    private final EntityManager entities;
    private final Map<String, List<Row>> rows = new TreeMap<>();

    ProjectsOfIds(EntityManager entities, EntityManagerFactory factory) {
        this.entities = entities;
        Map<String, EntityType<?>> byId = new TreeMap<>();
        for (EntityType<?> type : factory.getMetamodel().getEntities()) {
            if (type.hasSingleIdAttribute() && type.getIdType().getJavaType() == String.class) {
                byId.put(type.getName(), type);
            }
        }
        Set<String> names = new HashSet<>();
        byId.values().forEach(type -> names.add(idOf(type)));
        for (EntityType<?> type : byId.values()) {
            String id = idOf(type);
            if (PROJECT.equals(id)) {
                continue;
            }
            List<String> strings = type.getSingularAttributes().stream().filter(one -> one.getJavaType() == String.class)
                .map(SingularAttribute::getName).sorted().toList();
            List<String> points = strings.contains(PROJECT) ? List.of(PROJECT)
                : strings.stream().filter(name -> !name.equals(id) && names.contains(name)).toList();
            if (!points.isEmpty()) {
                rows.computeIfAbsent(id, unused -> new ArrayList<>()).add(new Row(type.getName(), id, points));
            }
        }
    }

    /**
     * The id a field or parameter stands for: itself, or the longest id its name ends with, as {@code fromInventoryId} and
     * {@code orderLineId} do. Null for anything else.
     */
    String idIn(String name) {
        if (PROJECT.equals(name) || rows.containsKey(name)) {
            return name;
        }
        return rows.keySet().stream().filter(id -> name.endsWith(Character.toUpperCase(id.charAt(0)) + id.substring(1)))
            .max(Comparator.comparingInt(String::length)).orElse(null);
    }

    /** The projects these values of {@code id} lead to; none for one that is not there, which the service answers itself. */
    Set<String> of(String id, Collection<String> values) {
        return of(id, values, 2);
    }

    private Set<String> of(String id, Collection<String> values, int further) {
        if (PROJECT.equals(id)) {
            return new LinkedHashSet<>(values);
        }
        Set<String> found = new LinkedHashSet<>();
        for (Row row : rows.getOrDefault(id, List.of())) {
            for (String point : row.points()) {
                if (further == 0 && !PROJECT.equals(point)) {
                    continue;
                }
                Set<String> next = new LinkedHashSet<>(InBatches.of(values, batch -> entities.createQuery("select distinct r." + point
                    + " from " + row.entity() + " r where r." + row.id() + " in :ids and r." + point + " is not null", String.class)
                    .setParameter("ids", batch).getResultList()));
                if (!next.isEmpty()) {
                    found.addAll(of(point, next, further - 1));
                    break;
                }
            }
        }
        return found;
    }

    private static String idOf(EntityType<?> type) {
        return type.getId(String.class).getName();
    }
}
