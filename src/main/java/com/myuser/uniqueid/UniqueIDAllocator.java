package com.myuser.uniqueid;

import javax.sql.DataSource;
import java.sql.*;

public class UniqueIDAllocator {

    private final DataSource dataSource;

    public UniqueIDAllocator(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public long nextId(String tenantDomain) throws SQLException {
        try (Connection con = dataSource.getConnection()) {
            con.setAutoCommit(false);

            try {
                ensureTenantRow(con, tenantDomain);

                long current;
                try (PreparedStatement ps = con.prepareStatement(
                        "SELECT current_val FROM unique_id_seq WHERE tenant_domain = ? FOR UPDATE")) {
                    ps.setString(1, tenantDomain);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("unique_id_seq row missing for tenant=" + tenantDomain);
                        }
                        current = rs.getLong(1);
                    }
                }

                long next = current + 1;

                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE unique_id_seq SET current_val = ? WHERE tenant_domain = ?")) {
                    ps.setLong(1, next);
                    ps.setString(2, tenantDomain);
                    ps.executeUpdate();
                }

                con.commit();
                return next;

            } catch (SQLException e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    private void ensureTenantRow(Connection con, String tenantDomain) throws SQLException {
        long baseline = UniqueIdConfig.get().getStartBaseline();

        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO unique_id_seq (tenant_domain, current_val) " +
                        "SELECT ?, ? WHERE NOT EXISTS " +
                        "(SELECT 1 FROM unique_id_seq WHERE tenant_domain = ?)")) {
            ps.setString(1, tenantDomain);
            ps.setLong(2, baseline);
            ps.setString(3, tenantDomain);
            ps.executeUpdate();
        }
    }
}
