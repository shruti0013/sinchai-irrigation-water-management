package com.gis.db;

import java.sql.SQLException;

public class DuplicateEntitlementException extends SQLException {

    public DuplicateEntitlementException(SQLException cause) {
        super("An entitlement already exists for this WUA, season and year.",
              cause.getSQLState(), cause);
    }
}