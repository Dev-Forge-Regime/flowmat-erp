package org.myweb.flowmat.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.myweb.flowmat.migration.ErpDataCopy.Refused;

/**
 * FlowMat's mark that a project's ERP has moved, and the lock that goes with it: the contract of FlowMat's ADR-124 decision 3. Every
 * ERP write in FlowMat takes the shared lock of its project and then reads the mark; whoever holds the exclusive one has the project
 * to itself, and no other company waits.
 */
final class MovedMark {
    private static final String TABLE = "project_product_move";
    private static final String KEY = "product-move|erp|";

    private MovedMark() {
    }

    /**
     * Takes the projects' locks until the transaction of this connection ends, and refuses when one is not marked. The mark is read
     * in a later statement than the lock, so the connection must be READ COMMITTED.
     */
    static void hold(Connection flowMat, List<String> projects) throws SQLException {
        if (!ErpDataCopy.exists(flowMat, TABLE)) {
            throw new Refused("FlowMat의 DB에 " + TABLE + " 표가 없다. V200 전의 판은 옮긴 프로젝트에 ERP 기록을 쓰는 것을 막지 못한다. "
                + "FlowMat을 먼저 올린다. 아무것도 쓰지 않았다.");
        }
        try (Statement statement = flowMat.createStatement()) {
            statement.execute("set local lock_timeout = '10s'");
        }
        try (PreparedStatement lock = flowMat.prepareStatement("select pg_advisory_xact_lock(hashtextextended(?, 0))")) {
            // In one order, so that two runs about the same projects wait for each other and do not block each other.
            for (String project : projects.stream().sorted().toList()) {
                lock.setString(1, KEY + project);
                lock.execute();
            }
        }
        requireMarked(flowMat, projects);
    }

    static void requireMarked(Connection flowMat, List<String> projects) throws SQLException {
        List<String> missing = new ArrayList<>();
        try (PreparedStatement mark = flowMat.prepareStatement("select exists(select 1 from " + TABLE
            + " where project_id = ? and product = 'erp' and returned_at is null)")) {
            for (String project : projects) {
                mark.setString(1, project);
                try (ResultSet row = mark.executeQuery()) {
                    row.next();
                    if (!row.getBoolean(1)) {
                        missing.add(project);
                    }
                }
            }
        }
        if (!missing.isEmpty()) {
            throw new Refused("FlowMat에 ERP를 옮겼다고 표시되지 않은 프로젝트가 있다: " + String.join(", ", missing)
                + ". 표시가 없으면 도는 동안과 그 뒤에 FlowMat에서도 ERP 기록이 쓰인다. 먼저 표시한다(FlowMat의 "
                + "docs/operations/erp-move.md). 아무것도 쓰지 않았다.");
        }
    }
}
