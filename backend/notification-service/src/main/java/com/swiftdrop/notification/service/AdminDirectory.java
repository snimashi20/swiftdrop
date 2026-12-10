package com.swiftdrop.notification.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * The admins to alert when something needs reviewing. Read-only against core-api's users table.
 *
 * <p>The role comparison is prefix-insensitive on purpose. Roles are stored bare ("ADMIN"), but
 * the codebase has twice had to strip a {@code ROLE_} prefix back out of this column
 * (V202611131000, then again in V202612060900), and an admin silently missing from this list is
 * invisible: applications simply sit unreviewed with nobody told. Matching both spellings costs
 * nothing and cannot regress.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminDirectory {

    private final JdbcTemplate jdbc;

    /** Every active admin with an address to write to. Small by nature: these are staff accounts. */
    public List<NotificationRecipient> activeAdmins() {
        return jdbc.query("""
                        SELECT id, email, phone_number
                          FROM users
                         WHERE replace(upper(role), 'ROLE_', '') = 'ADMIN'
                           AND enabled = TRUE
                           AND status = 'ACTIVE'
                           AND email IS NOT NULL
                         ORDER BY id
                        """,
                (rs, i) -> new NotificationRecipient(rs.getLong("id"), NotificationRecipient.ADMIN,
                        rs.getString("email"), rs.getString("phone_number")));
    }
}
