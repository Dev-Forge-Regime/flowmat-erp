package org.myweb.flowmat.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** What this service is made of (docs/adr/ADR-001): the ERP's modules, nothing of another product and no accounts. */
class ErpAloneTest {
    private static final Set<String> SHARED = Set.of("platform", "project", "notification");
    private static final Set<String> ERP = Set.of("catalog", "bom", "inventory", "purchasing", "partner", "sales", "billing");
    private static final Pattern DEPENDENCY = Pattern.compile("project\\(':modules:(\\w+)'\\)");

    @Test
    void onlyTheErpsModulesAreHere() throws IOException {
        Map<String, Set<String>> modules = new TreeMap<>();
        try (var directories = Files.list(Path.of("modules"))) {
            for (Path module : directories.toList()) {
                Set<String> dependencies = new TreeSet<>();
                Matcher matcher = DEPENDENCY.matcher(Files.readString(module.resolve("build.gradle")));
                while (matcher.find()) {
                    dependencies.add(matcher.group(1));
                }
                modules.put(module.getFileName().toString(), dependencies);
            }
        }
        Set<String> expected = new TreeSet<>(SHARED);
        expected.addAll(ERP);
        assertThat(modules.keySet()).isEqualTo(expected);
        modules.forEach((module, dependencies) -> assertThat(dependencies).as(module).isSubsetOf(expected));
        SHARED.forEach(module -> assertThat(modules.get(module)).as(module).doesNotContainAnyElementsOf(ERP));
    }

    @Test
    void noPackageOfAnotherProductIsHere() {
        Set<String> contexts = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("org.myweb.flowmat.domain").stream().map(one -> one.getPackageName().split("\\.")[4]).collect(Collectors.toSet());
        Set<String> expected = new TreeSet<>(ERP);
        expected.addAll(Set.of("project", "notification"));
        assertThat(contexts).isEqualTo(expected);
    }

    /** Also that no migration makes a schema or a table for accounts, projects or members. */
    @Test
    void theMigrationsMakeNoAccountsAndNoProjects() throws IOException {
        Set<String> tables = new TreeSet<>();
        try (var files = Files.list(Path.of("src/main/resources/db/migration"))) {
            for (Path file : files.toList()) {
                String sql = Files.readString(file);
                Matcher matcher = Pattern.compile("(?i)create table (?:if not exists )?(?:\\w+\\.)?(\\w+)").matcher(sql);
                while (matcher.find()) {
                    tables.add(matcher.group(1));
                }
                assertThat(sql).as(file.toString()).doesNotContainPattern("(?i)references (project|users|work_order|stock_allocation)\\b");
            }
        }
        assertThat(tables).contains("inventory", "inventory_transaction", "sales_order", "purchase_order", "outbox_event")
            .allSatisfy(table -> assertThat(table).doesNotMatch("users?|user_.*|roles?|role_.*|project|project_.*|organization.*|notification.*"
                + "|work_order.*|production_.*|workflow.*|equipment.*|worker_.*"));
    }
}
