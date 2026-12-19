package com.truckingsystem;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:freightloom-h2-profile;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"
})
@ActiveProfiles("h2")
class H2DatabaseProfileTests {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void createsCoreTablesInH2() {
        Integer tableCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM INFORMATION_SCHEMA.TABLES
                WHERE TABLE_SCHEMA = 'PUBLIC'
                  AND TABLE_NAME IN (
                      'USERS', 'COMPANIES', 'COMPANY_MEMBERSHIPS', 'LOADS', 'LOAD_EVENTS',
                      'COMPANY_ONBOARDING_APPLICATIONS', 'NOTIFICATIONS'
                  )
                """, Integer.class);

        assertEquals(7, tableCount);

        Integer ownerDriverColumnCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM INFORMATION_SCHEMA.COLUMNS
                WHERE TABLE_SCHEMA = 'PUBLIC'
                  AND TABLE_NAME = 'TRUCKS'
                  AND COLUMN_NAME = 'OWNER_DRIVER_ID'
                """, Integer.class);
        assertEquals(1, ownerDriverColumnCount);
    }

}
