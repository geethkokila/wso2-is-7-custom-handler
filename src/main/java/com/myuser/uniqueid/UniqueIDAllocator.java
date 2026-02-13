package com.myuser.uniqueid;

import javax.sql.DataSource;
import java.sql.*;

public class UniqueIDAllocator {

    private final DataSource dataSource;

    public UniqueIDAllocator(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public long nextId(String tenantDomain, String username) throws SQLException {

        try (Connection con = dataSource.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "INSERT INTO unique_id_seq (tenant_domain, username) VALUES (?, ?)",
                     Statement.RETURN_GENERATED_KEYS
             )) {

            ps.setString(1, tenantDomain);
            ps.setString(2, username);

            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }

            throw new SQLException("Failed to retrieve generated key from unique_id_seq.");
        }
    }
}
